package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.ALL_PROVIDERS
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.Provider
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.download.DownloadAudioInspector
import com.nyyrox.aniverse.data.download.DownloadPreferences
import com.nyyrox.aniverse.data.download.DownloadStreamInspection
import com.nyyrox.aniverse.data.download.ExternalDownloaderMode
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.util.UserPreferences
import java.util.Locale

private val Amoled = Color(0xFF09090B)
private val Muted = Color(0xFF8E8E98)
private val Soft = Color(0xFFD4D4DC)

data class QualityOption(
    val id: String,
    val label: String,
    val resolution: String,
    val approxSize: String,
    val formatTag: String = "",
    val specTag: String = "",
    val directUrl: String? = null,
    val directHeaders: Map<String, String> = emptyMap()
)

val QUALITY_OPTIONS = listOf(
    QualityOption("1080p", "1080p", "1920x1080", "~350 MB"),
    QualityOption("720p", "720p", "1280x720", "~200 MB"),
    QualityOption("480p", "480p", "854x480", "~110 MB"),
    QualityOption("360p", "360p", "640x360", "~65 MB"),
    QualityOption("Auto", "Auto", "Best Available", "Optimal")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadAnimeOptionsSheet(
    anime: Anime,
    episode: Int = 1,
    episodeTitle: String? = null,
    episodesRange: IntRange? = null,
    initialProvider: Provider? = null,
    availableDirectServers: List<Provider>? = null,
    initialStreamUrl: String? = null,
    initialHeaders: Map<String, String> = emptyMap(),
    initialStreams: List<com.nyyrox.aniverse.data.movie.MovieStream>? = null,
    initialPinnedCandidate: com.nyyrox.aniverse.data.movie.MovieManualCandidate? = null,
    onSelectionHint: ((com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint) -> Unit)? = null,
    onDismiss: () -> Unit,
    onStartDownload: (provider: Provider, quality: String, audio: String, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit = { _, _, _, _, _ -> },
    onStartBatchDownload: ((episodes: List<Int>, provider: Provider, quality: String, audio: String, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val storage = remember { StorageManager(context) }
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()

    val savedAudio = remember { storage.getLastDownloadAudio() }
    val savedQuality = remember { storage.getLastDownloadQuality() }
    val savedServerId = remember { storage.getLastDownloadServerId() }

    val isAcdnMapped = remember(anime.id) {
        com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(anime.id)
    }
    var hasDubAvailable by remember(anime.id, episode) {
        val cached = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.getCachedAudioAvailability(anime.id, episode)
        mutableStateOf(isAcdnMapped || (cached?.hasDub ?: true))
    }

    var animeTmdbTarget by remember(anime.id, episode) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.MovieRepository.AnimeTmdbTarget?>(null)
    }
    var movieBoxDubs by remember(anime.id, episode) {
        mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieDub>>(emptyList())
    }
    var selectedMovieBoxDub by remember(anime.id, episode) {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(anime.id, episode) {
        try {
            val avail = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.checkEpisodeAudioAvailability(
                anilistId = anime.id,
                episode = episode,
                animeTitle = anime.title
            )
            hasDubAvailable = isAcdnMapped || avail.hasDub
        } catch (_: Exception) {}
    }

    LaunchedEffect(anime.id, episode) {
        try {
            animeTmdbTarget = com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
                anilistId = anime.id,
                episode = episode,
                title = anime.title,
                year = anime.seasonYear,
                format = anime.format
            )
        } catch (_: Exception) {}
    }

    val initialAudioMode = if (initialProvider?.isDub == true && hasDubAvailable) "DUB"
        else if (initialProvider?.isMulti == true && isAcdnMapped) "MULTI"
        else if (initialProvider != null) "SUB"
        else null

    var selectedAudio by remember(initialProvider, hasDubAvailable, isAcdnMapped) {
        val candidate = initialAudioMode ?: savedAudio ?: "SUB"
        mutableStateOf(
            if (candidate == "MULTI" && !isAcdnMapped) {
                if (hasDubAvailable) "DUB" else "SUB"
            } else if (candidate == "DUB" && !hasDubAvailable) {
                "SUB"
            } else {
                candidate
            }
        )
    }
    var selectedQuality by remember {
        mutableStateOf(savedQuality ?: "720p")
    }

    val isExtensionDirectPlayback = remember(initialProvider) {
        initialProvider != null && com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(initialProvider.id) != null
    }
    val installedExtensionProviders = remember(isExtensionDirectPlayback) {
        if (isExtensionDirectPlayback) emptyList()
        else com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getInstalledMovieProviders(mediaType = "anime").map { ext ->
            val shortTag = when (ext.kind) {
                com.nyyrox.aniverse.data.config.ExtensionKind.ANIYOMI_EXT -> "AY"
                com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN -> "CS3"
                com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON -> "STR"
                else -> "JS"
            }
            Provider(
                id = ext.serverId,
                name = ext.name,
                pattern = ext.iconUrl,
                serverBadge = shortTag,
                isDirectStream = true,
                isMultiAudio = true
            )
        }
    }

    val builtinProviders = remember(selectedAudio, availableDirectServers, isAcdnMapped, initialProvider, isExtensionDirectPlayback) {
        if (isExtensionDirectPlayback && initialProvider != null) {
            return@remember listOf(initialProvider)
        }
        val isDubSelected = selectedAudio.equals("dub", ignoreCase = true)
        val audioKey = if (isDubSelected) "dub" else "sub"

        val list = mutableListOf<Provider>()
        if (isAcdnMapped) {
            list.add(Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true))
        }
        list.add(Provider("flixcloud-$audioKey", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true))
        list.add(Provider("flixcloud-2-$audioKey", "FlixCloud 2", "https://reanime.to", "HD", isDirectStream = true))
        list.add(Provider("vidstream-direct-$audioKey", "Vidstream", "https://anikoto.to", "HD", isDirectStream = true))
        list.add(Provider("megaplay-direct-$audioKey", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true))
        list
    }

    val availableProviders = remember(builtinProviders, installedExtensionProviders, isExtensionDirectPlayback, initialProvider) {
        if (isExtensionDirectPlayback && initialProvider != null) {
            listOf(initialProvider)
        } else {
            (builtinProviders + installedExtensionProviders).distinctBy { it.id.lowercase() }
        }
    }

    var selectedProvider by remember(selectedAudio, initialProvider, availableProviders) {
        val matchingInit = initialProvider?.let { init ->
            availableProviders.firstOrNull { it.id == init.id }
        }
        val matchingInitByName = initialProvider?.let { init ->
            availableProviders.firstOrNull { it.name.equals(init.name, ignoreCase = true) }
        }
        val matchingSaved = savedServerId?.let { sId ->
            availableProviders.firstOrNull { it.id == sId }
        }
        val firstDirect = availableProviders.firstOrNull { it.isDirectStream }
        mutableStateOf(
            matchingInit
                ?: matchingInitByName
                ?: matchingSaved
                ?: firstDirect
                ?: availableProviders.firstOrNull()
                ?: Provider("flixcloud-sub", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true)
        )
    }

    var isScanningQualities by remember { mutableStateOf(false) }
    var scannedQualities by remember(selectedProvider, selectedAudio, selectedMovieBoxDub, anime.id, episode) {
        mutableStateOf<List<QualityOption>>(emptyList())
    }
    var streamInspection by remember(selectedProvider, selectedAudio, anime.id, episode) {
        mutableStateOf<DownloadStreamInspection?>(null)
    }
    var selectedHlsAudioToken by remember(selectedProvider, selectedAudio, anime.id, episode) {
        mutableStateOf<String?>(null)
    }
    var activeResolvedUrl by remember(selectedProvider, selectedAudio, selectedMovieBoxDub, anime.id, episode) {
        mutableStateOf<String?>(null)
    }
    var activeResolvedHeaders by remember(selectedProvider, selectedAudio, selectedMovieBoxDub, anime.id, episode) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var rescanNonce by remember { mutableStateOf(0) }

    val qualityOptions = remember(scannedQualities) {
        if (scannedQualities.isNotEmpty()) scannedQualities else QUALITY_OPTIONS
    }

    LaunchedEffect(selectedProvider, selectedAudio, selectedMovieBoxDub, anime.id, episode, animeTmdbTarget, rescanNonce) {
        isScanningQualities = true
        val fetchProvId = selectedProvider.id
        val fetchAudio = selectedAudio
        val fetchMbDub = selectedMovieBoxDub
        withContext(Dispatchers.IO) {
            try {
                val canReusePlayingUrl = rescanNonce == 0 &&
                    !initialStreamUrl.isNullOrBlank() &&
                    initialStreamUrl.startsWith("http", ignoreCase = true) &&
                    initialProvider != null &&
                    fetchProvId.equals(initialProvider.id, ignoreCase = true)
                val samePinnedCandidate = initialPinnedCandidate?.takeIf {
                    it.sourceServerId.equals(fetchProvId, ignoreCase = true)
                }

                if (canReusePlayingUrl && (!initialStreams.isNullOrEmpty() || !com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(fetchProvId))) {
                    val activeUrl = initialStreamUrl!!
                    val inspected = DownloadAudioInspector.inspectDownloadStream(
                        streamUrl = activeUrl,
                        headers = initialHeaders,
                        formatHint = initialStreams?.firstOrNull { it.streamUrl == activeUrl || it.downloadUrl == activeUrl }?.format
                            ?: if (activeUrl.contains(".m3u8", true)) "hls" else if (activeUrl.contains(".mkv", true)) "mkv" else "mp4"
                    )
                    val scanned = if (!initialStreams.isNullOrEmpty()) {
                        val firstHls = initialStreams.firstOrNull { it.format == "hls" || it.streamUrl.contains(".m3u8", true) }
                        if (initialStreams.size == 1 && firstHls != null) {
                            (inspected.qualities.takeIf { it.isNotEmpty() }
                                ?: DirectStreamResolver.scanAvailableQualities(firstHls.streamUrl, firstHls.headers)
                                    .map { QualityOption(it.id, it.label, it.resolution, it.approxSize) })
                                .map { it.copy(formatTag = "HLS", directUrl = firstHls.streamUrl, directHeaders = firstHls.headers.ifEmpty { initialHeaders }) }
                        } else {
                            buildMovieQualityOptions(initialStreams, inspected).map { opt ->
                                val matchedStream = opt.streamUrl?.let { optUrl ->
                                    initialStreams.firstOrNull { (it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl) == optUrl }
                                }
                                QualityOption(
                                    id = opt.id,
                                    label = opt.label,
                                    resolution = opt.resolution,
                                    approxSize = opt.approxSize,
                                    formatTag = opt.formatTag,
                                    specTag = opt.specTag,
                                    directUrl = opt.streamUrl?.takeIf { it.startsWith("http") },
                                    directHeaders = matchedStream?.headers.orEmpty().ifEmpty { initialHeaders }
                                )
                            }
                        }
                    } else {
                        inspected.qualities.takeIf { it.isNotEmpty() }
                            ?: DirectStreamResolver.scanAvailableQualities(activeUrl, initialHeaders)
                                .map { QualityOption(it.id, it.label, it.resolution, it.approxSize, directUrl = activeUrl, directHeaders = initialHeaders) }
                    }
                    withContext(Dispatchers.Main) {
                        streamInspection = inspected
                        activeResolvedUrl = activeUrl
                        activeResolvedHeaders = initialHeaders
                        if (inspected.hlsAudioTracks.isNotEmpty() && selectedHlsAudioToken == null) {
                            selectedHlsAudioToken = if (fetchAudio.equals("MULTI", ignoreCase = true) ||
                                (com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(fetchProvId) &&
                                    DownloadAudioInspector.shouldDefaultToAllHlsAudio(inspected.hlsAudioTracks, fetchMbDub))
                            ) {
                                DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                            } else {
                                DownloadAudioInspector.selectDefaultSingleHlsTrack(inspected.hlsAudioTracks, fetchAudio)?.id
                            }
                        }
                        if (scanned.isNotEmpty()) {
                            scannedQualities = scanned.map {
                                if (it.directUrl.isNullOrBlank()) it.copy(directUrl = activeUrl, directHeaders = initialHeaders) else it
                            }
                            val matchedOpt = scanned.firstOrNull { it.directUrl == activeUrl }
                            if (matchedOpt != null) {
                                selectedQuality = matchedOpt.id
                            } else if (scanned.none { it.id.equals(selectedQuality, ignoreCase = true) }) {
                                selectedQuality = scanned.firstOrNull { it.id.contains("720") }?.id
                                    ?: scanned.firstOrNull { it.id.contains("1080") }?.id
                                    ?: scanned.first().id
                            }
                        }
                        isScanningQualities = false
                    }
                    return@withContext
                }

                if (com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(fetchProvId)) {
                    val tgt = animeTmdbTarget ?: com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
                        anilistId = anime.id,
                        episode = episode,
                        title = anime.title,
                        year = anime.seasonYear,
                        format = anime.format
                    )
                    val isMovieBoxSrv = fetchProvId.equals("moviebox", ignoreCase = true)
                    val res = if (samePinnedCandidate != null) {
                        com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                            candidate = samePinnedCandidate,
                            fallbackTmdbId = tgt?.tmdbId ?: 0,
                            fallbackType = tgt?.tmdbType ?: if (anime.isMovie) "movie" else "tv",
                            season = tgt?.season ?: 1,
                            episode = tgt?.episode ?: episode,
                            dubId = if (isMovieBoxSrv) DownloadAudioInspector.stripHlsAudioTokenForMovieBox(fetchMbDub) else null,
                            fallbackImdbId = tgt?.imdbId,
                            serverId = fetchProvId
                        )
                    } else if (tgt != null) {
                        com.nyyrox.aniverse.data.movie.MovieRepository.fetchMovieStream(
                            id = tgt.tmdbId,
                            type = tgt.tmdbType,
                            season = tgt.season,
                            episode = tgt.episode,
                            title = anime.title,
                            year = anime.seasonYear?.toString(),
                            dubId = if (isMovieBoxSrv) DownloadAudioInspector.stripHlsAudioTokenForMovieBox(fetchMbDub) else null,
                            serverId = fetchProvId,
                            imdbId = tgt.imdbId,
                            anilistId = anime.id,
                            malId = anime.idMal,
                            audio = if (fetchAudio.equals("DUB", ignoreCase = true)) "dub" else "sub",
                            animeEpisode = episode,
                            onPartialResult = { partial ->
                                if (partial.streams.isNotEmpty()) {
                                    val partialOpts = buildMovieQualityOptions(partial.streams, null).map { opt ->
                                        val matchedStream = opt.streamUrl?.let { optUrl ->
                                            partial.streams.firstOrNull { (it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl) == optUrl }
                                        }
                                        QualityOption(
                                            id = opt.id,
                                            label = opt.label,
                                            resolution = opt.resolution,
                                            approxSize = opt.approxSize,
                                            formatTag = opt.formatTag,
                                            specTag = opt.specTag,
                                            directUrl = opt.streamUrl?.takeIf { it.startsWith("http") },
                                            directHeaders = matchedStream?.headers.orEmpty().ifEmpty { partial.headers }
                                        )
                                    }
                                    if (partialOpts.isNotEmpty()) {
                                        uiScope.launch(Dispatchers.Main) {
                                            if (selectedProvider.id == fetchProvId && selectedAudio == fetchAudio) {
                                                scannedQualities = partialOpts
                                                activeResolvedUrl = partialOpts.firstOrNull()?.directUrl
                                                activeResolvedHeaders = partialOpts.firstOrNull()?.directHeaders.orEmpty()
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    } else null

                    val targetStream = res?.streams?.firstOrNull()
                    val inspected = if (targetStream != null && targetStream.streamUrl.startsWith("http")) {
                        DownloadAudioInspector.inspectDownloadStream(
                            streamUrl = targetStream.streamUrl,
                            headers = targetStream.headers.ifEmpty { res.headers },
                            formatHint = targetStream.format,
                            qualityLabel = targetStream.quality,
                            specTag = targetStream.downloadFileName.orEmpty()
                        )
                    } else null

                    val scanned = if (res != null && res.success && res.streams.isNotEmpty()) {
                        val firstHls = res.streams.firstOrNull { it.format == "hls" || it.streamUrl.contains(".m3u8", true) }
                        if (res.streams.size == 1 && firstHls != null) {
                            (inspected?.qualities?.takeIf { it.isNotEmpty() }
                                ?: DirectStreamResolver.scanAvailableQualities(
                                    streamUrl = firstHls.streamUrl,
                                    headers = firstHls.headers
                                ).map { QualityOption(it.id, it.label, it.resolution, it.approxSize) })
                                .map {
                                    it.copy(
                                        formatTag = "HLS",
                                        directUrl = firstHls.streamUrl,
                                        directHeaders = firstHls.headers.ifEmpty { res.headers }
                                    )
                                }
                        } else {
                            buildMovieQualityOptions(res.streams, inspected).map { opt ->
                                val matchedStream = opt.streamUrl?.let { optUrl ->
                                    res.streams.firstOrNull { (it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl) == optUrl }
                                }
                                QualityOption(
                                    id = opt.id,
                                    label = opt.label,
                                    resolution = opt.resolution,
                                    approxSize = opt.approxSize,
                                    formatTag = opt.formatTag,
                                    specTag = opt.specTag,
                                    directUrl = opt.streamUrl?.takeIf { it.startsWith("http") },
                                    directHeaders = matchedStream?.headers.orEmpty().ifEmpty { res.headers }
                                )
                            }
                        }
                    } else emptyList()

                    withContext(Dispatchers.Main) {
                        if (isMovieBoxSrv && res != null && res.dubs.isNotEmpty()) {
                            movieBoxDubs = res.dubs
                        }
                        streamInspection = inspected
                        if (inspected != null && inspected.hlsAudioTracks.isNotEmpty() && selectedHlsAudioToken == null) {
                            selectedHlsAudioToken = if (selectedAudio.equals("MULTI", ignoreCase = true) ||
                                (com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(fetchProvId) &&
                                    DownloadAudioInspector.shouldDefaultToAllHlsAudio(inspected.hlsAudioTracks, fetchMbDub))
                            ) {
                                DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                            } else {
                                DownloadAudioInspector.selectDefaultSingleHlsTrack(inspected.hlsAudioTracks, selectedAudio)?.id
                            }
                        }
                        activeResolvedUrl = res?.streams?.firstOrNull()?.let { it.downloadUrl?.takeIf { u -> u.startsWith("http") } ?: it.streamUrl.takeIf { u -> u.startsWith("http") } }
                        activeResolvedHeaders = res?.streams?.firstOrNull()?.headers?.ifEmpty { res.headers }.orEmpty()
                        if (scanned.isNotEmpty()) {
                            scannedQualities = scanned
                            if (scanned.none { it.id.equals(selectedQuality, ignoreCase = true) }) {
                                selectedQuality = scanned.firstOrNull { it.id.contains("720") }?.id
                                    ?: scanned.firstOrNull { it.id.contains("1080") }?.id
                                    ?: scanned.first().id
                            }
                        }
                        isScanningQualities = false
                    }
                    return@withContext
                }

                val isDub = selectedAudio.equals("dub", ignoreCase = true)
                val targetServerType = when {
                    selectedProvider.name.contains("ACDN", ignoreCase = true) || selectedProvider.id.contains("acdn", ignoreCase = true) ->
                        com.nyyrox.aniverse.data.extractor.ServerType.ACDN
                    selectedProvider.name.contains("FlixCloud 2", ignoreCase = true) || selectedProvider.id.contains("flixcloud-2", ignoreCase = true) || selectedProvider.id.contains("flixcloud2", ignoreCase = true) ->
                        com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD_2
                    selectedProvider.name.contains("FlixCloud", ignoreCase = true) || selectedProvider.id.contains("flixcloud", ignoreCase = true) ->
                        com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
                    selectedProvider.name.contains("Vidstream", ignoreCase = true) || selectedProvider.id.contains("vidstream", ignoreCase = true) ->
                        com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM
                    selectedProvider.name.contains("MegaPlay", ignoreCase = true) || selectedProvider.id.contains("megaplay", ignoreCase = true) ->
                        com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
                    else -> null
                }

                val priorityRes = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                    anilistId = anime.id,
                    episode = episode,
                    isDub = isDub,
                    animeTitle = anime.title,
                    preferredServer = targetServerType
                )

                val streamUrl = priorityRes?.result?.streamUrl
                val streamHeaders = priorityRes?.result?.headers.orEmpty()

                if (!streamUrl.isNullOrBlank()) {
                    val inspected = DownloadAudioInspector.inspectDownloadStream(
                        streamUrl = streamUrl,
                        headers = streamHeaders,
                        formatHint = if (streamUrl.contains(".m3u8", true)) "hls" else "mp4"
                    )
                    val scanned = inspected.qualities.takeIf { it.isNotEmpty() }
                        ?: com.nyyrox.aniverse.data.extractor.DirectStreamResolver.scanAvailableQualities(
                            streamUrl = streamUrl,
                            headers = streamHeaders
                        ).map {
                            QualityOption(
                                id = it.id,
                                label = it.label,
                                resolution = it.resolution,
                                approxSize = it.approxSize
                            )
                        }

                    withContext(Dispatchers.Main) {
                        streamInspection = inspected
                        activeResolvedUrl = streamUrl
                        activeResolvedHeaders = streamHeaders
                        if (inspected.hlsAudioTracks.isNotEmpty() && selectedHlsAudioToken == null) {
                            selectedHlsAudioToken = if (selectedAudio.equals("MULTI", ignoreCase = true)) {
                                DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                            } else {
                                DownloadAudioInspector.selectDefaultSingleHlsTrack(inspected.hlsAudioTracks, selectedAudio)?.id
                            }
                        }
                        if (scanned.isNotEmpty()) {
                            scannedQualities = scanned.map {
                                it.copy(directUrl = streamUrl, directHeaders = streamHeaders)
                            }
                            if (scanned.none { it.id.equals(selectedQuality, ignoreCase = true) }) {
                                selectedQuality = scanned.firstOrNull { it.id.equals("1080p", ignoreCase = true) }?.id
                                    ?: scanned.firstOrNull { it.id.equals("720p", ignoreCase = true) }?.id
                                    ?: scanned.first().id
                            }
                        }
                        isScanningQualities = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        isScanningQualities = false
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    isScanningQualities = false
                }
            }
        }
    }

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

    LaunchedEffect(anime.id, episode, selectedAudio, selectedProvider.id) {
        isScanningCaptions = true
        val scanEp = episodesRange?.first ?: episode
        val subs = withContext(Dispatchers.IO) {
            try {
                val resolvedSeason = AnimeSeasonMapper.resolveSeason(anime.title, anime.romajiTitle)
                SubtitleRepository.fetchAllSubtitles(
                    anilistId = anime.id,
                    title = anime.title,
                    episode = scanEp,
                    season = resolvedSeason,
                    isMovie = anime.isMovie,
                    audio = if (selectedAudio.equals("DUB", ignoreCase = true)) "dub" else "sub",
                    activeServerName = selectedProvider.name,
                    romajiTitle = anime.romajiTitle
                )
            } catch (_: Exception) {
                emptyList()
            }
        }
        availableSubtitles = subs
        isScanningCaptions = false
        if (!hasUserEditedCaptions && subs.isNotEmpty()) {
            val availLangs = subs.map { SubtitleRepository.normalizeLanguage(it.language.ifBlank { it.label }) }.distinct()
            val curPref = selectedCaptionLangs.firstOrNull()
            if (curPref == null || availLangs.none { it.equals(curPref, ignoreCase = true) }) {
                val eng = availLangs.firstOrNull { it.equals("English", ignoreCase = true) }
                selectedCaptionLangs = setOfNotNull(eng ?: availLangs.firstOrNull())
            }
        }
    }

    val density = LocalDensity.current
    val base = remember { floatArrayOf(Float.NaN) }
    val dragPx: () -> Float = {
        val off = runCatching { sheetState.requireOffset() }.getOrNull()
        if (off == null) 0f else {
            if (base[0].isNaN() || off < base[0]) base[0] = off
            off - base[0]
        }
    }
    val dragRange = with(density) { 420.dp.toPx() }

    val sheetScrollState = rememberScrollState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Amoled,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 2.dp)
                    .width(36.dp)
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
                .verticalScroll(sheetScrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            val bobT = rememberInfiniteTransition(label = "bob")
            val bob by bobT.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bobY"
            )
            val headerTitle = when {
                anime.isMovie -> "Download Movie"
                episodesRange != null -> "Download Episodes ${episodesRange.first}–${episodesRange.last}"
                else -> "Download Episode $episode"
            }
            Row(
                modifier = Modifier.fillMaxWidth().floatIn(0, dragPx),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationY = (bob - 0.5f) * 5.dp.toPx() }
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, Color(0x30FFFFFF), CircleShape),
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
                        text = when {
                            anime.isMovie -> "${anime.title} • Movie"
                            episodesRange != null -> "${episodesRange.count()} episodes • ${anime.title}"
                            !episodeTitle.isNullOrBlank() -> episodeTitle
                            else -> anime.title
                        },
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, Color(0x26FFFFFF), CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // Audio track selection
            Column(Modifier.floatIn(1, dragPx), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("AUDIO TRACK")
                if (selectedProvider.id.equals("moviebox", ignoreCase = true)) {
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "mb_orig") {
                            val sel = selectedMovieBoxDub == null
                            GlassOption(
                                selected = sel,
                                onClick = { selectedMovieBoxDub = null },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text("Original", color = if (sel) Color.White else Soft, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                        items(movieBoxDubs, key = { "mb_dub_${it.id}" }) { dub ->
                            val sel = selectedMovieBoxDub == dub.id
                            GlassOption(
                                selected = sel,
                                onClick = { selectedMovieBoxDub = dub.id },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(dub.label, color = if (sel) Color.White else Soft, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                } else if (com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(selectedProvider.id)) {
                    val containerTracks = streamInspection?.containerAudioTracks.orEmpty()
                    GlassOption(
                        selected = true,
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when {
                                    containerTracks.size > 1 -> "${containerTracks.size} Audio Tracks Available in File"
                                    containerTracks.size == 1 -> "Audio Track: ${containerTracks.first().label}"
                                    else -> "Multi-Audio (All embedded tracks included)"
                                },
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (containerTracks.size > 1) {
                                Text(
                                    text = containerTracks.joinToString("  •  ") { "Track ${it.trackIndex}: ${it.label}" },
                                    color = Soft,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                } else {
                    val audioOptions = listOf(
                        "SUB" to "Subbed",
                        "DUB" to "Dubbed",
                        "MULTI" to "Multi"
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        audioOptions.forEach { (key, sub) ->
                            val sel = selectedAudio == key
                            GlassOption(
                                selected = sel,
                                onClick = { selectedAudio = key },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(key, color = if (sel) Color.White else Soft, fontSize = 13.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                                    Text(sub, color = if (sel) Soft else Muted, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }

                // HLS audio track selector when resolved stream has multiple/separate #EXT-X-MEDIA:TYPE=AUDIO tracks
                val animeHlsTracks = streamInspection?.hlsAudioTracks.orEmpty()
                if (animeHlsTracks.isNotEmpty()) {
                    Text(
                        text = if (selectedHlsAudioToken == DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN && animeHlsTracks.size > 1) {
                            "HLS Audio (${animeHlsTracks.size} tracks) · all tracks selected"
                        } else {
                            "HLS Audio (${animeHlsTracks.size} tracks)"
                        },
                        color = Soft,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(animeHlsTracks, key = { it.id }) { track ->
                            val sel = selectedHlsAudioToken == track.id
                            GlassOption(
                                selected = sel,
                                onClick = { selectedHlsAudioToken = track.id },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(track.name, color = if (sel) Color.White else Soft, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                                    Text(
                                        text = listOfNotNull(track.language, track.channels, if (track.isDefault) "Default" else null)
                                            .joinToString(" · ").ifBlank { "Single track" },
                                        color = if (sel) Soft else Muted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                        item(key = "anime_hls_all") {
                            val sel = selectedHlsAudioToken == DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                            GlassOption(
                                selected = sel,
                                onClick = { selectedHlsAudioToken = DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("All Audio", color = if (sel) Color.White else Soft, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                                    Text("All ${animeHlsTracks.size} tracks", color = if (sel) Soft else Muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                } else {
                    if (isScanningQualities) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.5.dp,
                                color = Color.White
                            )
                            Text("Scanning HLS audio tracks...", color = Muted, fontSize = 11.sp)
                        }
                    }
                    val containerTracks = streamInspection?.containerAudioTracks.orEmpty()
                    if (!com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(selectedProvider.id) && containerTracks.size > 1) {
                        Text(
                            text = "Available audio in file: ${containerTracks.joinToString(" • ") { it.label }}",
                            color = Soft,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Video Quality selection
            Column(Modifier.floatIn(2, dragPx), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel("VIDEO QUALITY")
                    if (isScanningQualities) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.5.dp,
                                color = Soft
                            )
                            Text("Scanning server...", color = Muted, fontSize = 10.sp)
                        }
                    } else if (scannedQualities.isNotEmpty()) {
                        Text("Verified available", color = Soft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                val isTmdbDirectSel = MovieRepository.isTmdbDirectServerId(selectedProvider.id)
                val useDetailedVariants = scannedQualities.isNotEmpty() &&
                    qualityOptions.any { it.formatTag == "MKV" || it.specTag.isNotBlank() }

                if (isTmdbDirectSel && isScanningQualities && scannedQualities.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF111114))
                                    .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(14.dp))
                            )
                        }
                    }
                } else if (isTmdbDirectSel && !isScanningQualities && scannedQualities.isEmpty()) {
                    val provIdx = availableProviders.indexOfFirst { it.id == selectedProvider.id }
                    val nextProv = if (availableProviders.size > 1 && provIdx >= 0) availableProviders[(provIdx + 1) % availableProviders.size] else null
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF111114))
                            .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No downloadable streams found on ${selectedProvider.name}",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (nextProv != null) {
                                Box(
                                    modifier = Modifier
                                        .mochyPress { selectedProvider = nextProv }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Switch to ${nextProv.name}", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                                    .clickable { rescanNonce++ }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else if (useDetailedVariants) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        qualityOptions.forEach { opt ->
                            val sel = selectedQuality == opt.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) Color(0x1EFFFFFF) else Color(0xFF111114))
                                    .border(
                                        width = if (sel) 1.2.dp else 1.dp,
                                        color = if (sel) Color.White else Color(0x16FFFFFF),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedQuality = opt.id }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(opt.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        if (opt.formatTag.isNotBlank()) {
                                            Text(
                                                text = opt.formatTag,
                                                color = Soft,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x18FFFFFF))
                                                    .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = opt.specTag.ifBlank { opt.resolution },
                                        color = if (sel) Soft else Muted,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (episodesRange != null && opt.id != "Auto") "${opt.approxSize}/ep" else opt.approxSize,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (sel) Color.White else Color.Transparent)
                                        .border(1.2.dp, if (sel) Color.White else Color(0x40FFFFFF), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (sel) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(qualityOptions) { opt ->
                            val sel = selectedQuality == opt.id
                            GlassOption(
                                selected = sel,
                                onClick = { selectedQuality = opt.id },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(opt.label, color = if (sel) Color.White else Soft, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                                    Text(
                                        text = if (episodesRange != null && opt.id != "Auto") "${opt.approxSize}/ep" else opt.approxSize,
                                        color = if (sel) Soft else Muted,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Server selection (extension direct playback = single locked server; otherwise 2-page swipeable Pre-Installed | Extensions)
            Column(Modifier.floatIn(3, dragPx), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("DOWNLOAD SERVER · CHOOSE SOURCE")
                if (isExtensionDirectPlayback && initialProvider != null) {
                    GlassOption(
                        selected = true,
                        onClick = { selectedProvider = initialProvider },
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = initialProvider.name,
                                modifier = Modifier.weight(1f, fill = false),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x18FFFFFF))
                                    .border(0.8.dp, Color(0x33FFFFFF), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(initialProvider.serverBadge.ifBlank { "EXTENSION" }, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                } else {
                    val dlServerScope = androidx.compose.runtime.rememberCoroutineScope()
                    val dlServerPagerState = rememberPagerState(
                        initialPage = if (installedExtensionProviders.any { it.id == selectedProvider.id }) 1 else 0,
                        pageCount = { 2 }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to "Pre-Installed",
                            1 to "Extensions (${installedExtensionProviders.size})"
                        ).forEach { (pageIdx, label) ->
                            val tabSel = dlServerPagerState.currentPage == pageIdx
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (tabSel) Color.White else Color(0x16FFFFFF))
                                    .border(1.dp, if (tabSel) Color.White else Color(0x28FFFFFF), CircleShape)
                                    .clickable { dlServerScope.launch { dlServerPagerState.animateScrollToPage(pageIdx) } }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (tabSel) Color.Black else Soft,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    HorizontalPager(
                        state = dlServerPagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val pageList = if (page == 0) builtinProviders else installedExtensionProviders
                        if (page == 1 && pageList.isEmpty()) {
                            Text(
                                text = "No extensions installed. Install Aniyomi, CloudStream, or Stremio extensions in Plugins.",
                                color = Muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pageList.forEach { prov ->
                                    val sel = selectedProvider.id == prov.id
                                    val isAcdn = prov.name.contains("ACDN", ignoreCase = true)
                                    val isDub = prov.isDub || selectedAudio.equals("DUB", ignoreCase = true)
                                    val isMulti = selectedAudio.equals("MULTI", ignoreCase = true)
                                    val badgeText = when {
                                        page == 1 -> prov.serverBadge.ifBlank { "EXTENSION" }
                                        isAcdn -> "MULTI-AUDIO (SUB + DUB)"
                                        prov.name.contains("Flix", ignoreCase = true) -> if (isMulti) "SUB / DUB" else if (isDub) "ENGLISH DUB" else "JAPANESE SUB"
                                        prov.name.contains("Vidstream", ignoreCase = true) -> if (isMulti) "SUB / DUB" else if (isDub) "ENGLISH DUB" else "JAPANESE SUB"
                                        prov.name.contains("Megaplay", ignoreCase = true) -> if (isMulti) "SUB / DUB" else if (isDub) "ENGLISH DUB" else "JAPANESE SUB"
                                        else -> "DIRECT HD"
                                    }
                                    GlassOption(
                                        selected = sel,
                                        onClick = { selectedProvider = prov },
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterStart,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (page == 1 && prov.pattern.startsWith("http", ignoreCase = true)) {
                                                coil3.compose.AsyncImage(
                                                    model = prov.pattern,
                                                    contentDescription = prov.name,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(RoundedCornerShape(5.dp))
                                                )
                                            }
                                            Text(
                                                text = prov.name,
                                                modifier = Modifier.weight(1f, fill = false),
                                                color = if (sel) Color.White else Soft,
                                                fontSize = 14.sp,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(Color(0x18FFFFFF))
                                                    .border(0.8.dp, Color(0x33FFFFFF), CircleShape)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(badgeText, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                            Spacer(Modifier.weight(1f))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = if (sel) Color.White else Color.Transparent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Captions / Language selection
            Box(Modifier.floatIn(4, dragPx)) {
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
            }

            // Action button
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
        val effectiveAudio = when {
            selectedProvider.id.equals("moviebox", ignoreCase = true) ->
                selectedMovieBoxDub ?: selectedHlsAudioToken ?: "Original"
            MovieRepository.isTmdbDirectServerId(selectedProvider.id) ->
                selectedHlsAudioToken ?: "Multi-Audio"
            !selectedHlsAudioToken.isNullOrBlank() ->
                "$selectedAudio::${selectedHlsAudioToken}"
            else -> selectedAudio
        }
        val effectiveAudioDisplay = when {
            !selectedHlsAudioToken.isNullOrBlank() ->
                DownloadAudioInspector.formatDownloadAudioDisplay(selectedHlsAudioToken)
            selectedProvider.id.equals("moviebox", ignoreCase = true) ->
                movieBoxDubs.firstOrNull { it.id == selectedMovieBoxDub }?.label ?: "Original"
            else -> DownloadAudioInspector.formatDownloadAudioDisplay(effectiveAudio)
        }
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
        val isTmdbDirectFooter = MovieRepository.isTmdbDirectServerId(selectedProvider.id)
        val canDownloadAnime = !isTmdbDirectFooter || scannedQualities.isNotEmpty() || isScanningQualities
        val pickedQualityOpt = qualityOptions.firstOrNull { it.id.equals(selectedQuality, ignoreCase = true) }
        val directUrlForExternal = pickedQualityOpt?.directUrl?.takeIf { it.startsWith("http") } ?: activeResolvedUrl
        val directHeadersForExternal = pickedQualityOpt?.directHeaders?.ifEmpty { activeResolvedHeaders } ?: activeResolvedHeaders
        val triggerExternalAnimeHandoff: () -> Unit = {
            val readyUrl = directUrlForExternal
            val epLabel = if (anime.isMovie) anime.title else "${anime.title} - Ep $episode ($selectedQuality)"
            if (readyUrl != null) {
                DownloadPreferences.launchExternalDownloader(
                    context = context,
                    url = readyUrl,
                    title = epLabel,
                    headers = directHeadersForExternal
                )
            } else {
                android.widget.Toast.makeText(context, "Resolving direct link, try again in a second", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        HorizontalDivider(color = Color(0x18FFFFFF))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Amoled)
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
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${selectedProvider.name} · $selectedQuality · $effectiveAudioDisplay",
                    color = Soft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            val actionLabel = when {
                isTmdbDirectFooter && isScanningQualities && scannedQualities.isEmpty() -> "Scanning Streams..."
                isTmdbDirectFooter && !isScanningQualities && scannedQualities.isEmpty() -> "No Stream Found"
                episodesRange == null && extMode == ExternalDownloaderMode.ASK_EXTERNAL -> "Send to 1DM / External"
                anime.isMovie -> "Download Movie ($selectedQuality)"
                episodesRange != null -> "Download ${episodesRange.count()} Episodes"
                else -> "Download Ep $episode ($selectedQuality)"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .floatIn(5, dragPx)
                        .weight(1f)
                        .height(50.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (canDownloadAnime) 1f else 0.45f }
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White)
                        .zenkaiFocus(shape = RoundedCornerShape(25.dp), interactionSource = source)
                        .clickable(enabled = canDownloadAnime, interactionSource = source, indication = null) {
                            if (episodesRange == null && extMode == ExternalDownloaderMode.ASK_EXTERNAL && directUrlForExternal != null) {
                                storage.saveDownloadSettings(effectiveAudio, selectedQuality, selectedProvider.id)
                                triggerExternalAnimeHandoff()
                                onDismiss()
                                return@clickable
                            }
                            val dispatch: (Uri?) -> Unit = { chosenTree ->
                                storage.saveDownloadSettings(effectiveAudio, selectedQuality, selectedProvider.id)
                                val isMulti = effectiveAudio.contains("MULTI", ignoreCase = true) ||
                                    effectiveAudio.contains("ALL_AUDIO", ignoreCase = true) ||
                                    streamInspection?.multiAudioDetected == true
                                val pinnedCand = initialPinnedCandidate?.takeIf {
                                    it.sourceServerId.equals(selectedProvider.id, ignoreCase = true)
                                }
                                onSelectionHint?.invoke(
                                    com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint(
                                        season = 1,
                                        episode = episode,
                                        streamUrl = directUrlForExternal,
                                        headers = directHeadersForExternal,
                                        format = pickedQualityOpt?.formatTag?.lowercase()?.takeIf { it.isNotBlank() } ?: streamInspection?.format,
                                        expectsMultiAudio = isMulti,
                                        preferredHostTag = pickedQualityOpt?.label,
                                        pinnedCandidate = pinnedCand
                                    )
                                )
                                if (episodesRange != null && onStartBatchDownload != null) {
                                    onStartBatchDownload(episodesRange.toList(), selectedProvider, selectedQuality, effectiveAudio, selectedCaptionLangs, chosenTree)
                                } else {
                                    onStartDownload(selectedProvider, selectedQuality, effectiveAudio, selectedCaptionLangs, chosenTree)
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
                        .graphicsLayer { alpha = if (directUrlForExternal != null) 1f else 0.4f }
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color(0xFF111114))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(25.dp))
                        .clickable(enabled = directUrlForExternal != null) { triggerExternalAnimeHandoff() }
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

/**
 * Shared language-based caption picker for both Anime & Movie/Series download sheets.
 * Selecting a language downloads ALL available caption tracks in that language for offline use.
 */
@Composable
internal fun CaptionLanguageSelectorSection(
    availableSubtitles: List<SubtitleTrack>,
    isLoading: Boolean,
    selectedLanguages: Set<String>,
    onToggleLanguage: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val groupedByLang = remember(availableSubtitles) {
        availableSubtitles
            .distinctBy { it.url }
            .groupBy {
                SubtitleRepository.normalizeLanguage(it.language.ifBlank { it.label })
            }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<SubtitleTrack>>> {
                    it.key.equals("English", ignoreCase = true)
                }.thenByDescending { it.value.size }
                    .thenBy { it.key }
            )
    }

    val matchingCount = remember(groupedByLang, selectedLanguages) {
        if (selectedLanguages.isEmpty()) 0
        else groupedByLang
            .filter { entry -> selectedLanguages.any { it.equals(entry.key, ignoreCase = true) } }
            .sumOf { it.value.size }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Subtitles, null, tint = Muted, modifier = Modifier.size(15.dp))
                SectionLabel("CAPTIONS · CHOOSE LANGUAGES")
            }
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.5.dp,
                        color = Soft
                    )
                    Text("Finding captions...", color = Muted, fontSize = 10.sp)
                }
            } else if (groupedByLang.isNotEmpty()) {
                Text(
                    text = "${availableSubtitles.distinctBy { it.url }.size} found",
                    color = Soft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        val displayOptions: List<Pair<String, Int>> = remember(groupedByLang) {
            if (groupedByLang.isNotEmpty()) {
                groupedByLang.map { it.key to it.value.size }
            } else {
                listOf("English" to 0, "Spanish" to 0, "Hindi" to 0, "Arabic" to 0, "Japanese" to 0)
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "cap_none") {
                val isNone = selectedLanguages.isEmpty()
                GlassOption(
                    selected = isNone,
                    onClick = onClearAll,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "None",
                        color = if (isNone) Color.White else Soft,
                        fontSize = 13.sp,
                        fontWeight = if (isNone) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
            items(displayOptions, key = { it.first }) { (lang, count) ->
                val isSel = selectedLanguages.any { it.equals(lang, ignoreCase = true) }
                GlassOption(
                    selected = isSel,
                    onClick = { onToggleLanguage(lang) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (count > 0) "$lang ($count)" else lang,
                            color = if (isSel) Color.White else Soft,
                            fontSize = 13.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        )
                        if (isSel) {
                            Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }

        Text(
            text = when {
                selectedLanguages.isEmpty() -> "No captions will be downloaded."
                matchingCount > 0 -> "$matchingCount ${selectedLanguages.joinToString(" + ")} caption${if (matchingCount == 1) "" else "s"} will be saved offline."
                else -> "All available ${selectedLanguages.joinToString(" + ")} captions will be saved automatically."
            },
            color = if (matchingCount > 0) Soft else Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 4.dp),
        color = Muted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp
    )
}

@Composable
private fun GlassOption(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    edgeWidth: Dp = if (selected) 1.2.dp else 1.dp,
    contentAlignment: Alignment = Alignment.Center,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "optPress"
    )
    val pop by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 380f),
        label = "optPop"
    )
    val fill = if (selected) Brush.linearGradient(listOf(Color(0x38FFFFFF), Color(0x12FFFFFF)))
    else Brush.linearGradient(listOf(Color(0x14FFFFFF), Color(0x06FFFFFF)))
    val edge = if (selected) Brush.linearGradient(listOf(Color(0xD9FFFFFF), Color(0x40FFFFFF)))
    else Brush.linearGradient(listOf(Color(0x30FFFFFF), Color(0x0AFFFFFF)))
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale * pop; scaleY = scale * pop }
            .clip(shape)
            .background(fill)
            .border(edgeWidth, edge, shape)
            .zenkaiFocus(shape = shape, interactionSource = source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
private fun Modifier.floatIn(index: Int, dragPx: () -> Float): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(80L + index * 55L)
        p.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 240f))
    }
    return this.graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        translationY = (1f - p.value) * 56.dp.toPx() - dragPx() * 0.035f * index
    }
}
