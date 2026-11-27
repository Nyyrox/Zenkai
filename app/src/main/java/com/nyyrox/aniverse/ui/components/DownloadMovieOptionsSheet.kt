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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.nyyrox.aniverse.data.download.DownloadStreamInspection
import com.nyyrox.aniverse.data.movie.MovieDub
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.MovieSeason
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.util.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

private val Amoled = Color(0xFF0F131C)
private val Muted = Color(0xFF94A3B8)
private val Soft = Color(0xFFCBD5E1)

data class MovieQualityOption(
    val id: String,
    val label: String,
    val resolution: String,
    val approxSize: String
)

val MOVIE_QUALITY_OPTIONS = listOf(
    MovieQualityOption("4K", "4K", "3840x2160", "~4.5 GB"),
    MovieQualityOption("1080p", "1080p", "1920x1080", "~1.8 GB"),
    MovieQualityOption("720p", "720p", "1280x720", "~950 MB"),
    MovieQualityOption("480p", "480p", "854x480", "~500 MB"),
    MovieQualityOption("360p", "360p", "640x360", "~260 MB"),
    MovieQualityOption("Auto HD", "Auto HD", "Best Quality", "Optimal")
)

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
    onDismiss: () -> Unit,
    onStartDownload: (quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit,
    onStartBatchDownload: ((season: Int, episodes: List<Int>, quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit)? = null,
    onStartAllSeasonsDownload: ((seasons: List<MovieSeason>, quality: String, dubId: String?, selectedSubtitleLanguages: Set<String>, exportTo: Uri?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val storage = remember { StorageManager(context) }

    var selectedServerId by remember(initialServerId) {
        mutableStateOf(
            initialServerId.takeIf { MovieRepository.isTmdbDirectServerId(it) } ?: "moviebox"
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
        mutableStateOf(false)
    }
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

    // Dynamic quality options derived from currentStreams + inspected HLS master variants
    val qualityOptions = remember(currentStreams, streamInspection) {
        val hlsScanned = streamInspection?.qualities.orEmpty()
        if (currentStreams.size <= 1 && hlsScanned.isNotEmpty()) {
            hlsScanned.map { q ->
                MovieQualityOption(q.id, q.label, q.resolution, q.approxSize)
            }
        } else if (currentStreams.isNotEmpty()) {
            val streamOpts = currentStreams.map { s ->
                val label = s.quality
                val res = when {
                    (s.resolutionNum != null && s.resolutionNum >= 2160) || s.quality.contains("4k", ignoreCase = true) -> "3840x2160"
                    (s.resolutionNum != null && s.resolutionNum >= 1440) || s.quality.contains("1440") || s.quality.contains("2k", ignoreCase = true) -> "2560x1440"
                    s.quality.contains("1080") -> "1920x1080"
                    s.quality.contains("720") -> "1280x720"
                    s.quality.contains("480") -> "854x480"
                    s.quality.contains("360") -> "640x360"
                    else -> "${s.resolutionNum ?: 1080}p"
                }
                MovieQualityOption(
                    id = label,
                    label = label,
                    resolution = res,
                    approxSize = s.sizeLabel ?: "~1.5 GB"
                )
            }.distinctBy { it.id }
            val hasAuto = streamOpts.any { it.id.equals("Auto HD", ignoreCase = true) }
            if (hasAuto) streamOpts else streamOpts + MovieQualityOption("Auto HD", "Auto HD", "Best Quality", "Optimal")
        } else {
            MOVIE_QUALITY_OPTIONS
        }
    }

    val savedQuality = remember { storage.getLastDownloadQuality() }
    var selectedQuality by remember(qualityOptions) {
        mutableStateOf(
            initialQuality
                ?: savedQuality?.takeIf { sq -> qualityOptions.any { it.id.equals(sq, ignoreCase = true) } }
                ?: qualityOptions.firstOrNull { it.id.equals("1080p", ignoreCase = true) }?.id
                ?: qualityOptions.firstOrNull()?.id
                ?: "1080p"
        )
    }

    // Keep selectedQuality synchronized when qualityOptions change
    LaunchedEffect(qualityOptions) {
        if (qualityOptions.isNotEmpty() && qualityOptions.none { it.id.equals(selectedQuality, ignoreCase = true) }) {
            selectedQuality = qualityOptions.firstOrNull { it.id.equals("1080p", ignoreCase = true) }?.id
                ?: qualityOptions.first().id
        }
    }

    val effectiveFetchDubKey = remember(selectedServerId, selectedDub) {
        if (selectedServerId.equals("moviebox", ignoreCase = true)) {
            DownloadAudioInspector.stripHlsAudioTokenForMovieBox(selectedDub)
        } else null
    }

    // Resolve dubs, stream qualities, and captions (MovieBox / CloudStream providers + OpenSubtitles)
    LaunchedEffect(selectedServerId, effectiveFetchDubKey, movieId, type, activeBatchSeason, scanEpisode) {
        isLoadingStreams = true
        isScanningCaptions = true
        withContext(Dispatchers.IO) {
            try {
                coroutineScope {
                    val streamJob = async {
                        try {
                            MovieRepository.fetchMovieStream(
                                id = movieId,
                                type = type,
                                season = activeBatchSeason,
                                episode = scanEpisode,
                                title = title,
                                year = year,
                                dubId = effectiveFetchDubKey,
                                imdbId = imdbId,
                                serverId = selectedServerId
                            )
                        } catch (_: Exception) { null }
                    }
                    val osJob = async {
                        try {
                            SubtitleRepository.fetchOpenSubtitlesByTmdb(
                                tmdbId = movieId,
                                type = type,
                                title = title,
                                season = activeBatchSeason,
                                episode = scanEpisode,
                                imdbId = imdbId
                            )
                        } catch (_: Exception) { emptyList() }
                    }
                    val streamRes = streamJob.await()
                    val osSubs = osJob.await()
                    val mbSubs = streamRes?.subtitles?.mapIndexed { idx, s ->
                        SubtitleTrack(
                            id = s.id,
                            label = s.label,
                            language = SubtitleRepository.normalizeLanguage(s.language),
                            url = s.url,
                            isDefault = s.language.equals("English", ignoreCase = true) && idx == 0,
                            source = "MovieBox"
                        )
                    }.orEmpty()
                    val combinedSubs = (mbSubs + osSubs).distinctBy { it.url }

                    withContext(Dispatchers.Main) {
                        if (streamRes != null) {
                            if (resolvedDubs.isEmpty() && streamRes.dubs.isNotEmpty()) {
                                resolvedDubs = streamRes.dubs
                            }
                            if (streamRes.streams.isNotEmpty()) {
                                currentStreams = streamRes.streams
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

    // Inspect active target stream for HLS #EXT-X-MEDIA audio tracks OR MP4/MKV embedded audio tracks
    LaunchedEffect(currentStreams, selectedQuality) {
        val target = currentStreams.find { it.quality.equals(selectedQuality, ignoreCase = true) }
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
                selectedDub = DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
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
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            text = subtitleText,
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

                // Series Scope / Season Picker (when downloading series)
                if (showSeasonScope) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "DOWNLOAD SCOPE",
                            color = Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (availableSeasons.size > 1) {
                                item(key = "scope_all") {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (downloadAllSeasons) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                            .border(
                                                width = 1.dp,
                                                color = if (downloadAllSeasons) Color.White else Color(0x1AFFFFFF),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { downloadAllSeasons = true }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "All Seasons ($totalSeriesEpisodes)",
                                                color = if (downloadAllSeasons) Color.White else Soft,
                                                fontSize = 13.sp,
                                                fontWeight = if (downloadAllSeasons) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (downloadAllSeasons) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                            items(availableSeasons, key = { "scope_s_${it.seasonNumber}" }) { sItem ->
                                val isSel = !downloadAllSeasons && activeBatchSeason == sItem.seasonNumber
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSel) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                        .border(
                                            width = 1.dp,
                                            color = if (isSel) Color.White else Color(0x1AFFFFFF),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            downloadAllSeasons = false
                                            activeBatchSeason = sItem.seasonNumber
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Season ${sItem.seasonNumber} (${sItem.episodeCount})",
                                        color = if (isSel) Color.White else Soft,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Server Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SERVER",
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MovieRepository.ANIME_TMDB_DIRECT_SERVERS, key = { "dl_srv_${it.first}" }) { (srvKey, srvLabel) ->
                            val isSel = selectedServerId.equals(srvKey, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSel) Color.White else Color(0x1AFFFFFF),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (!isSel) {
                                            selectedServerId = srvKey
                                            currentStreams = emptyList()
                                            resolvedDubs = emptyList()
                                            onServerChange(srvKey)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = srvLabel,
                                        color = if (isSel) Color.White else Soft,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (isSel) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                // Audio Track Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.GraphicEq, null, tint = Muted, modifier = Modifier.size(15.dp))
                            Text(
                                text = "AUDIO TRACK",
                                color = Muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        if (isLoadingDubs || isInspectingAudio) {
                            CircularProgressIndicator(color = Soft, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        }
                    }

                    val hlsAudioTracks = streamInspection?.hlsAudioTracks.orEmpty()
                    val containerTracks = streamInspection?.containerAudioTracks.orEmpty()

                    if (hlsAudioTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "HLS stream · choose specific audio or All Audio (${hlsAudioTracks.size} tracks)",
                                color = Color(0xFF86EFAC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "hls_all") {
                                    val isSel = selectedDub == DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                            .border(
                                                width = 1.dp,
                                                color = if (isSel) Color.White else Color(0x1AFFFFFF),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedDub = DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "All Audio",
                                                color = if (isSel) Color.White else Soft,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = "All ${hlsAudioTracks.size} tracks",
                                                color = if (isSel) Soft else Muted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                                items(hlsAudioTracks, key = { it.id }) { track ->
                                    val isSel = selectedDub == track.id
                                    val subMeta = listOfNotNull(
                                        track.language?.let { DownloadAudioInspector.normalizeAudioLangName(it) }?.takeIf { !it.equals(track.name, true) },
                                        track.channels,
                                        if (track.isDefault) "Default" else null
                                    ).joinToString(" · ").ifBlank { "Single track" }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                            .border(
                                                width = 1.dp,
                                                color = if (isSel) Color.White else Color(0x1AFFFFFF),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedDub = track.id }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = track.name,
                                                color = if (isSel) Color.White else Soft,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = subMeta,
                                                color = if (isSel) Soft else Muted,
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
                                    .background(Color(0x1FFFFFFF))
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (containerTracks.size > 1) "${containerTracks.size} Audio Tracks Available" else "Original Audio",
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = when {
                                                containerTracks.size > 1 -> "Muxed inside ${(streamInspection?.format ?: "mp4").uppercase()}"
                                                containerTracks.size == 1 -> containerTracks.first().label
                                                else -> "Default track"
                                            },
                                            color = if (containerTracks.size > 1) Color(0xFF86EFAC) else Soft,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (containerTracks.size > 1) {
                                        Text(
                                            text = containerTracks.joinToString("  •  ") { "Track ${it.trackIndex}: ${it.label}" },
                                            color = Color(0xFF86EFAC),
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
                                // "Original / Default" Option
                                item {
                                    val isSelected = selectedDub == null
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSelected) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) Color.White else Color(0x1AFFFFFF),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedDub = null }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Original",
                                                color = if (isSelected) Color.White else Soft,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = "Default",
                                                color = if (isSelected) Soft else Muted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }

                                items(resolvedDubs, key = { it.id }) { dub ->
                                    val isSelected = selectedDub == dub.id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSelected) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) Color.White else Color(0x1AFFFFFF),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedDub = dub.id }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = dub.label,
                                                color = if (isSelected) Color.White else Soft,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = "Dubbed",
                                                color = if (isSelected) Soft else Muted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                            if (containerTracks.size > 1) {
                                Text(
                                    text = "Available audio in MP4: ${containerTracks.joinToString(" • ") { it.label }}",
                                    color = Color(0xFF86EFAC),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Video Quality Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.HighQuality, null, tint = Muted, modifier = Modifier.size(15.dp))
                            Text(
                                text = "VIDEO QUALITY",
                                color = Muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        if (isLoadingStreams) {
                            CircularProgressIndicator(color = Soft, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        }
                    }

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(qualityOptions, key = { it.id }) { opt ->
                            val isSel = selectedQuality.equals(opt.id, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) Color(0x26FFFFFF) else Color(0x0DFFFFFF))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSel) Color.White else Color(0x1AFFFFFF),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedQuality = opt.id }
                                    .padding(horizontal = 16.dp, vertical = 11.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = opt.label,
                                        color = if (isSel) Color.White else Soft,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = opt.approxSize,
                                        color = if (isSel) Soft else Muted,
                                        fontSize = 10.5.sp
                                    )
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

                // Action Download Button
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.97f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                    label = "dlPress"
                )

                val selectedDubLabel = resolvedDubs.firstOrNull { it.id == selectedDub }?.label
                    ?: DownloadAudioInspector.formatDownloadAudioDisplay(selectedDub)
                val storageLoc = com.nyyrox.aniverse.data.download.DownloadPreferences.getStorageLocation(context)
                val defaultTree = com.nyyrox.aniverse.data.download.DownloadExporter.defaultTree(context)
                val askEachTime = com.nyyrox.aniverse.data.download.DownloadExporter.askEveryTime(context)
                val saveDestLabel = when {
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

                Text(
                    text = "Saving to: $saveDestLabel",
                    color = if (storageLoc == com.nyyrox.aniverse.data.download.DownloadStorageLocation.EXTERNAL_PUBLIC || defaultTree != null) Color(0xFF86EFAC) else Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                val actionLabel = when {
                    downloadAllSeasons -> "Download All $totalSeriesEpisodes Episodes ($selectedDubLabel • $selectedQuality)"
                    episodesRange != null && activeSeasonEpList.size > 1 -> "Download ${activeSeasonEpList.size} Episodes ($selectedDubLabel • $selectedQuality)"
                    else -> "Download ($selectedDubLabel • $selectedQuality)"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White)
                        .clickable(interactionSource = source, indication = null) {
                            val dispatch: (Uri?) -> Unit = { chosenTree ->
                                storage.saveDownloadSettings(selectedDubLabel, selectedQuality, "moviebox")
                                when {
                                    downloadAllSeasons && onStartAllSeasonsDownload != null -> {
                                        onStartAllSeasonsDownload(availableSeasons, selectedQuality, selectedDub, selectedCaptionLangs, chosenTree)
                                    }
                                    episodesRange != null && onStartBatchDownload != null -> {
                                        onStartBatchDownload(activeBatchSeason, activeSeasonEpList, selectedQuality, selectedDub, selectedCaptionLangs, chosenTree)
                                    }
                                    else -> {
                                        onStartDownload(selectedQuality, selectedDub, selectedCaptionLangs, chosenTree)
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
                    Icon(Icons.Default.Download, null, tint = Color.Black, modifier = Modifier.size(19.dp))
                    Text(
                        text = actionLabel,
                        color = Color.Black,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
