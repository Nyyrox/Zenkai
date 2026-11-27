package com.nyyrox.aniverse.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.data.download.DownloadManager
import com.nyyrox.aniverse.data.download.DownloadStatus
import com.nyyrox.aniverse.data.extractor.StreamServerOption
import com.nyyrox.aniverse.data.movie.MovieDetails
import com.nyyrox.aniverse.data.movie.MovieEpisode
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.MovieStreamResult
import com.nyyrox.aniverse.data.movie.toAnime
import com.nyyrox.aniverse.party.AniverseSupabaseConfig
import com.nyyrox.aniverse.party.MovieRooms
import com.nyyrox.aniverse.party.PartyEntryChip
import com.nyyrox.aniverse.party.PartyReactionsOverlay
import com.nyyrox.aniverse.party.PartySheet
import com.nyyrox.aniverse.party.PartyUser
import com.nyyrox.aniverse.party.WatchPartyController
import com.nyyrox.aniverse.party.WatchRoomRepository
import com.nyyrox.aniverse.player.CinePlayerAudioOption
import com.nyyrox.aniverse.player.CinePlayerProps
import com.nyyrox.aniverse.player.CinePlayerQualityOption
import com.nyyrox.aniverse.player.CinePlayerView
import com.nyyrox.aniverse.player.CineStreamLoader
import com.nyyrox.aniverse.player.IframePlayerView
import com.nyyrox.aniverse.player.MiniPlayerManager
import com.nyyrox.aniverse.ui.components.DownloadMovieOptionsSheet
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MoviePlayerScreen(
    id: Int,
    type: String, // "movie" or "tv"
    initialSeason: Int = 1,
    initialEpisode: Int = 1,
    partyRoomId: String? = null,
    hostPartyOnStart: Boolean = false,
    onOpenMovie: ((id: Int, type: String, title: String?, poster: String?) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDark.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val activity = remember(context) {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is Activity) return@remember ctx
            ctx = ctx.baseContext
        }
        null
    }

    val isTv = type.equals("tv", ignoreCase = true)
    val isMovie = !isTv
    var currentSeason by remember(id, type) { mutableIntStateOf(if (isTv) initialSeason.coerceAtLeast(1) else 1) }
    var currentEpisode by remember(id, type) { mutableIntStateOf(if (isTv) initialEpisode.coerceAtLeast(1) else 1) }
    var selectedDub by remember(id, type) { mutableStateOf<String?>(null) }
    var selectedQuality by remember(id, type) { mutableStateOf<String?>(null) }
    var selectedStreamUrl by remember(id, type) { mutableStateOf<String?>(null) }
    var autoPickedPartialUrl by remember(id, type) { mutableStateOf<String?>(null) }
    var isAutoQuality by remember(id, type) { mutableStateOf(true) }

    val storage = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var isAutoSkipIntroOutro by remember { mutableStateOf(storage.isAutoSkipIntroOutro()) }
    var preferBestQuality by remember { mutableStateOf(storage.isPreferBestQuality()) }
    val downloadManager = remember { DownloadManager.getInstance(context) }
    val movieTasks by downloadManager.movieTasks.collectAsState()
    val downloadedMovies by downloadManager.downloadedMovies.collectAsState()

    var showDownloadOptionsSheet by remember { mutableStateOf(false) }
    var downloadTargetSeason by remember { mutableIntStateOf(1) }
    var downloadTargetEpisode by remember { mutableIntStateOf(1) }
    var downloadTargetEpTitle by remember { mutableStateOf<String?>(null) }
    var downloadTargetRange by remember { mutableStateOf<IntRange?>(null) }

    val installedExtensions by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.installedExtensions.collectAsState()
    val pluginStates by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.plugins.collectAsState()
    val selectedCatalogKeys by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.selectedCatalogKeys.collectAsState()
    val allServers = remember(id, type, currentSeason, currentEpisode, installedExtensions, pluginStates, selectedCatalogKeys) {
        MovieRepository.getMovieServers(id, type, currentSeason, currentEpisode)
    }
    var selectedServerId by remember(id, type) {
        mutableStateOf(
            storage.getPreferredMovieServerId(id, type)?.takeIf { saved ->
                allServers.any { it.id == saved }
            } ?: "moviebox"
        )
    }
    val currentServer = allServers.find { it.id == selectedServerId } ?: allServers.first()

    var details by remember(id, type) { mutableStateOf<MovieDetails?>(null) }
    var episodes by remember(id, type) { mutableStateOf<List<MovieEpisode>>(emptyList()) }
    var streamResult by remember { mutableStateOf<MovieStreamResult?>(null) }
    var isLoadingDetails by remember(id, type) { mutableStateOf(true) }
    var isLoadingStream by remember { mutableStateOf(true) }
    var streamError by remember { mutableStateOf<String?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isScreenExiting by remember { mutableStateOf(false) }

    // Episode toolbar / grid states (matches Anime PlayerScreen)
    val epPageSize = 25
    var selectedEpPage by remember(id, currentSeason) { mutableIntStateOf(0) }
    var isEpisodeGridView by remember { mutableStateOf(false) }

    // MiniPlayer tracking
    val syntheticPlayerId = if (isTv) -(id * 100 + currentSeason) else -id

    DisposableEffect(Unit) {
        MiniPlayerManager.fullScreenOpen = true
        MiniPlayerManager.parked?.let { parked ->
            if (parked.routeAnimeId != id || parked.movieType != type || (isTv && (parked.season != currentSeason || parked.episode != currentEpisode))) {
                MiniPlayerManager.release(context)
            }
        }
        onDispose {
            MiniPlayerManager.fullScreenOpen = false
        }
    }

    // Status bar icons match pure-black video header
    DisposableEffect(activity) {
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            if (controller != null && previous != null) controller.isAppearanceLightStatusBars = previous
        }
    }

    fun toggleFullscreen() {
        val target = !isFullscreen
        isFullscreen = target
        activity?.let { act ->
            val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (target) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var failedStreamUrls by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var activeStreamJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var activeRequestSeq by remember { mutableIntStateOf(0) }
    var slowExtractionElapsed by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub) {
        mutableStateOf(false)
    }
    var embedError by remember(selectedServerId, currentSeason, currentEpisode) {
        mutableStateOf<String?>(null)
    }
    var embedReloadNonce by remember(selectedServerId, currentSeason, currentEpisode) {
        mutableIntStateOf(0)
    }

    var partyController by remember { mutableStateOf<WatchPartyController?>(null) }
    var isPartyBusy by remember { mutableStateOf(false) }
    var showPartySheet by remember { mutableStateOf(false) }
    var partyPinnedServerId by remember(id, type) { mutableStateOf<String?>(null) }
    var activeInternalAudioTrack by remember(id, type, currentSeason, currentEpisode) {
        mutableStateOf<com.nyyrox.aniverse.party.AudioTrackRef?>(null)
    }
    var hasMultiAudioInPlayer by remember(id, type, currentSeason, currentEpisode) { mutableStateOf(false) }
    val isDirectDecryptFirst by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.directDecryptFirst.collectAsState()
    val hybridDecryptServerIds = remember { setOf("vidlink", "vidfast", "vidcore", "vidzee") }
    val isHybridEmbedServer = !currentServer.isDirect &&
        currentServer.id in hybridDecryptServerIds &&
        isDirectDecryptFirst
    var hybridSnifferFallback by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub) {
        mutableStateOf(false)
    }
    val useDirectEngine = currentServer.isDirect || (isHybridEmbedServer && !hybridSnifferFallback)

    fun switchToServer(serverId: String) {
        val s = allServers.find { it.id == serverId }
        val willTryDirect = s != null && (s.isDirect || (s.id in hybridDecryptServerIds && isDirectDecryptFirst))
        activeStreamJob?.cancel()
        activeRequestSeq++
        hybridSnifferFallback = false
        streamResult = null
        streamError = null
        embedError = null
        selectedQuality = null
        selectedStreamUrl = null
        autoPickedPartialUrl = null
        isAutoQuality = true
        slowExtractionElapsed = false
        isLoadingStream = willTryDirect
        selectedServerId = serverId
        storage.savePreferredMovieServerId(id, type, serverId)
        partyController?.localServer(MovieRooms.serverTag(type, serverId))
        Toast.makeText(context, "Switched to ${s?.label ?: "server"}", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(id, type) {
        isLoadingDetails = true
        details = MovieRepository.getDetails(id, type)
        isLoadingDetails = false
    }

    LaunchedEffect(id, type, currentSeason) {
        if (isTv) {
            episodes = MovieRepository.getEpisodes(id, currentSeason)
        }
    }

    LaunchedEffect(isLoadingStream, selectedServerId, currentSeason, currentEpisode, selectedDub) {
        if (isLoadingStream) {
            slowExtractionElapsed = false
            kotlinx.coroutines.delay(25_000L)
            if (isLoadingStream) {
                slowExtractionElapsed = true
            }
        } else {
            slowExtractionElapsed = false
        }
    }

    fun loadDirectStream(targetServerId: String = selectedServerId) {
        val srv = allServers.find { it.id == targetServerId } ?: currentServer
        val canTryDirect = srv.isDirect ||
            (srv.id in hybridDecryptServerIds && isDirectDecryptFirst && !hybridSnifferFallback)
        if (!canTryDirect) {
            activeStreamJob?.cancel()
            activeRequestSeq++
            isLoadingStream = false
            streamError = null
            return
        }
        activeStreamJob?.cancel()
        val reqSeq = ++activeRequestSeq
        isLoadingStream = true
        streamError = null
        slowExtractionElapsed = false
        if (selectedDub != null || !downloadManager.isMovieEpisodeDownloaded(id, currentSeason, currentEpisode)) {
            streamResult = null
        }
        activeStreamJob = scope.launch {
            try {
                if (selectedDub == null && downloadManager.isMovieEpisodeDownloaded(id, currentSeason, currentEpisode)) {
                    val downloadedEp = downloadManager.getDownloadedMovieEpisode(id, currentSeason, currentEpisode)
                    if (downloadedEp != null && com.nyyrox.aniverse.data.download.DownloadExporter.isUriAccessible(context, downloadedEp.filePath)) {
                        val isContent = downloadedEp.filePath.startsWith("content://", ignoreCase = true)
                        val epDir = if (!isContent) java.io.File(downloadedEp.filePath).parentFile else null
                        val playlistFile = if (epDir != null) java.io.File(epDir, "playlist.m3u8") else null
                        val offlinePlayPath = if (playlistFile != null && playlistFile.exists() && playlistFile.length() > 0L) {
                            playlistFile.absolutePath
                        } else {
                            downloadedEp.filePath
                        }
                        val fmt = when {
                            offlinePlayPath.contains(".mkv", ignoreCase = true) -> "mkv"
                            offlinePlayPath.contains(".m3u8", ignoreCase = true) -> "hls"
                            else -> "mp4"
                        }
                        if (reqSeq != activeRequestSeq) return@launch
                        streamResult = MovieStreamResult(
                            success = true,
                            server = "Offline Download",
                            title = downloadedEp.movieTitle,
                            streamUrl = offlinePlayPath,
                            downloadUrl = downloadedEp.filePath,
                            quality = downloadedEp.quality,
                            format = fmt,
                            dubs = emptyList(),
                            streams = listOf(
                                MovieStream(
                                    quality = downloadedEp.quality,
                                    resolutionNum = 1080,
                                    format = fmt,
                                    size = downloadedEp.sizeBytes,
                                    streamUrl = offlinePlayPath,
                                    downloadUrl = downloadedEp.filePath,
                                    downloadFileName = "video.$fmt"
                                )
                            ),
                            subtitles = downloadedEp.subtitles.map { st ->
                                com.nyyrox.aniverse.data.movie.MovieSubtitle(
                                    id = st.id,
                                    label = st.label,
                                    language = st.language,
                                    url = st.url
                                )
                            }
                        )
                        isLoadingStream = false
                        return@launch
                    }
                }

                val activeDetails = details ?: MovieRepository.getDetails(id, type)?.also { details = it }
                val res = MovieRepository.fetchMovieStream(
                    id = id,
                    type = type,
                    season = currentSeason,
                    episode = currentEpisode,
                    title = activeDetails?.title,
                    year = activeDetails?.year,
                    dubId = selectedDub,
                    imdbId = activeDetails?.imdbId,
                    serverId = srv.id,
                    onPartialResult = { partial ->
                        scope.launch {
                            if (reqSeq != activeRequestSeq) return@launch
                            streamResult = partial
                            if (selectedStreamUrl == null) {
                                val firstPick = if (preferBestQuality) {
                                    com.nyyrox.aniverse.data.movie.pickBestQualityStream(partial.streams)
                                } else {
                                    com.nyyrox.aniverse.data.movie.pickOptimalAutoStream(partial.streams)
                                }
                                val pickedUrl = firstPick?.streamUrl ?: partial.streamUrl
                                autoPickedPartialUrl = pickedUrl
                                selectedStreamUrl = pickedUrl
                            }
                            isLoadingStream = false
                            streamError = null
                        }
                    }
                )
                if (reqSeq != activeRequestSeq) return@launch
                if (res?.success == true) {
                    streamResult = res
                    val currentQuals = res.streams.map { it.quality }
                    val currentUrls = res.streams.map { it.streamUrl }
                    if (selectedStreamUrl != null && (selectedStreamUrl !in currentUrls || selectedStreamUrl == autoPickedPartialUrl)) {
                        selectedStreamUrl = null
                        autoPickedPartialUrl = null
                    }
                    if (selectedQuality !in currentQuals) {
                        selectedQuality = null
                        if (selectedStreamUrl == null) isAutoQuality = true
                    }
                    streamError = null
                } else {
                    streamResult = res
                    if (!srv.isDirect) {
                        // Hybrid decrypt failed cleanly -> fall back seamlessly to WebView StreamSniffer / IframePlayerView
                        hybridSnifferFallback = true
                        streamError = null
                    } else {
                        streamError = res?.error ?: "Could not load stream from ${srv.label}"
                        // Auto-advance only when the default MovieBox server fails in solo mode; NEVER break WatchParty sync!
                        if (srv.id == "moviebox" && partyController?.isPartyGuest != true) {
                            val embedFallback = allServers.find { !it.isDirect && it.embedUrl.isNotBlank() }
                            if (embedFallback != null) {
                                Toast.makeText(context, "${srv.label} unavailable, switching to ${embedFallback.label}...", Toast.LENGTH_SHORT).show()
                                selectedServerId = embedFallback.id
                                storage.savePreferredMovieServerId(id, type, embedFallback.id)
                                isLoadingStream = false
                                streamError = null
                            }
                        }
                    }
                }
                if (reqSeq == activeRequestSeq) {
                    isLoadingStream = false
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (reqSeq != activeRequestSeq) return@launch
                if (!srv.isDirect) {
                    hybridSnifferFallback = true
                    streamError = null
                } else {
                    streamError = e.message ?: "Stream extraction error"
                    if (srv.id == "moviebox" && partyController?.isPartyGuest != true) {
                        val embedFallback = allServers.find { !it.isDirect && it.embedUrl.isNotBlank() }
                        if (embedFallback != null) {
                            Toast.makeText(context, "${srv.label} error, switching to ${embedFallback.label}...", Toast.LENGTH_SHORT).show()
                            selectedServerId = embedFallback.id
                            storage.savePreferredMovieServerId(id, type, embedFallback.id)
                            streamError = null
                        }
                    }
                }
                isLoadingStream = false
            }
        }
    }

    LaunchedEffect(
        id, type, currentSeason, currentEpisode, selectedDub,
        selectedServerId, partyRoomId, partyController != null,
        isDirectDecryptFirst, hybridSnifferFallback
    ) {
        if (!partyRoomId.isNullOrBlank() && partyController == null) {
            isLoadingStream = true
            return@LaunchedEffect
        }
        if (useDirectEngine) {
            loadDirectStream(selectedServerId)
        } else {
            activeStreamJob?.cancel()
            activeRequestSeq++
            isLoadingStream = false
            streamError = null
        }
    }

    // ── Watch Together State (aligned with PlayerScreen) ──
    val effectiveSelectedDub = selectedDub ?: streamResult?.dubs?.firstOrNull { it.selected }?.id
    val liveMovieHostState by androidx.compose.runtime.rememberUpdatedState(
        com.nyyrox.aniverse.party.HostState(
            episode = MovieRooms.packEp(if (isTv) currentSeason else 1, if (isTv) currentEpisode else 1),
            server = MovieRooms.serverTag(type, selectedServerId),
            audio = if (selectedDub != null) "dub" else "sub",
            dub = effectiveSelectedDub,
            audioTrack = activeInternalAudioTrack,
            isMultiAudioStream = hasMultiAudioInPlayer,
            isLoadingStream = isLoadingStream,
        )
    )

    val userProfile = remember { storage.getUserProfile() }
    val partyUser = remember(userProfile) {
        val uname = userProfile.username.ifBlank { "Otaku" }
        val dname = userProfile.displayName.ifBlank { uname }
        PartyUser(
            id = userProfile.id?.takeIf { it.isNotBlank() && it != "guest" },
            username = uname,
            displayName = dname,
            avatar = userProfile.avatarUrl.takeIf { it.isNotBlank() },
            effectId = userProfile.textEffectId,
            fontId = userProfile.equippedFontStyle,
            colorId = userProfile.nameColor
        )
    }

    LaunchedEffect(partyRoomId) {
        if (!partyRoomId.isNullOrBlank() && partyController == null) {
            isPartyBusy = true
            try {
                partyController = WatchPartyController.join(
                    scope = scope,
                    cfg = AniverseSupabaseConfig,
                    user = partyUser,
                    roomId = partyRoomId,
                    animeId = id,
                    current = { liveMovieHostState }
                )
            } catch (e: Exception) {
                android.util.Log.e("MoviePlayerScreen", "Failed to join watch party", e)
            } finally {
                isPartyBusy = false
            }
        }
    }

    LaunchedEffect(hostPartyOnStart, details?.title) {
        if (hostPartyOnStart && partyController == null && details != null) {
            isPartyBusy = true
            try {
                partyController = WatchPartyController.host(
                    scope = scope,
                    cfg = AniverseSupabaseConfig,
                    user = partyUser,
                    animeId = id,
                    animeTitle = details?.title ?: "Watching",
                    current = { liveMovieHostState }
                )
            } catch (e: Exception) {
                android.util.Log.e("MoviePlayerScreen", "Failed to host watch party", e)
            } finally {
                isPartyBusy = false
            }
        }
    }

    LaunchedEffect(partyController) {
        val ctrl = partyController ?: return@LaunchedEffect
        if (!ctrl.isHost) {
            if (isTv) {
                val (initS, initE) = MovieRooms.unpackEp(ctrl.initialEpisode)
                if (initS > 0 && initS != currentSeason) currentSeason = initS
                if (initE > 0 && initE != currentEpisode) currentEpisode = initE
            }
            val initProvRaw = MovieRooms.of(ctrl.initialServer, id, ctrl.initialEpisode)?.provider
                ?: ctrl.initialServer.substringAfterLast(':')
            val initProvMatch = allServers.firstOrNull {
                it.id.equals(initProvRaw, ignoreCase = true) || it.label.equals(initProvRaw, ignoreCase = true)
            }
            if (initProvMatch != null) {
                partyPinnedServerId = initProvMatch.id
                if (!initProvMatch.id.equals(selectedServerId, ignoreCase = true)) {
                    selectedServerId = initProvMatch.id
                }
            }
        }
        ctrl.onEpisode = { packed ->
            if (isTv) {
                val (s, e) = MovieRooms.unpackEp(packed)
                if (s > 0 && s != currentSeason) currentSeason = s
                if (e > 0 && e != currentEpisode) currentEpisode = e
            }
        }
        ctrl.onServer = { srvTag ->
            val rawProv = MovieRooms.of(srvTag, id, 1)?.provider ?: srvTag.substringAfterLast(':')
            val matched = allServers.firstOrNull {
                it.id.equals(rawProv, ignoreCase = true) || it.label.equals(rawProv, ignoreCase = true)
            }
            if (matched != null) {
                partyPinnedServerId = matched.id
                if (!matched.id.equals(selectedServerId, ignoreCase = true)) {
                    selectedServerId = matched.id
                }
            }
        }
        ctrl.onDubId = { dubId ->
            if (dubId.isNotBlank() && dubId != selectedDub) {
                selectedDub = dubId
            }
        }
        ctrl.onDub = { wantDub ->
            val dubsList = streamResult?.dubs.orEmpty()
            val match = if (wantDub) {
                dubsList.firstOrNull { it.label.contains("english", ignoreCase = true) || it.label.contains("dub", ignoreCase = true) }
            } else {
                dubsList.firstOrNull { it.label.contains("original", ignoreCase = true) || it.label.contains("sub", ignoreCase = true) || it.selected }
                    ?: dubsList.firstOrNull()
            }
            if (match != null && match.id != selectedDub) {
                selectedDub = match.id
            }
        }
    }

    LaunchedEffect(currentSeason, currentEpisode) {
        if (partyController?.isHost == true) {
            partyController?.localEpisode(MovieRooms.packEp(if (isTv) currentSeason else 1, if (isTv) currentEpisode else 1))
        }
    }
    LaunchedEffect(selectedServerId) {
        if (partyController?.isHost == true) {
            partyController?.localServer(MovieRooms.serverTag(type, selectedServerId))
        }
    }
    LaunchedEffect(selectedDub, effectiveSelectedDub) {
        if (partyController?.isHost == true) {
            partyController?.localDub(effectiveSelectedDub)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            partyController?.destroy()
            partyController = null
        }
    }

    // Stream & track models
    val activeStream: MovieStream? = remember(streamResult, selectedQuality, selectedStreamUrl, preferBestQuality) {
        val list = streamResult?.streams ?: emptyList()
        if (selectedStreamUrl != null) {
            list.find { it.streamUrl == selectedStreamUrl }
        } else {
            null
        } ?: if (selectedQuality != null) {
            list.find { it.quality.equals(selectedQuality, ignoreCase = true) }
        } else {
            null
        } ?: if (preferBestQuality) {
            com.nyyrox.aniverse.data.movie.pickBestQualityStream(list)
        } else {
            com.nyyrox.aniverse.data.movie.pickOptimalAutoStream(list)
        } ?: list.firstOrNull()
    }
    val currentStreamUrl = activeStream?.streamUrl?.ifBlank { streamResult?.streamUrl.orEmpty() } ?: streamResult?.streamUrl.orEmpty()
    val activeServerDisplay = if (currentServer.id == "moviebox" &&
        streamResult?.success == true &&
        !streamResult?.server.isNullOrBlank() &&
        !streamResult?.server.equals("MovieBox", ignoreCase = true)
    ) {
        "${currentServer.label} · ${streamResult?.server}"
    } else {
        currentServer.label
    }

    var extraTmdbSubtitles by remember(id, type, currentSeason, currentEpisode) {
        mutableStateOf<List<SubtitleTrack>>(emptyList())
    }
    LaunchedEffect(id, type, currentSeason, currentEpisode, details?.imdbId) {
        try {
            extraTmdbSubtitles = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.fetchOpenSubtitlesByTmdb(
                tmdbId = id,
                type = type,
                title = details?.title.orEmpty(),
                season = currentSeason,
                episode = currentEpisode,
                imdbId = details?.imdbId
            )
        } catch (_: Exception) {}
    }

    val subtitleTracks: List<SubtitleTrack> = remember(streamResult, extraTmdbSubtitles, currentServer.label) {
        val isOffline = streamResult?.server == "Offline Download"
        val activeSrvLabel = streamResult?.server?.takeIf { it.isNotBlank() && !isOffline } ?: currentServer.label
        val serverResultSubs = streamResult?.subtitles?.map { sub ->
            val srcLabel = if (isOffline) {
                "Downloaded"
            } else {
                sub.source?.takeIf { it.isNotBlank() } ?: activeSrvLabel
            }
            SubtitleTrack(
                id = sub.id,
                url = sub.url,
                language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(sub.language),
                label = sub.label,
                isDefault = sub.language.equals("English", ignoreCase = true) && !srcLabel.equals("OpenSubtitles", ignoreCase = true),
                source = srcLabel
            )
        } ?: emptyList()
        val nativeServerSubs = serverResultSubs.filter { !it.source.equals("OpenSubtitles", ignoreCase = true) }
        val fallbackResultSubs = serverResultSubs.filter { it.source.equals("OpenSubtitles", ignoreCase = true) }
        if (isOffline && serverResultSubs.isNotEmpty()) {
            serverResultSubs.distinctBy { it.url }
        } else {
            // Strictly prioritize active server captions BEFORE OpenSubtitles
            (nativeServerSubs + fallbackResultSubs + extraTmdbSubtitles).distinctBy { it.url }
        }
    }

    val externalAudioTracks = remember(streamResult?.dubs, selectedDub) {
        (streamResult?.dubs ?: emptyList()).map { dub ->
            CinePlayerAudioOption(
                id = dub.id,
                label = dub.label,
                isSelected = if (selectedDub != null) dub.id == selectedDub else dub.selected
            )
        }
    }

    val externalQualityTracks = remember(streamResult?.streams, selectedQuality, selectedStreamUrl, currentStreamUrl) {
        (streamResult?.streams ?: emptyList()).map { s ->
            val sizeText = s.sizeLabel ?: s.size?.let { com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.formatBytes(it) }
            val isSel = if (!selectedStreamUrl.isNullOrBlank()) {
                s.streamUrl == selectedStreamUrl
            } else {
                currentStreamUrl == s.streamUrl
            }
            CinePlayerQualityOption(
                id = s.quality,
                label = s.quality + (sizeText?.let { " ($it)" } ?: ""),
                isSelected = isSel,
                streamUrl = s.streamUrl,
                resolutionNum = s.resolutionNum,
                sizeLabel = sizeText,
                sizeBytes = s.size
            )
        }
    }

    val playerServerOptions = remember(allServers, selectedServerId, currentStreamUrl, isDirectDecryptFirst) {
        allServers.map { srv ->
            val supportsNative = srv.isDirect || (srv.id in hybridDecryptServerIds && isDirectDecryptFirst)
            StreamServerOption(
                serverId = srv.id,
                serverName = srv.label,
                streamUrl = when {
                    srv.id == selectedServerId && currentStreamUrl.isNotBlank() -> currentStreamUrl
                    supportsNative -> "direct://${srv.id}"
                    else -> srv.embedUrl
                },
                isHls = supportsNative
            )
        }
    }

    val currentEpObj = if (isTv) episodes.find { it.episodeNumber == currentEpisode } else null
    val epName = currentEpObj?.name
    val maxEpisodeInSeason = episodes.size.coerceAtLeast(1)

    val currentTaskKey = if (isTv) "$id:s${currentSeason}_e$currentEpisode" else "$id:movie"
    val currentMovieTask = movieTasks[currentTaskKey]
    val isCurrentDownloading = currentMovieTask != null &&
        (currentMovieTask.status == DownloadStatus.DOWNLOADING || currentMovieTask.status == DownloadStatus.QUEUED)
    val isCurrentDownloaded = remember(downloadedMovies, id, currentSeason, currentEpisode) {
        downloadManager.isMovieEpisodeDownloaded(id, currentSeason, currentEpisode)
    }

    fun handleDownloadClick() {
        if (isCurrentDownloaded) {
            Toast.makeText(context, "Already downloaded for offline playback!", Toast.LENGTH_SHORT).show()
            return
        }
        if (isCurrentDownloading) {
            val pct = ((currentMovieTask?.progress ?: 0f).coerceIn(0f, 1f) * 100f).toInt()
            Toast.makeText(context, "Download in progress: $pct%", Toast.LENGTH_SHORT).show()
            return
        }
        downloadTargetSeason = currentSeason
        downloadTargetEpisode = currentEpisode
        val epDot = epName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
        downloadTargetEpTitle = if (isTv) "S$currentSeason E$currentEpisode$epDot" else details?.title
        downloadTargetRange = null
        showDownloadOptionsSheet = true
    }

    // Drag-down-to-miniplayer geometry (exact match with PlayerScreen)
    val dragProgress = remember { Animatable(0f) }
    val screenW = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenH = with(density) { configuration.screenHeightDp.dp.toPx() }
    val miniW = with(density) { 208.dp.toPx() }
    val miniH = miniW / (16f / 9f)
    val horizontalMargin = with(density) { 12.dp.toPx() }
    val bottomClearance = with(density) { 110.dp.toPx() }
    val targetMiniX = (screenW - miniW - horizontalMargin).coerceAtLeast(0f)
    val targetMiniY = (screenH - miniH - bottomClearance).coerceAtLeast(0f)
    val targetScale = (miniW / screenW.coerceAtLeast(1f)).coerceIn(0.35f, 0.70f)
    val maxDragPx = with(density) { 260.dp.toPx() }

    LaunchedEffect(id, currentSeason, currentEpisode) {
        dragProgress.snapTo(0f)
        isScreenExiting = false
    }

    val handleExit: () -> Unit = {
        if (!isScreenExiting) {
            isScreenExiting = true
            scope.launch {
                if (useDirectEngine && partyController == null) {
                    MiniPlayerManager.startAtCollapsed = false
                    MiniPlayerManager.parkRequest = MiniPlayerManager.ParkRequest(
                        routeAnimeId = id,
                        episode = if (isTv) currentEpisode else 1,
                        providerId = null,
                        movieType = type,
                        season = currentSeason
                    )
                    MiniPlayerManager.parkNow?.invoke()
                }
                MiniPlayerManager.fullScreenOpen = false
                onBack()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isScreenExiting = true
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            toggleFullscreen()
        } else {
            handleExit()
        }
    }

    LaunchedEffect(currentEpisode, episodes.size) {
        if (isTv) {
            val idx = episodes.indexOfFirst { it.episodeNumber == currentEpisode }
            if (idx >= 0) {
                val targetPage = idx / epPageSize
                if (targetPage != selectedEpPage) selectedEpPage = targetPage
            }
        }
    }

    // Pure monochrome surface palette matching PlayerScreen
    val progress = dragProgress.value
    val bgAlpha = if (!isFullscreen) (1f - progress * 1.6f).coerceIn(0f, 1f) else 1f
    val playerBg = if (isDark) Color(0xFF0A0A0A) else Color.White
    val playerSurface = if (isDark) Color(0xFF121212) else Color(0xFFF5F5F5)
    val playerSurfaceElevated = if (isDark) Color(0xFF1C1C1C) else Color(0xFFEFEFEF)
    val playerBorder = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    val playerTextPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val playerTextSecondary = if (isDark) Color(0xFFA3A3A3) else Color(0xFF525252)
    val playerTextMuted = Color(0xFF737373)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else playerBg.copy(alpha = bgAlpha))
            .then(if (!isFullscreen) Modifier.navigationBarsPadding() else Modifier)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullscreen) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(if (isDark) Color.Black.copy(alpha = bgAlpha) else Color.White.copy(alpha = bgAlpha))
                )
            }

            // ───────── VIDEO PLAYER CONTAINER (morphs to miniplayer on drag) ─────────
            Box(
                modifier = (if (isFullscreen) {
                    Modifier.fillMaxSize().background(Color.Black)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .graphicsLayer {
                            if (progress > 0f) {
                                val s = lerp(1f, targetScale, progress)
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0f, 0f)
                                translationX = lerp(0f, targetMiniX, progress)
                                translationY = lerp(0f, targetMiniY, progress)
                                shadowElevation = (progress * 16f).dp.toPx()
                                shape = RoundedCornerShape((progress * 16f).dp)
                                clip = progress > 0.04f
                            }
                        }
                        .background(Color.Black)
                }).onGloballyPositioned {
                    if (progress == 0f && !isScreenExiting && !isFullscreen) {
                        MiniPlayerManager.videoSlot = it.boundsInRoot()
                    }
                }
            ) {
                key(currentSeason, currentEpisode, selectedServerId, selectedDub) {
                    val savedPos = remember(id, currentSeason, currentEpisode) {
                        storage.getMoviePosition(id, currentSeason, currentEpisode)
                    }
                    val adopting = remember(syntheticPlayerId, currentEpisode, currentStreamUrl) {
                        MiniPlayerManager.peek(syntheticPlayerId, if (isTv) currentEpisode else 1, currentStreamUrl) != null
                    }

                    var showLoadingServerDialog by remember { mutableStateOf(false) }

                    @Composable
                    fun LoadingTopControlsOverlay() {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .clickable {
                                        if (isFullscreen) toggleFullscreen() else handleExit()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                                        .clickable { showLoadingServerDialog = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Dns,
                                        contentDescription = "Switch Server",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeServerDisplay,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .clickable { toggleFullscreen() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                        contentDescription = "Fullscreen",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showLoadingServerDialog) {
                        AlertDialog(
                            onDismissRequest = { showLoadingServerDialog = false },
                            containerColor = Color(0xFF141418),
                            titleContentColor = Color.White,
                            title = {
                                Text("Switch Server", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 320.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    allServers.forEach { srv ->
                                        val isSel = srv.id == selectedServerId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSel) Color.White.copy(alpha = 0.14f)
                                                    else Color.White.copy(alpha = 0.05f)
                                                )
                                                .clickable {
                                                    showLoadingServerDialog = false
                                                    if (partyController?.isPartyGuest == true) {
                                                        Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        switchToServer(srv.id)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = srv.label,
                                                color = if (isSel) Color.White else Color(0xFFD0D0D8),
                                                fontSize = 13.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (isSel) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showLoadingServerDialog = false }) {
                                    Text("Close", color = Color.White)
                                }
                            }
                        )
                    }

                    if (MiniPlayerManager.expanding) {
                        Box(Modifier.fillMaxSize().background(Color.Black))
                    } else if (useDirectEngine) {

                        if (isLoadingStream && !adopting) {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CineStreamLoader(
                                        subtitle = if (slowExtractionElapsed) {
                                            "Taking longer than usual — wait or switch server"
                                        } else if (!currentServer.isDirect) {
                                            "Decrypting ${currentServer.label}..."
                                        } else {
                                            "Loading ${currentServer.label}..."
                                        }
                                    )
                                }
                                Box(Modifier.align(Alignment.TopCenter)) {
                                    LoadingTopControlsOverlay()
                                }
                            }
                        } else if (streamError != null && currentStreamUrl.isBlank()) {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(20.dp)
                                    ) {
                                        Text(
                                            text = streamError ?: "Stream unavailable",
                                            color = Color(0xFFB4B4BC),
                                            fontSize = 13.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(Color.White)
                                                    .clickable { loadDirectStream() }
                                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                Text("Retry", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            }
                                            val fallback = allServers.dropWhile { it.id != currentServer.id }.drop(1).firstOrNull { it.isDirect || it.embedUrl.isNotBlank() }
                                                ?: allServers.find { !it.isDirect && it.embedUrl.isNotBlank() }
                                            if (fallback != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color(0xFF222226))
                                                        .clickable { switchToServer(fallback.id) }
                                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                                ) {
                                                    Text("Switch to ${fallback.label}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                                Box(Modifier.align(Alignment.TopCenter)) {
                                    LoadingTopControlsOverlay()
                                }
                            }
                        } else if (currentStreamUrl.isNotBlank() || adopting) {
                            val effectiveStreamHeaders = activeStream?.headers?.takeIf { it.isNotEmpty() }
                                ?: streamResult?.headers
                                ?: emptyMap()
                            val nextEpObj = if (isTv) episodes.find { it.episodeNumber == currentEpisode + 1 } else null
                            val hasPrevEp = isTv && currentEpisode > 1
                            val hasNextEp = isTv && (nextEpObj != null || currentEpisode < maxEpisodeInSeason)

                            CinePlayerView(
                                props = CinePlayerProps(
                                    title = details?.title ?: "Playing",
                                    episode = if (isTv) currentEpisode else 1,
                                    episodeTitle = if (isTv) epName else details?.tagline?.takeIf { it.isNotBlank() },
                                    nextEpisodeTitle = nextEpObj?.name,
                                    nextEpisodeImage = nextEpObj?.stillUrl?.takeIf { it.isNotBlank() }
                                        ?: details?.backdropUrl
                                        ?: details?.posterUrl,
                                    posterUrl = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: details?.posterUrl,
                                    streamUrl = currentStreamUrl,
                                    isDirectStream = true,
                                    isDub = selectedDub != null,
                                    audioMode = selectedDub?.let { "DUB" },
                                    headers = effectiveStreamHeaders,
                                    externalSubtitles = subtitleTracks,
                                    isFullscreen = isFullscreen,
                                    onToggleFullscreen = { toggleFullscreen() },
                                    onBack = handleExit,
                                    onCollapseToMiniPlayer = if (partyController == null) handleExit else null,
                                    onDragDownDelta = if (partyController == null) { dy ->
                                        if (!isScreenExiting) {
                                            val next = (dy / maxDragPx).coerceIn(0f, 1f)
                                            scope.launch { dragProgress.snapTo(next) }
                                        }
                                    } else null,
                                    onDragDownRelease = if (partyController == null) { dy ->
                                        if (!isScreenExiting) {
                                            val releaseProg = (dy / maxDragPx).coerceIn(0f, 1f)
                                            scope.launch {
                                                if (releaseProg > 0.35f) {
                                                    isScreenExiting = true
                                                    dragProgress.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                                                    MiniPlayerManager.startAtCollapsed = true
                                                    MiniPlayerManager.parkRequest = MiniPlayerManager.ParkRequest(
                                                        routeAnimeId = id,
                                                        episode = if (isTv) currentEpisode else 1,
                                                        providerId = null,
                                                        movieType = type,
                                                        season = currentSeason
                                                    )
                                                    MiniPlayerManager.parkNow?.invoke()
                                                    MiniPlayerManager.fullScreenOpen = false
                                                    onBack()
                                                } else {
                                                    dragProgress.animateTo(
                                                        0f,
                                                        spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy)
                                                    )
                                                }
                                            }
                                        }
                                    } else null,
                                    initialTimeMs = savedPos,
                                    anilistId = syntheticPlayerId,
                                    season = currentSeason,
                                    maxEpisode = if (isTv) maxEpisodeInSeason else 1,
                                    hasPreviousEpisode = hasPrevEp,
                                    onPreviousEpisode = {
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can change episodes", Toast.LENGTH_SHORT).show()
                                        } else if (isTv && currentEpisode > 1) {
                                            currentEpisode -= 1
                                        }
                                    },
                                    hasNextEpisode = hasNextEp,
                                    onNextEpisode = {
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can change episodes", Toast.LENGTH_SHORT).show()
                                        } else if (isTv && hasNextEp) {
                                            currentEpisode += 1
                                        }
                                    },
                                    availableServers = playerServerOptions,
                                    onSelectServer = { srvOpt ->
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                        } else {
                                            switchToServer(srvOpt.serverId)
                                        }
                                    },
                                    serverName = activeServerDisplay,
                                    externalAudioTracks = externalAudioTracks,
                                    onSelectAudioTrack = { track ->
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can switch audio", Toast.LENGTH_SHORT).show()
                                        } else {
                                            selectedDub = track.id
                                            partyController?.localDub(track.id)
                                            Toast.makeText(context, "Loading ${track.label}...", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onActiveAudioTracksState = { selTrack, isMulti ->
                                        activeInternalAudioTrack = selTrack?.let {
                                            com.nyyrox.aniverse.party.AudioTrackRef(it.label, it.language)
                                        }
                                        hasMultiAudioInPlayer = isMulti
                                    },
                                    externalQualityTracks = externalQualityTracks,
                                    isAutoQuality = isAutoQuality,
                                    onSelectAutoQuality = {
                                        isAutoQuality = true
                                        selectedQuality = null
                                        selectedStreamUrl = null
                                        Toast.makeText(context, "Quality: Auto", Toast.LENGTH_SHORT).show()
                                    },
                                    onSelectQualityTrack = { qual ->
                                        isAutoQuality = false
                                        selectedQuality = qual.id
                                        selectedStreamUrl = qual.streamUrl
                                        Toast.makeText(context, "Locked to ${qual.id}", Toast.LENGTH_SHORT).show()
                                    },
                                    onAutoSwitchQualityTrack = { qual ->
                                        selectedQuality = qual.id
                                        selectedStreamUrl = qual.streamUrl
                                    },
                                    onDownload = { handleDownloadClick() },
                                    isDownloaded = isCurrentDownloaded,
                                    isDownloading = isCurrentDownloading,
                                    onProgressUpdate = { currentMs, durationMs ->
                                        storage.saveMovieProgress(
                                            id = id,
                                            type = type,
                                            title = details?.title ?: "Watching",
                                            poster = details?.poster,
                                            backdrop = details?.backdrop,
                                            season = currentSeason,
                                            episode = currentEpisode,
                                            positionMs = currentMs,
                                            durationMs = durationMs
                                        )
                                    },
                                    onPlaybackFailed = {
                                        val failedResNum = activeStream?.resolutionNum
                                        val allCands = streamResult?.streams.orEmpty()
                                        val sameResUntried = failedResNum?.let { resN ->
                                            allCands.firstOrNull { cand ->
                                                cand.resolutionNum == resN &&
                                                    cand.streamUrl != currentStreamUrl &&
                                                    cand.streamUrl !in failedStreamUrls
                                            }
                                        }
                                        val nextUntried = if (isAutoQuality) {
                                            sameResUntried ?: allCands.firstOrNull { cand ->
                                                cand.streamUrl != currentStreamUrl && cand.streamUrl !in failedStreamUrls
                                            }
                                        } else {
                                            sameResUntried
                                        }
                                        if (nextUntried != null) {
                                            failedStreamUrls = failedStreamUrls + currentStreamUrl
                                            selectedQuality = nextUntried.quality
                                            selectedStreamUrl = nextUntried.streamUrl
                                            Toast.makeText(context, "Trying alternate ${currentServer.label} link (${nextUntried.quality})...", Toast.LENGTH_SHORT).show()
                                        } else if (!currentServer.isDirect) {
                                            Toast.makeText(context, "Direct stream failed — switching to ${currentServer.label} sniffer...", Toast.LENGTH_SHORT).show()
                                            streamResult = null
                                            streamError = null
                                            hybridSnifferFallback = true
                                        } else {
                                            streamError = "${currentServer.label} link failed to play. Try another server."
                                            streamResult = null
                                        }
                                    },
                                    watchPartyController = partyController,
                                    onWatchTogetherClick = { showPartySheet = true },
                                    isAutoSkipIntroOutro = isAutoSkipIntroOutro,
                                    onToggleAutoSkipIntroOutro = { checked ->
                                        isAutoSkipIntroOutro = checked
                                        storage.setAutoSkipIntroOutro(checked)
                                    },
                                    isMovie = isMovie,
                                    isSeries = isTv,
                                    tmdbId = id,
                                    imdbId = details?.imdbId,
                                    preferBestQuality = preferBestQuality,
                                    onTogglePreferBestQuality = { checked ->
                                        preferBestQuality = checked
                                        storage.setPreferBestQuality(checked)
                                    },
                                    streamSpecLabel = activeStream?.quality.orEmpty()
                                ),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        if (embedError != null) {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(20.dp)
                                    ) {
                                        Text(
                                            text = "${currentServer.label}: ${embedError ?: "Server failed to load"}",
                                            color = Color(0xFFB4B4BC),
                                            fontSize = 13.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(Color.White)
                                                    .clickable {
                                                        embedError = null
                                                        embedReloadNonce++
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                Text("Retry", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            }
                                            val fallback = allServers.dropWhile { it.id != currentServer.id }.drop(1)
                                                .firstOrNull { it.isDirect || it.embedUrl.isNotBlank() }
                                                ?: allServers.firstOrNull { it.id != currentServer.id && (it.isDirect || it.embedUrl.isNotBlank()) }
                                            if (fallback != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color(0xFF222226))
                                                        .clickable { switchToServer(fallback.id) }
                                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                                ) {
                                                    Text("Switch to ${fallback.label}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                                Box(Modifier.align(Alignment.TopCenter)) {
                                    LoadingTopControlsOverlay()
                                }
                            }
                        } else {
                            key(currentServer.embedUrl, embedReloadNonce) {
                                IframePlayerView(
                                    embedUrl = currentServer.embedUrl,
                                    modifier = Modifier.fillMaxSize(),
                                    isFullscreen = isFullscreen,
                                    onToggleFullscreen = { toggleFullscreen() },
                                    onLoadError = { err -> embedError = err }
                                )
                            }
                        }
                    }

                    if (partyController != null) {
                        PartyReactionsOverlay(
                            party = partyController,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // ───────── BELOW VIDEO SECTION (Matches Anime PlayerScreen cleanly) ─────────
            if (!isFullscreen) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(playerBg)
                        .graphicsLayer {
                            if (progress > 0f) {
                                alpha = (1f - progress * 2.5f).coerceIn(0f, 1f)
                                translationY = progress * with(density) { 50.dp.toPx() }
                                scaleX = 1f - progress * 0.08f
                                scaleY = 1f - progress * 0.08f
                            }
                        }
                ) {
                    val d = details
                    val animeMirror = remember(d) { d?.toAnime() }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        // 1. Header: title + series ep line (hidden for movies!) + quiet meta line + Watch Together chip
                        item(key = "header") {
                            val metaLine = listOfNotNull(
                                d?.rating?.takeIf { it > 0 }?.let { "★ ${String.format(Locale.US, "%.1f", it)}" },
                                if (isTv) "TV Series" else "Movie",
                                d?.runtime?.takeIf { it > 0 }?.let { "${it}m" },
                                d?.year?.takeIf { it.isNotBlank() }?.take(4)
                            ).joinToString("  ·  ")

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .padding(top = 24.dp)
                            ) {
                                Text(
                                    text = d?.title ?: (if (isLoadingDetails) "Loading..." else if (isTv) "Series" else "Movie"),
                                    fontSize = 24.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = playerTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isTv) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "S$currentSeason · Ep $currentEpisode  ·  ${epName?.takeIf { it.isNotBlank() } ?: "Episode $currentEpisode"}",
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = playerTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (!d?.tagline.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = d!!.tagline!!,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = playerTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (metaLine.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(text = metaLine, fontSize = 13.sp, color = playerTextMuted)
                                }

                                Spacer(Modifier.height(14.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PartyEntryChip(
                                        party = partyController,
                                        busy = isPartyBusy,
                                        onClick = { showPartySheet = true }
                                    )

                                    // Show server dropdown pill next to Watch Together when on an embed server OR when extraction exceeds 25s
                                    if (!useDirectEngine || (isLoadingStream && slowExtractionElapsed)) {
                                        var embedMenuOpen by remember { mutableStateOf(false) }
                                        val menuBg = if (isDark) Color(0xFF1C1C1C) else Color.White
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(playerSurface)
                                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                                    .clickable { embedMenuOpen = true }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (isLoadingStream && slowExtractionElapsed) {
                                                        "Wait or Switch · ${currentServer.label}"
                                                    } else {
                                                        currentServer.label
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = playerTextPrimary
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Default.ArrowDropDown,
                                                    contentDescription = "Switch Server",
                                                    tint = playerTextMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = embedMenuOpen,
                                                onDismissRequest = { embedMenuOpen = false },
                                                modifier = Modifier.background(menuBg)
                                            ) {
                                                if (isLoadingStream && slowExtractionElapsed) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = "Keep waiting (${currentServer.label})",
                                                                color = playerTextMuted,
                                                                fontSize = 12.5.sp,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                        },
                                                        onClick = { embedMenuOpen = false }
                                                    )
                                                }
                                                allServers.forEach { srv ->
                                                    val sel = srv.id == selectedServerId
                                                    DropdownMenuItem(
                                                        text = {
                                                            val suffix = when {
                                                                srv.isDirect -> " (Direct HD)"
                                                                srv.id in hybridDecryptServerIds && isDirectDecryptFirst -> " (Decrypt+Fallback)"
                                                                else -> ""
                                                            }
                                                            Text(
                                                                text = srv.label + suffix,
                                                                fontSize = 13.5.sp,
                                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (sel) playerTextPrimary else playerTextSecondary
                                                            )
                                                        },
                                                        onClick = {
                                                            embedMenuOpen = false
                                                            if (partyController?.isPartyGuest == true) {
                                                                Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                switchToServer(srv.id)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Movie or TV Episodes Section (identical styling to PlayerScreen)
                        if (isMovie) {
                            item(key = "movie-section-header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                        .padding(top = 28.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Movie",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = playerTextPrimary
                                    )
                                    d?.runtime?.takeIf { it > 0 }?.let { rt ->
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = "$rt min", fontSize = 14.sp, color = playerTextMuted)
                                    }
                                }
                            }

                            item(key = "movie-item") {
                                val movieThumb = d?.backdropUrl ?: d?.posterUrl
                                PlayerEpisodeRow(
                                    episode = 1,
                                    title = d?.title ?: "Movie",
                                    still = movieThumb,
                                    durationLabel = d?.runtime?.takeIf { it > 0 }?.let { "$it min" } ?: "Movie",
                                    isSelected = true,
                                    isDownloaded = isCurrentDownloaded,
                                    isDownloading = isCurrentDownloading,
                                    downloadProgress = currentMovieTask?.progress,
                                    isFiller = false,
                                    isMixed = false,
                                    onDownload = { handleDownloadClick() },
                                    onClick = { /* already playing */ },
                                    overview = d?.overview,
                                    isMovie = true
                                )
                            }
                        } else {
                            val validSeasons = d?.seasons?.filter { it.seasonNumber > 0 } ?: emptyList()
                            val epPageCount = ((episodes.size + epPageSize - 1) / epPageSize).coerceAtLeast(1)
                            val safePage = selectedEpPage.coerceIn(0, epPageCount - 1)
                            val pageEps = episodes.drop(safePage * epPageSize).take(epPageSize)
                            val curStart = safePage * epPageSize + 1
                            val curEnd = minOf(curStart + pageEps.size - 1, episodes.size)

                            item(key = "ep-toolbar") {
                                var seasonMenuOpen by remember { mutableStateOf(false) }
                                var rangeMenuOpen by remember { mutableStateOf(false) }
                                var moreMenuOpen by remember { mutableStateOf(false) }
                                val menuBg = if (isDark) Color(0xFF1C1C1C) else Color.White

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                        .padding(top = 32.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Episodes",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = playerTextPrimary
                                    )
                                    if (episodes.isNotEmpty()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = "${episodes.size}", fontSize = 14.sp, color = playerTextMuted)
                                    }
                                    Spacer(Modifier.weight(1f))

                                    if (validSeasons.size > 1) {
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(playerSurfaceElevated)
                                                    .clickable { seasonMenuOpen = true }
                                                    .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "S$currentSeason",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = playerTextPrimary
                                                )
                                                Icon(Icons.Default.ArrowDropDown, "Season", tint = playerTextMuted, modifier = Modifier.size(18.dp))
                                            }
                                            DropdownMenu(
                                                expanded = seasonMenuOpen,
                                                onDismissRequest = { seasonMenuOpen = false },
                                                modifier = Modifier.background(menuBg)
                                            ) {
                                                validSeasons.forEach { s ->
                                                    val sel = s.seasonNumber == currentSeason
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = "Season ${s.seasonNumber}",
                                                                fontSize = 14.sp,
                                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (sel) playerTextPrimary else playerTextSecondary
                                                            )
                                                        },
                                                        onClick = {
                                                            seasonMenuOpen = false
                                                            if (partyController?.isPartyGuest == true) {
                                                                Toast.makeText(context, "Only the party host can change seasons", Toast.LENGTH_SHORT).show()
                                                            } else if (s.seasonNumber != currentSeason) {
                                                                currentSeason = s.seasonNumber
                                                                currentEpisode = 1
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(6.dp))
                                    }

                                    if (epPageCount > 1) {
                                        Box {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(playerSurfaceElevated)
                                                    .clickable { rangeMenuOpen = true }
                                                    .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "$curStart–$curEnd",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = playerTextPrimary
                                                )
                                                Icon(Icons.Default.ArrowDropDown, "Range", tint = playerTextMuted, modifier = Modifier.size(18.dp))
                                            }
                                            DropdownMenu(
                                                expanded = rangeMenuOpen,
                                                onDismissRequest = { rangeMenuOpen = false },
                                                modifier = Modifier.background(menuBg)
                                            ) {
                                                List(epPageCount) { page ->
                                                    val sNum = page * epPageSize + 1
                                                    val eNum = minOf(sNum + epPageSize - 1, episodes.size)
                                                    val sel = page == safePage
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = "$sNum–$eNum",
                                                                fontSize = 14.sp,
                                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (sel) playerTextPrimary else playerTextSecondary
                                                            )
                                                        },
                                                        onClick = {
                                                            selectedEpPage = page
                                                            rangeMenuOpen = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable { isEpisodeGridView = !isEpisodeGridView },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isEpisodeGridView) Icons.Default.ViewHeadline else Icons.Default.GridView,
                                            contentDescription = "Toggle view",
                                            tint = playerTextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable { moreMenuOpen = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.MoreVert, "More", tint = playerTextPrimary, modifier = Modifier.size(20.dp))
                                        }
                                        DropdownMenu(
                                            expanded = moreMenuOpen,
                                            onDismissRequest = { moreMenuOpen = false },
                                            modifier = Modifier.background(menuBg)
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Download current episode",
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = playerTextPrimary
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Download, null, tint = playerTextPrimary, modifier = Modifier.size(20.dp))
                                                },
                                                onClick = {
                                                    moreMenuOpen = false
                                                    handleDownloadClick()
                                                }
                                            )
                                            if (episodes.size > 1) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = if (epPageCount > 1) "Download all ($curStart–$curEnd)" else "Download all (${episodes.size})",
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = playerTextPrimary
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Download, null, tint = playerTextPrimary, modifier = Modifier.size(20.dp))
                                                    },
                                                    onClick = {
                                                        moreMenuOpen = false
                                                        downloadTargetSeason = currentSeason
                                                        downloadTargetEpisode = curStart
                                                        downloadTargetEpTitle = null
                                                        downloadTargetRange = curStart..curEnd
                                                        showDownloadOptionsSheet = true
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (isEpisodeGridView) {
                                item(key = "ep-grid") {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pageEps.chunked(5).forEach { rowEps ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowEps.forEach { ep ->
                                                    val isCurrent = ep.episodeNumber == currentEpisode
                                                    val activeBg = if (isDark) Color.White else Color.Black
                                                    val activeFg = if (isDark) Color.Black else Color.White
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(if (isCurrent) activeBg else playerSurfaceElevated)
                                                            .border(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) activeBg else playerBorder, RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                if (partyController?.isPartyGuest == true) {
                                                                    Toast.makeText(context, "Only the party host can change episodes", Toast.LENGTH_SHORT).show()
                                                                    return@clickable
                                                                }
                                                                com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                                                currentEpisode = ep.episodeNumber
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "${ep.episodeNumber}",
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isCurrent) activeFg else playerTextPrimary
                                                        )
                                                    }
                                                }
                                                repeat(5 - rowEps.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(pageEps, key = { "${currentSeason}_${it.episodeNumber}" }) { ep ->
                                    val epNum = ep.episodeNumber
                                    val epKey = "$id:s${currentSeason}_e$epNum"
                                    val epTask = movieTasks[epKey]
                                    val isEpDownloading = epTask != null &&
                                        (epTask.status == DownloadStatus.DOWNLOADING || epTask.status == DownloadStatus.QUEUED)
                                    val isEpDownloaded = remember(downloadedMovies, id, currentSeason, epNum) {
                                        downloadManager.isMovieEpisodeDownloaded(id, currentSeason, epNum)
                                    }
                                    PlayerEpisodeRow(
                                        episode = epNum,
                                        title = ep.name,
                                        still = ep.stillUrl?.takeIf { it.isNotBlank() } ?: d?.backdropUrl ?: d?.posterUrl,
                                        durationLabel = ep.runtime?.takeIf { it > 0 }?.let { "$it min" }
                                            ?: d?.runtime?.takeIf { it > 0 }?.let { "$it min" }
                                            ?: "45 min",
                                        isSelected = epNum == currentEpisode,
                                        isDownloaded = isEpDownloaded,
                                        isDownloading = isEpDownloading,
                                        downloadProgress = epTask?.progress,
                                        isFiller = false,
                                        isMixed = false,
                                        onDownload = {
                                            if (isEpDownloaded) {
                                                Toast.makeText(context, "Ep $epNum is already downloaded", Toast.LENGTH_SHORT).show()
                                            } else if (isEpDownloading) {
                                                val pct = ((epTask?.progress ?: 0f).coerceIn(0f, 1f) * 100f).toInt()
                                                Toast.makeText(context, "Downloading Ep $epNum ($pct%)", Toast.LENGTH_SHORT).show()
                                            } else {
                                                downloadTargetSeason = currentSeason
                                                downloadTargetEpisode = epNum
                                                val epDot = if (ep.name.isNotBlank()) " · ${ep.name}" else ""
                                                downloadTargetEpTitle = "S${currentSeason} E${epNum}$epDot"
                                                downloadTargetRange = null
                                                showDownloadOptionsSheet = true
                                            }
                                        },
                                        onClick = {
                                            if (partyController?.isPartyGuest == true) {
                                                Toast.makeText(context, "Only the party host can change episodes", Toast.LENGTH_SHORT).show()
                                                return@PlayerEpisodeRow
                                            }
                                            com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                            currentEpisode = epNum
                                        },
                                        overview = ep.overview.takeIf { it.isNotBlank() }
                                    )
                                }
                            }
                        }

                        // 3. Overview Section (exact shared PlayerOverview composable)
                        if (animeMirror != null) {
                            item(key = "overview_section") {
                                Spacer(Modifier.height(32.dp))
                                PlayerOverview(
                                    anime = animeMirror,
                                    episode = currentEpisode,
                                    episodeName = epName,
                                    episodeOverview = currentEpObj?.overview,
                                    isMovie = isMovie,
                                    maxEpisode = if (isTv) episodes.size else 1,
                                    seasonNumber = if (isTv) currentSeason else null
                                )
                            }
                        }

                        // 4. Sequels / Franchise (if Movie belongs to a collection, clean monochrome poster strip)
                        val collectionList = d?.collection.orEmpty()
                        if (collectionList.isNotEmpty()) {
                            item(key = "collection_section") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 24.dp)
                                ) {
                                    Box(Modifier.padding(horizontal = 20.dp)) {
                                        Hairline()
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    Box(Modifier.padding(horizontal = 20.dp)) {
                                        SectionLabel("MORE IN THIS COLLECTION")
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(collectionList, key = { it.id }) { item ->
                                            val isCurItem = item.id == id
                                            Column(
                                                modifier = Modifier
                                                    .width(106.dp)
                                                    .clickable(enabled = !isCurItem) {
                                                        onOpenMovie?.invoke(item.id, item.type, item.title, item.posterUrl)
                                                    }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(2f / 3f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(playerSurfaceElevated)
                                                        .border(
                                                            if (isCurItem) 1.5.dp else 0.8.dp,
                                                            if (isCurItem) playerTextPrimary else playerBorder,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                ) {
                                                    AsyncImage(
                                                        model = item.posterUrl,
                                                        contentDescription = item.title,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                                    )
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = item.title,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isCurItem) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurItem) playerTextPrimary else playerTextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadOptionsSheet) {
        val fullPoster = DownloadManager.normalizeTmdbImageUrl(details?.poster, isBackdrop = false)
        val fullBackdrop = DownloadManager.normalizeTmdbImageUrl(details?.backdrop ?: details?.poster, isBackdrop = true)
        var downloadServerId by remember(selectedServerId) {
            mutableStateOf(
                selectedServerId.takeIf { MovieRepository.isTmdbDirectServerId(it) } ?: "moviebox"
            )
        }
        DownloadMovieOptionsSheet(
            movieId = id,
            title = details?.title ?: "Movie",
            type = type,
            season = downloadTargetSeason,
            episode = downloadTargetEpisode,
            episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
            episodesRange = downloadTargetRange,
            poster = fullPoster,
            backdrop = fullBackdrop,
            overview = details?.overview,
            year = details?.year,
            imdbId = details?.imdbId,
            initialQuality = selectedQuality,
            initialDubId = selectedDub,
            initialServerId = downloadServerId,
            onServerChange = { downloadServerId = it },
            availableDubs = streamResult?.dubs,
            availableStreams = streamResult?.streams,
            onDismiss = {
                showDownloadOptionsSheet = false
                downloadTargetRange = null
            },
            onStartDownload = { quality, dubId, selectedSubLangs, exportTo ->
                showDownloadOptionsSheet = false
                downloadTargetRange = null
                downloadManager.downloadMovie(
                    id = id,
                    title = details?.title ?: "Movie",
                    poster = fullPoster,
                    backdrop = fullBackdrop,
                    overview = details?.overview,
                    year = details?.year,
                    type = type,
                    season = downloadTargetSeason,
                    episode = downloadTargetEpisode,
                    episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
                    quality = quality,
                    dubId = dubId,
                    selectedSubtitleLanguages = selectedSubLangs,
                    serverId = downloadServerId,
                    imdbId = details?.imdbId,
                    exportTo = exportTo
                )
                Toast.makeText(
                    context,
                    "Download queued: ${downloadTargetEpTitle ?: (details?.title ?: "Movie")} ($quality)",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onStartBatchDownload = { batchSeason, eps, quality, dubId, selectedSubLangs, exportTo ->
                showDownloadOptionsSheet = false
                downloadTargetRange = null
                val titlesMap = episodes.associate { it.episodeNumber to it.name }
                downloadManager.downloadMovieEpisodes(
                    id = id,
                    title = details?.title ?: "Series",
                    poster = fullPoster,
                    backdrop = fullBackdrop,
                    overview = details?.overview,
                    year = details?.year,
                    season = batchSeason,
                    episodes = eps,
                    episodeTitles = titlesMap,
                    quality = quality,
                    dubId = dubId,
                    selectedSubtitleLanguages = selectedSubLangs,
                    serverId = downloadServerId,
                    imdbId = details?.imdbId,
                    exportTo = exportTo
                )
                Toast.makeText(
                    context,
                    "Queued ${eps.size} episodes for download ($quality)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    com.nyyrox.aniverse.party.WatchPartyVoiceBridge(partyController)

    if (showPartySheet) {
        PartySheet(
            party = partyController,
            busy = isPartyBusy,
            onStart = {
                isPartyBusy = true
                scope.launch {
                    try {
                        partyController = WatchPartyController.host(
                            scope = scope,
                            cfg = AniverseSupabaseConfig,
                            user = partyUser,
                            animeId = id,
                            animeTitle = details?.title ?: "Watching",
                            current = {
                                com.nyyrox.aniverse.party.HostState(
                                    episode = MovieRooms.packEp(if (isTv) currentSeason else 1, if (isTv) currentEpisode else 1),
                                    server = MovieRooms.serverTag(type, selectedServerId),
                                    audio = if (selectedDub != null) "dub" else "sub",
                                    dub = selectedDub
                                )
                            }
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("MoviePlayerScreen", "Failed to host watch party", e)
                    } finally {
                        isPartyBusy = false
                    }
                }
            },
            onLeave = {
                val ctrl = partyController
                if (ctrl != null && ctrl.isHost) {
                    scope.launch(Dispatchers.IO) {
                        WatchRoomRepository.deleteWatchRoom(ctrl.roomId)
                    }
                }
                partyController?.destroy()
                partyController = null
                showPartySheet = false
            },
            onDismiss = { showPartySheet = false }
        )
    }
}
