package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
    extensionRequestToken: String? = null,
    initialAudio: String? = null,
    vm: com.nyyrox.aniverse.viewmodel.MainViewModel? = null,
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

    val extReq = remember(extensionRequestToken) {
        com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(extensionRequestToken)
    }
    var extDetailState by remember(extensionRequestToken) {
        mutableStateOf(com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getCachedDetailState(extensionRequestToken))
    }

    val isLive = type.equals("live", ignoreCase = true) ||
        extDetailState?.resolvedType.equals("live", ignoreCase = true)
    val isTv = !isLive && (
        type.equals("tv", ignoreCase = true) ||
            type.equals("series", ignoreCase = true) ||
            type.equals("anime", ignoreCase = true)
        )
    val isMovie = !isTv && !isLive
    var currentSeason by remember(id, type, extensionRequestToken) { mutableIntStateOf(if (isTv) initialSeason.coerceAtLeast(1) else 1) }
    var currentEpisode by remember(id, type, extensionRequestToken) { mutableIntStateOf(if (isTv) initialEpisode.coerceAtLeast(1) else 1) }
    val storage = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var selectedDub by remember(id, type, extensionRequestToken) {
        mutableStateOf<String?>(initialAudio?.takeIf { it.isNotBlank() } ?: storage.getPreferredMovieDub(id, type))
    }
    var selectedQuality by remember(id, type, extensionRequestToken) {
        mutableStateOf<String?>(storage.getPreferredMovieQuality(id, type))
    }
    var selectedStreamUrl by remember(id, type, extensionRequestToken) { mutableStateOf<String?>(null) }
    var autoPickedPartialUrl by remember(id, type, extensionRequestToken) { mutableStateOf<String?>(null) }
    var isAutoQuality by remember(id, type, extensionRequestToken) {
        mutableStateOf(storage.getPreferredMovieQuality(id, type) == null)
    }
    DisposableEffect(vm) {
        vm?.setActivityMode(com.nyyrox.aniverse.data.CurrentActivityMode.WATCHING_MOVIES)
        onDispose {
            vm?.setActivityMode(com.nyyrox.aniverse.data.CurrentActivityMode.EXPLORING_APP)
            vm?.syncTimeSpentAndReadingToCloud()
        }
    }
    var isAutoSkipIntroOutro by remember { mutableStateOf(storage.isAutoSkipIntroOutro()) }
    var preferBestQuality by remember { mutableStateOf(storage.isPreferBestQuality()) }
    val downloadManager = remember { DownloadManager.getInstance(context) }
    val movieTasks by downloadManager.movieTasks.collectAsState()
    val downloadedMovies by downloadManager.downloadedMovies.collectAsState()

    var showDownloadOptionsSheet by remember { mutableStateOf(false) }
    var showReportBugDialog by remember { mutableStateOf(false) }
    var downloadTargetSeason by remember { mutableIntStateOf(1) }
    var downloadTargetEpisode by remember { mutableIntStateOf(1) }
    var downloadTargetEpTitle by remember { mutableStateOf<String?>(null) }
    var downloadTargetRange by remember { mutableStateOf<IntRange?>(null) }

    var partyController by remember { mutableStateOf<WatchPartyController?>(null) }
    var isPartyBusy by remember { mutableStateOf(false) }
    var showPartySheet by remember { mutableStateOf(false) }
    var partyPinnedServerId by remember(id, type, extensionRequestToken) { mutableStateOf<String?>(null) }
    var partyInitApplied by remember(id, type, partyRoomId) { mutableStateOf(partyRoomId.isNullOrBlank()) }
    val isInPartySession = partyController != null || hostPartyOnStart || !partyRoomId.isNullOrBlank()

    val installedExtensions by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.installedExtensions.collectAsState()
    val pluginStates by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.plugins.collectAsState()
    val aniBridgeVersion by com.nyyrox.aniverse.data.mapping.AniBridgeResolver.mappingVersion.collectAsState()
    val extLockedServer = remember(extReq, installedExtensions, pluginStates) {
        extReq?.let { com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.buildLockedServerOption(it) }
    }
    val isExtensionLocked = extLockedServer != null
    val allServers = remember(id, type, currentSeason, currentEpisode, installedExtensions, pluginStates, aniBridgeVersion, extLockedServer) {
        if (extLockedServer != null) {
            listOf(extLockedServer)
        } else {
            MovieRepository.getMovieServers(id, type, currentSeason, currentEpisode, includeExtensions = true)
        }
    }
    // In WatchTogether, show ONLY pre-installed built-in servers (exclude installed extensions / personal tokens)
    val partyBuiltinServers = remember(id, type, currentSeason, currentEpisode, pluginStates, aniBridgeVersion) {
        MovieRepository.getMovieServers(id, type, currentSeason, currentEpisode, includeExtensions = false)
    }
    val visibleServers = when {
        extLockedServer != null -> listOf(extLockedServer)
        partyController != null -> partyBuiltinServers
        else -> allServers
    }
    var userLockedServer by remember(id, type, extensionRequestToken) {
        mutableStateOf(isExtensionLocked || !storage.isAutoServerEnabled())
    }
    var triedAutoServers by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var selectedServerId by remember(id, type, extensionRequestToken) {
        if (extLockedServer != null) {
            mutableStateOf(extLockedServer.id)
        } else {
            val candidatePool = if (isInPartySession) partyBuiltinServers else allServers
            val pref = storage.getPreferredMovieServerId(id, type)
            val initial = when {
                pref.isNullOrBlank() || pref.equals("auto", ignoreCase = true) -> {
                    candidatePool.firstOrNull { it.id == "hdplay4u" }?.id
                        ?: candidatePool.firstOrNull { it.id == "acdn" }?.id
                        ?: candidatePool.firstOrNull()?.id
                        ?: "hdplay4u"
                }
                candidatePool.any { it.id.equals(pref, ignoreCase = true) } ->
                    candidatePool.first { it.id.equals(pref, ignoreCase = true) }.id
                else -> candidatePool.firstOrNull { it.id == "hdplay4u" }?.id
                    ?: candidatePool.firstOrNull { it.id == "acdn" }?.id
                    ?: visibleServers.firstOrNull()?.id
                    ?: candidatePool.firstOrNull()?.id
                    ?: "hdplay4u"
            }
            mutableStateOf(initial)
        }
    }
    LaunchedEffect(visibleServers, extLockedServer) {
        if (extLockedServer != null) {
            userLockedServer = true
            if (selectedServerId != extLockedServer.id) {
                selectedServerId = extLockedServer.id
            }
        } else if (partyPinnedServerId == null && partyInitApplied && selectedServerId != "downloaded_offline" && visibleServers.none { it.id == selectedServerId }) {
            val fallbackId = visibleServers.firstOrNull { it.id == "hdplay4u" }?.id
                ?: visibleServers.firstOrNull { it.id == "acdn" }?.id
                ?: visibleServers.firstOrNull()?.id
            if (fallbackId != null) {
                selectedServerId = fallbackId
            }
        }
    }
    val currentServer = extLockedServer
        ?: allServers.find { it.id == selectedServerId }
        ?: partyBuiltinServers.find { it.id == selectedServerId }
        ?: visibleServers.firstOrNull()
        ?: allServers.first()

    var details by remember(id, type, extensionRequestToken) { mutableStateOf<MovieDetails?>(null) }
    var episodes by remember(id, type, extensionRequestToken) { mutableStateOf<List<MovieEpisode>>(emptyList()) }
    var streamResult by remember(id, type, extensionRequestToken) { mutableStateOf<MovieStreamResult?>(null) }
    var verifiedServerIds by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var probingServerIds by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var probedStreams by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<Map<String, MovieStreamResult>>(emptyMap())
    }
    var isProbingServers by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf(!isLive && extLockedServer == null)
    }
    var downloadableFallbackResult by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) { mutableStateOf<MovieStreamResult?>(null) }
    var isLoadingDetails by remember(id, type, extensionRequestToken) { mutableStateOf(true) }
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

    val deviceProfile = LocalZenkaiDeviceProfile.current
    val useTabletSplitLayout = !isFullscreen && deviceProfile.isTablet && deviceProfile.isLandscape
    val isPortraitTablet = !isFullscreen && deviceProfile.isTablet && !deviceProfile.isLandscape
    val defaultNonFullscreenOrientation = if (deviceProfile.isTablet) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    var pendingPortraitExit by remember { mutableStateOf(false) }
    val currentOrientation = LocalConfiguration.current.orientation
    LaunchedEffect(currentOrientation, deviceProfile.isTablet, deviceProfile.isTv) {
        if (!deviceProfile.isTablet && !deviceProfile.isTv) {
            if (currentOrientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && !isFullscreen && !pendingPortraitExit) {
                isFullscreen = true
            } else if (currentOrientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                pendingPortraitExit = false
            }
        }
    }

    com.nyyrox.aniverse.player.PlayerFullscreenWindowEffect(
        isFullscreen = isFullscreen,
        defaultOrientation = defaultNonFullscreenOrientation
    )

    fun toggleFullscreen() {
        val target = !isFullscreen
        pendingPortraitExit = !target
        isFullscreen = target
    }

    var failedStreamUrls by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub, extensionRequestToken) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var liveAutoRefreshCount by remember(id, type, currentSeason, currentEpisode, selectedServerId, extensionRequestToken) {
        mutableIntStateOf(0)
    }
    var lastLiveRefreshAtMs by remember(id, type, currentSeason, currentEpisode, selectedServerId, extensionRequestToken) {
        mutableStateOf(0L)
    }
    var activeStreamJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var activeRequestSeq by remember { mutableIntStateOf(0) }
    var slowExtractionElapsed by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub, extensionRequestToken) {
        mutableStateOf(false)
    }
    var embedError by remember(selectedServerId, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<String?>(null)
    }
    var embedReloadNonce by remember(selectedServerId, currentSeason, currentEpisode, extensionRequestToken) {
        mutableIntStateOf(0)
    }
    var streamStatusText by remember(selectedServerId, currentSeason, currentEpisode, selectedDub, extensionRequestToken) {
        mutableStateOf(
            if (extensionRequestToken != null) "Loading ${currentServer.label}..."
            else "Searching ${currentServer.label}..."
        )
    }
    var showManualSearchDialog by remember { mutableStateOf(false) }
    var showPageCastSheet by remember { mutableStateOf(false) }
    var manualSearchQuery by remember(id, extensionRequestToken) { mutableStateOf("") }
    var isSearchingManual by remember { mutableStateOf(false) }
    var manualCandidates by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>>(emptyList()) }
    var manualSearchError by remember { mutableStateOf<String?>(null) }
    var pinnedManualCandidate by remember(id, type, extensionRequestToken, selectedServerId) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.MovieManualCandidate?>(null)
    }
    var pinnedExtensionReq by remember(id, type, extensionRequestToken) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.ExtensionLaunchRequest?>(null)
    }
    var pinnedExtDetailState by remember(id, type, extensionRequestToken) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.ExtensionDetailState?>(null)
    }

    var activeInternalAudioTrack by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) {
        mutableStateOf<com.nyyrox.aniverse.party.AudioTrackRef?>(null)
    }
    var hasMultiAudioInPlayer by remember(id, type, currentSeason, currentEpisode, extensionRequestToken) { mutableStateOf(false) }
    val isDirectDecryptFirst by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.directDecryptFirst.collectAsState()
    val hybridDecryptServerIds = remember { setOf("vidlink", "vidfast", "vidcore", "vidzee") }
    val isHybridEmbedServer = !currentServer.isDirect &&
        currentServer.id in hybridDecryptServerIds &&
        isDirectDecryptFirst
    var hybridSnifferFallback by remember(id, type, currentSeason, currentEpisode, selectedServerId, selectedDub, extensionRequestToken) {
        mutableStateOf(false)
    }
    val useDirectEngine = currentServer.isDirect || (isHybridEmbedServer && !hybridSnifferFallback)

    fun buildOfflineStreamResult(downloadedEp: com.nyyrox.aniverse.data.download.DownloadedMovieEpisode): MovieStreamResult {
        val isContent = downloadedEp.filePath.startsWith("content://", ignoreCase = true)
        val epDir = if (!isContent) java.io.File(downloadedEp.filePath).parentFile else null
        val playlistFile = if (epDir != null) java.io.File(epDir, "playlist.m3u8") else null
        val offlinePlayPath = if (playlistFile != null && playlistFile.exists() && playlistFile.length() > 0L) {
            playlistFile.absolutePath
        } else {
            downloadedEp.filePath
        }
        val mimeType = if (isContent) {
            runCatching { context.contentResolver.getType(android.net.Uri.parse(offlinePlayPath)).orEmpty() }.getOrDefault("")
        } else ""
        val fmt = when {
            offlinePlayPath.contains(".mkv", ignoreCase = true) || mimeType.contains("matroska", ignoreCase = true) -> "mkv"
            offlinePlayPath.contains(".webm", ignoreCase = true) || mimeType.contains("webm", ignoreCase = true) -> "webm"
            offlinePlayPath.contains(".m3u8", ignoreCase = true) -> "hls"
            else -> "mp4"
        }
        return MovieStreamResult(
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
    }

    fun switchToServer(serverId: String, lockManual: Boolean = true) {
        if (extLockedServer != null) {
            val lockedS = extLockedServer
            activeStreamJob?.cancel()
            activeRequestSeq++
            userLockedServer = true
            triedAutoServers = emptySet()
            hybridSnifferFallback = false
            streamResult = null
            streamError = null
            embedError = null
            selectedQuality = null
            selectedStreamUrl = null
            autoPickedPartialUrl = null
            isAutoQuality = true
            slowExtractionElapsed = false
            isLoadingStream = true
            selectedServerId = lockedS.id
            return
        }
        if (serverId == "downloaded_offline") {
            val offlineEp = downloadManager.getDownloadedMovieEpisode(id, currentSeason, currentEpisode)
            if (offlineEp != null && com.nyyrox.aniverse.data.download.DownloadExporter.isUriAccessible(context, offlineEp.filePath)) {
                activeStreamJob?.cancel()
                activeRequestSeq++
                streamResult = buildOfflineStreamResult(offlineEp)
                isLoadingStream = false
                streamError = null
                selectedServerId = "downloaded_offline"
                userLockedServer = true
                return
            }
        }
        val serverPool = visibleServers
        val isAutoSelection = serverId.equals("auto", ignoreCase = true)
        val resolvedId = if (isAutoSelection) {
            serverPool.firstOrNull { it.id == "hdplay4u" }?.id
                ?: serverPool.firstOrNull { it.id == "acdn" }?.id
                ?: serverPool.firstOrNull()?.id
                ?: "hdplay4u"
        } else {
            serverId
        }
        val s = serverPool.find { it.id == resolvedId } ?: allServers.find { it.id == resolvedId }
        val willTryDirect = s != null && (s.isDirect || (s.id in hybridDecryptServerIds && isDirectDecryptFirst))
        activeStreamJob?.cancel()
        activeRequestSeq++
        if (isAutoSelection) {
            userLockedServer = false
            triedAutoServers = emptySet()
            storage.savePreferredMovieServerId(id, type, "auto")
            Toast.makeText(context, "Auto server failover enabled", Toast.LENGTH_SHORT).show()
        } else if (lockManual) {
            userLockedServer = true
            triedAutoServers = emptySet()
            storage.savePreferredMovieServerId(id, type, resolvedId)
            Toast.makeText(context, "Switched to ${s?.label ?: "server"}", Toast.LENGTH_SHORT).show()
        }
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
        selectedServerId = resolvedId
        partyController?.localServer(MovieRooms.serverTag(type, resolvedId))
    }

    fun tryAutoAdvanceServer(
        failedServer: com.nyyrox.aniverse.data.movie.MovieServerOption,
        reasonLabel: String
    ): Boolean {
        val attemptedNow = triedAutoServers + failedServer.id
        if (isExtensionLocked || userLockedServer || partyController?.isPartyGuest == true) return false
        val nextAutoSrv = visibleServers.firstOrNull { cand ->
            cand.id !in attemptedNow && (cand.isDirect || cand.embedUrl.isNotBlank())
        } ?: return false
        triedAutoServers = attemptedNow
        Toast.makeText(context, "$reasonLabel, trying ${nextAutoSrv.label}...", Toast.LENGTH_SHORT).show()
        switchToServer(nextAutoSrv.id, lockManual = false)
        return true
    }

    LaunchedEffect(id, type, extensionRequestToken) {
        isLoadingDetails = true
        val loadedDetails = if (extensionRequestToken != null) {
            val loaded = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.loadExtensionDetails(extensionRequestToken)
            extDetailState = loaded
            loaded?.details
        } else {
            MovieRepository.getDetails(id, type)
        }
        details = loadedDetails ?: downloadManager.getOfflineMovieDetails(id)
        isLoadingDetails = false
    }

    LaunchedEffect(id, type, currentSeason, extDetailState, pinnedExtDetailState, selectedDub) {
        if (isTv) {
            val extState = pinnedExtDetailState ?: extDetailState
            val onlineEps = if (extState != null && extState.episodesByDubAndSeason.isNotEmpty()) {
                val dubKey = selectedDub?.takeIf { it in extState.episodesByDubAndSeason }
                    ?: extState.episodesByDubAndSeason.keys.first()
                extState.episodesByDubAndSeason[dubKey]?.get(currentSeason).orEmpty()
            } else if (extensionRequestToken == null && id > 0) {
                MovieRepository.getEpisodes(id, currentSeason)
            } else emptyList()
            episodes = onlineEps.ifEmpty {
                downloadManager.getOfflineSeasonEpisodes(id, currentSeason)
            }
        }
    }

    LaunchedEffect(id, type, currentSeason, currentEpisode, visibleServers.size, isLive, extLockedServer?.id) {
        if (isLive || extLockedServer != null) {
            isProbingServers = false
            return@LaunchedEffect
        }
        val directTargets = visibleServers.filter { it.isDirect }
        if (directTargets.isEmpty()) {
            isProbingServers = false
            return@LaunchedEffect
        }
        isProbingServers = true
        // Let the active server finish resolving first so background probes don't saturate mobile bandwidth/CPU
        val waitStart = System.currentTimeMillis()
        while (isLoadingStream && System.currentTimeMillis() - waitStart < 4_500L) {
            kotlinx.coroutines.delay(250L)
        }
        val activeDet = details
        val targetTmdbId = activeDet?.id?.takeIf { it > 0 } ?: id
        val targetTitle = activeDet?.title
        val targetYear = activeDet?.year
        val targetImdb = activeDet?.imdbId
        val gate = kotlinx.coroutines.sync.Semaphore(2)
        try {
            kotlinx.coroutines.coroutineScope {
                directTargets.forEach { srv ->
                    launch(kotlinx.coroutines.Dispatchers.IO) {
                        if (srv.id in verifiedServerIds) return@launch
                        gate.acquire()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            probingServerIds = probingServerIds + srv.id
                        }
                        try {
                            val probeTimeoutMs = if (srv.id in setOf("hdhub4u", "4khdhub", "uhdmovies", "moviesdrive", "moviesmod")) 22_000L else 12_000L
                            val res = kotlinx.coroutines.withTimeoutOrNull(probeTimeoutMs) {
                                runCatching {
                                    MovieRepository.fetchMovieStream(
                                        id = targetTmdbId,
                                        type = if (isTv) "tv" else "movie",
                                        season = currentSeason,
                                        episode = currentEpisode,
                                        title = targetTitle,
                                        year = targetYear,
                                        imdbId = targetImdb,
                                        serverId = srv.id
                                    )
                                }.getOrNull()
                            }
                            if (res != null && res.success && res.streamUrl.isNotBlank()) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    verifiedServerIds = verifiedServerIds + srv.id
                                    probedStreams = probedStreams + (srv.id to res)
                                }
                            }
                        } finally {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                probingServerIds = probingServerIds - srv.id
                            }
                            gate.release()
                        }
                    }
                }
            }
        } finally {
            isProbingServers = false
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

    fun runManualSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.length < 2) {
            manualSearchError = "Enter at least 2 characters"
            manualCandidates = emptyList()
            return
        }
        isSearchingManual = true
        manualSearchError = null
        scope.launch {
            val hits = runCatching {
                if (isExtensionLocked && extReq != null) {
                    com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.searchStrictExtensionMatches(
                        serverId = extReq.item.serverId,
                        query = q,
                        type = type
                    )
                } else {
                    com.nyyrox.aniverse.data.movie.MovieRepository.searchManualCandidates(
                        serverId = selectedServerId,
                        query = q,
                        type = type
                    )
                }
            }.getOrDefault(emptyList())
            isSearchingManual = false
            manualCandidates = hits
            if (hits.isEmpty()) {
                manualSearchError = "No results found on ${currentServer.label} for \"$q\""
            }
        }
    }

    fun openManualSearchDialog() {
        val seed = manualSearchQuery.ifBlank { details?.title.orEmpty() }
        manualSearchQuery = seed
        showManualSearchDialog = true
        if (seed.length >= 2 && manualCandidates.isEmpty()) {
            runManualSearch(seed)
        }
    }

    fun pickManualCandidate(candidate: com.nyyrox.aniverse.data.movie.MovieManualCandidate) {
        showManualSearchDialog = false
        val srv = allServers.find { it.id == selectedServerId } ?: currentServer
        activeStreamJob?.cancel()
        val reqSeq = ++activeRequestSeq
        isLoadingStream = true
        streamError = null
        hybridSnifferFallback = false
        selectedQuality = null
        selectedStreamUrl = null
        autoPickedPartialUrl = null
        isAutoQuality = true
        slowExtractionElapsed = false
        streamResult = null
        streamStatusText = "Extracting \"${candidate.title}\" from ${srv.label}..."
        activeStreamJob = scope.launch {
            try {
                val onPickPartial: (MovieStreamResult) -> Unit = { partial ->
                    scope.launch {
                        if (reqSeq != activeRequestSeq) return@launch
                        streamStatusText = "Loading stream from ${srv.label}..."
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
                val res = if (isExtensionLocked && extReq != null) {
                    val overrideReq = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.pinCandidateRequest(
                        baseReq = pinnedExtensionReq ?: extReq,
                        candidate = candidate,
                        fallbackType = type
                    )
                    pinnedExtensionReq = overrideReq
                    val loadedCandDetail = runCatching {
                        com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.loadExtensionDetails(overrideReq.token)
                    }.getOrNull()
                    if (reqSeq == activeRequestSeq && loadedCandDetail != null) {
                        pinnedExtDetailState = loadedCandDetail
                    }
                    com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.resolveExtensionPlayback(
                        req = overrideReq,
                        season = currentSeason,
                        episode = currentEpisode,
                        dubId = selectedDub,
                        fallbackTmdbId = candidate.tmdbId ?: id,
                        fallbackImdbId = candidate.imdbId ?: details?.imdbId,
                        onPartialResult = onPickPartial
                    )
                } else {
                    pinnedManualCandidate = candidate.copy(sourceServerId = candidate.sourceServerId.ifBlank { srv.id })
                    com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                        candidate = candidate,
                        fallbackTmdbId = id,
                        fallbackType = type,
                        season = currentSeason,
                        episode = currentEpisode,
                        dubId = selectedDub,
                        fallbackImdbId = details?.imdbId,
                        serverId = srv.id,
                        onPartialResult = onPickPartial
                    )
                }
                if (reqSeq != activeRequestSeq) return@launch
                if (res.success && res.streamUrl.isNotBlank()) {
                    streamResult = res
                    streamError = null
                } else {
                    streamResult = res
                    streamError = res.error ?: "${srv.label} found no playable links for \"${candidate.title}\"."
                }
                isLoadingStream = false
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (reqSeq != activeRequestSeq) return@launch
                streamError = e.message ?: "Failed loading selected match"
                isLoadingStream = false
            }
        }
    }

    fun isNetworkOnline(): Boolean {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val net = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun loadDirectStream(targetServerId: String = selectedServerId, forceFreshLive: Boolean = false) {
        val offlineEp = if (!forceFreshLive) {
            downloadManager.getDownloadedMovieEpisode(id, currentSeason, currentEpisode)
        } else null
        val canPlayOfflineEp = offlineEp != null &&
            com.nyyrox.aniverse.data.download.DownloadExporter.isUriAccessible(context, offlineEp.filePath) &&
            (selectedDub == null ||
                offlineEp.audio.isNullOrBlank() ||
                offlineEp.audio.equals(selectedDub, ignoreCase = true) ||
                !isNetworkOnline())

        if (canPlayOfflineEp) {
            activeStreamJob?.cancel()
            activeRequestSeq++
            selectedServerId = "downloaded_offline"
            userLockedServer = true
            streamResult = buildOfflineStreamResult(offlineEp!!)
            streamError = null
            hybridSnifferFallback = false
            isLoadingStream = false
            return
        }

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
        streamStatusText = when {
            forceFreshLive -> "Reconnecting ${srv.label} live stream..."
            extensionRequestToken != null -> "Loading ${srv.label} streams..."
            else -> "Searching ${srv.label}..."
        }
        if (forceFreshLive) {
            failedStreamUrls = emptySet()
            selectedStreamUrl = null
            autoPickedPartialUrl = null
            streamResult = null
        } else if (selectedDub != null || !downloadManager.isMovieEpisodeDownloaded(id, currentSeason, currentEpisode)) {
            streamResult = null
        }
        activeStreamJob = scope.launch {
            try {

                val curExtReq = pinnedExtensionReq ?: extReq
                val activeDetails = pinnedExtDetailState?.details ?: details ?: run {
                    if (curExtReq != null) {
                        val loaded = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.loadExtensionDetails(curExtReq.token)
                        extDetailState = loaded
                        loaded?.details
                    } else if (id > 0) {
                        MovieRepository.getDetails(id, type)
                    } else null
                }?.also { details = it }
                val targetTitle = activeDetails?.title?.takeIf { it.isNotBlank() } ?: curExtReq?.item?.title ?: "selected title"
                streamStatusText = if (curExtReq != null) {
                    "Extracting ${srv.label} streams..."
                } else {
                    "Searching ${srv.label} for \"$targetTitle\"..."
                }
                val onPartial: (MovieStreamResult) -> Unit = { partial ->
                    scope.launch {
                        if (reqSeq != activeRequestSeq) return@launch
                        streamStatusText = "Loading playable stream from ${srv.label}..."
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
                val matchingPinnedCandidate = pinnedManualCandidate?.takeIf {
                    it.sourceServerId.equals(srv.id, ignoreCase = true)
                }
                val rawRes = when {
                    curExtReq != null && (isExtensionLocked || srv.id.equals(curExtReq.item.serverId, ignoreCase = true)) -> {
                        com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.resolveExtensionPlayback(
                            req = curExtReq,
                            season = currentSeason,
                            episode = currentEpisode,
                            dubId = selectedDub,
                            fallbackTmdbId = activeDetails?.id?.takeIf { it > 0 } ?: id,
                            fallbackImdbId = activeDetails?.imdbId,
                            onPartialResult = onPartial
                        )
                    }
                    matchingPinnedCandidate != null -> {
                        com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                            candidate = matchingPinnedCandidate,
                            fallbackTmdbId = activeDetails?.id?.takeIf { it > 0 } ?: id,
                            fallbackType = if (isTv) "tv" else "movie",
                            season = currentSeason,
                            episode = currentEpisode,
                            dubId = selectedDub,
                            fallbackImdbId = activeDetails?.imdbId,
                            serverId = srv.id,
                            onPartialResult = onPartial
                        )
                    }
                    else -> {
                        val cachedProbe = if (selectedDub == null) probedStreams[srv.id] else null
                        cachedProbe ?: MovieRepository.fetchMovieStream(
                            id = activeDetails?.id?.takeIf { it > 0 } ?: id,
                            type = if (isTv) "tv" else "movie",
                            season = currentSeason,
                            episode = currentEpisode,
                            title = activeDetails?.title ?: curExtReq?.item?.title,
                            year = activeDetails?.year ?: curExtReq?.item?.year?.toString(),
                            dubId = selectedDub,
                            imdbId = activeDetails?.imdbId ?: curExtReq?.item?.imdbIdHint,
                            serverId = srv.id,
                            onPartialResult = onPartial
                        )
                    }
                }
                val extDubChoices = (pinnedExtDetailState ?: extDetailState)?.dubStatuses.orEmpty()
                val res = if (rawRes.dubs.isEmpty() && extDubChoices.size > 1) {
                    val activeAudio = selectedDub ?: extDubChoices.first()
                    rawRes.copy(
                        dubs = extDubChoices.map { d ->
                            com.nyyrox.aniverse.data.movie.MovieDub(id = d, label = d, selected = d == activeAudio)
                        }
                    )
                } else rawRes
                if (reqSeq != activeRequestSeq) return@launch
                if (res?.success == true) {
                    verifiedServerIds = verifiedServerIds + srv.id
                    probedStreams = probedStreams + (srv.id to res)
                    streamResult = res
                    val currentQuals = res.streams.map { it.quality }
                    val currentUrls = res.streams.map { it.streamUrl }
                    if (selectedStreamUrl != null && selectedStreamUrl !in currentUrls) {
                        selectedStreamUrl = null
                        autoPickedPartialUrl = null
                    }
                    if (selectedQuality !in currentQuals) {
                        selectedQuality = null
                        if (selectedStreamUrl == null) isAutoQuality = true
                    }
                    streamError = null
                } else {
                    if (res?.downloadableFiles?.isNotEmpty() == true) {
                        downloadableFallbackResult = res
                    }
                    streamResult = res
                    if (!srv.isDirect) {
                        // Hybrid decrypt failed cleanly -> fall back seamlessly to WebView StreamSniffer / IframePlayerView
                        hybridSnifferFallback = true
                        streamError = null
                    } else {
                        val failedMsg = res?.error ?: "Could not load stream from ${srv.label}"
                        val dlFallback = res?.takeIf { it.downloadableFiles.isNotEmpty() } ?: downloadableFallbackResult
                        if (userLockedServer && res?.downloadableFiles?.isNotEmpty() == true) {
                            streamError = res.error ?: "Not streamable directly — ${res.downloadableFiles.size} file(s) can be downloaded."
                        } else if (!tryAutoAdvanceServer(srv, "${srv.label} unavailable")) {
                            if (dlFallback != null && dlFallback.downloadableFiles.isNotEmpty()) {
                                streamResult = dlFallback
                                streamError = dlFallback.error ?: "Not streamable directly — ${dlFallback.downloadableFiles.size} file(s) can be downloaded."
                            } else {
                                streamError = failedMsg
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
                    val dlFallback = downloadableFallbackResult
                    if (!tryAutoAdvanceServer(srv, "${srv.label} error")) {
                        if (dlFallback != null && dlFallback.downloadableFiles.isNotEmpty()) {
                            streamResult = dlFallback
                            streamError = dlFallback.error ?: "Not streamable directly — ${dlFallback.downloadableFiles.size} file(s) can be downloaded."
                        } else {
                            streamError = e.message ?: "Stream extraction error"
                        }
                    }
                }
                isLoadingStream = false
            }
        }
    }

    fun refreshLiveStream(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        if (manual) {
            liveAutoRefreshCount = 0
        } else {
            if (liveAutoRefreshCount >= 2 || now - lastLiveRefreshAtMs < 8_000L) {
                return
            }
            liveAutoRefreshCount++
        }
        lastLiveRefreshAtMs = now
        loadDirectStream(selectedServerId, forceFreshLive = true)
    }

    LaunchedEffect(
        id, type, currentSeason, currentEpisode, selectedDub,
        selectedServerId, partyRoomId, partyController != null, partyInitApplied,
        isDirectDecryptFirst, hybridSnifferFallback
    ) {
        if (!partyRoomId.isNullOrBlank() && (partyController == null || !partyInitApplied)) {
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

    val latestAllServers by androidx.compose.runtime.rememberUpdatedState(allServers)
    val latestBuiltinServers by androidx.compose.runtime.rememberUpdatedState(partyBuiltinServers)
    val latestSelectedServerId by androidx.compose.runtime.rememberUpdatedState(selectedServerId)
    val latestSelectedDub by androidx.compose.runtime.rememberUpdatedState(selectedDub)
    val latestEffectiveSelectedDub by androidx.compose.runtime.rememberUpdatedState(effectiveSelectedDub)
    val latestStreamResult by androidx.compose.runtime.rememberUpdatedState(streamResult)
    val latestCurrentSeason by androidx.compose.runtime.rememberUpdatedState(currentSeason)
    val latestCurrentEpisode by androidx.compose.runtime.rememberUpdatedState(currentEpisode)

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
        if (hostPartyOnStart && !isExtensionLocked && partyController == null && details != null) {
            isPartyBusy = true
            try {
                if (latestBuiltinServers.none { it.id.equals(latestSelectedServerId, ignoreCase = true) }) {
                    switchToServer("auto", lockManual = false)
                }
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
                if (initS > 0 && initS != latestCurrentSeason) currentSeason = initS
                if (initE > 0 && initE != latestCurrentEpisode) currentEpisode = initE
            }
            val initProvRaw = MovieRooms.of(ctrl.initialServer, id, ctrl.initialEpisode)?.provider
                ?: ctrl.initialServer.substringAfterLast(':')
            val searchPool = (latestBuiltinServers + latestAllServers).distinctBy { it.id }
            val initProvMatch = searchPool.firstOrNull {
                it.id.equals(initProvRaw, ignoreCase = true) || it.label.equals(initProvRaw, ignoreCase = true)
            }
            if (initProvMatch != null) {
                partyPinnedServerId = initProvMatch.id
                if (!initProvMatch.id.equals(latestSelectedServerId, ignoreCase = true)) {
                    selectedServerId = initProvMatch.id
                }
            }
            partyInitApplied = true
        } else if (latestBuiltinServers.none { it.id.equals(latestSelectedServerId, ignoreCase = true) }) {
            switchToServer("auto", lockManual = false)
        }
        ctrl.onEpisode = { packed ->
            if (isTv) {
                val (s, e) = MovieRooms.unpackEp(packed)
                if (s > 0 && s != latestCurrentSeason) currentSeason = s
                if (e > 0 && e != latestCurrentEpisode) currentEpisode = e
            }
        }
        ctrl.onServer = { srvTag ->
            val rawProv = MovieRooms.of(srvTag, id, 1)?.provider ?: srvTag.substringAfterLast(':')
            val searchPool = (latestBuiltinServers + latestAllServers).distinctBy { it.id }
            val matched = searchPool.firstOrNull {
                it.id.equals(rawProv, ignoreCase = true) || it.label.equals(rawProv, ignoreCase = true)
            }
            if (matched != null) {
                partyPinnedServerId = matched.id
                if (!matched.id.equals(latestSelectedServerId, ignoreCase = true)) {
                    selectedServerId = matched.id
                }
            }
        }
        ctrl.onDubId = { dubId ->
            if (dubId.isNotBlank() && dubId != latestSelectedDub && dubId != latestEffectiveSelectedDub) {
                selectedDub = dubId
            }
        }
        ctrl.onDub = { wantDub ->
            val dubsList = latestStreamResult?.dubs.orEmpty()
            val match = if (wantDub) {
                dubsList.firstOrNull { it.label.contains("english", ignoreCase = true) || it.label.contains("dub", ignoreCase = true) }
            } else {
                dubsList.firstOrNull { it.label.contains("original", ignoreCase = true) || it.label.contains("sub", ignoreCase = true) || it.selected }
                    ?: dubsList.firstOrNull()
            }
            if (match != null && match.id != latestSelectedDub && match.id != latestEffectiveSelectedDub) {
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
                sizeBytes = s.size,
                format = s.format,
                isDownloadOnly = s.isDownloadOnly
            )
        }.distinctBy { opt ->
            opt.resolutionNum?.takeIf { it > 0 }?.toString()
                ?: opt.id.replace(Regex("#\\d+$"), "").trim().lowercase()
        }
    }

    LaunchedEffect(externalQualityTracks, selectedQuality) {
        val prefQ = selectedQuality ?: return@LaunchedEffect
        if (selectedStreamUrl == null && externalQualityTracks.isNotEmpty()) {
            val matched = externalQualityTracks.firstOrNull {
                !it.isDownloadOnly && it.id.equals(prefQ, ignoreCase = true)
            }
            if (matched != null) {
                selectedStreamUrl = matched.streamUrl
                isAutoQuality = false
            }
        }
    }

    val playerServerOptions = remember(visibleServers, selectedServerId, currentStreamUrl, isDirectDecryptFirst, downloadedMovies, id, currentSeason, currentEpisode) {
        val offlineEp = if (downloadManager.isMovieEpisodeDownloaded(id, currentSeason, currentEpisode)) {
            downloadManager.getDownloadedMovieEpisode(id, currentSeason, currentEpisode)
        } else null
        val onlineList = visibleServers.map { srv ->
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
        if (offlineEp != null) {
            val offlineOpt = StreamServerOption(
                serverId = "downloaded_offline",
                serverName = "Downloaded (Offline)",
                streamUrl = offlineEp.filePath,
                isHls = false
            )
            listOf(offlineOpt) + onlineList
        } else onlineList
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
                act.requestedOrientation = defaultNonFullscreenOrientation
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
    val playerHairline = if (isDark) Color(0x18FFFFFF) else Color(0x12000000)
    val playerTextPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val playerTextSecondary = if (isDark) Color(0xFFA3A3A3) else Color(0xFF525252)
    val playerTextMuted = Color(0xFF737373)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else playerBg.copy(alpha = bgAlpha))
            .then(if (!isFullscreen) Modifier.navigationBarsPadding() else Modifier)
    ) {
        val videoDragModifier = if (isFullscreen) {
            Modifier
        } else {
            Modifier.graphicsLayer {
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
        }

        val belowDragModifier = Modifier.graphicsLayer {
            if (progress > 0f) {
                val s = lerp(1f, targetScale, progress)
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0f)
                translationY = lerp(0f, targetMiniY * 0.45f, progress)
                alpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
                shape = RoundedCornerShape((progress * 18f).dp)
                clip = progress > 0.02f
            }
        }

        @Composable
        fun VideoPlayerFrame(frameModifier: Modifier) {
            // ───────── VIDEO PLAYER CONTAINER (morphs to miniplayer on drag) ─────────
            Box(
                modifier = frameModifier
                    .then(videoDragModifier)
                    .background(Color.Black)
                    .onGloballyPositioned {
                        if (progress == 0f && !isScreenExiting && !isFullscreen) {
                            MiniPlayerManager.videoSlot = it.boundsInRoot()
                        }
                    }
            ) {
                key(currentSeason, currentEpisode, selectedServerId, selectedDub, extensionRequestToken) {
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable { openManualSearchDialog() }
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "Search match",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Search",
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .then(
                                            if (isExtensionLocked) Modifier
                                            else Modifier.clickable { showLoadingServerDialog = true }
                                        )
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Dns,
                                        contentDescription = if (isExtensionLocked) "Extension Source" else "Switch Server",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isExtensionLocked) currentServer.label else activeServerDisplay,
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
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

                    if (showLoadingServerDialog && !isExtensionLocked) {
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
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (!userLockedServer) Color.White.copy(alpha = 0.14f)
                                                else Color.White.copy(alpha = 0.05f)
                                            )
                                            .clickable {
                                                showLoadingServerDialog = false
                                                if (partyController?.isPartyGuest == true) {
                                                    Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    switchToServer("auto", lockManual = false)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Auto (Auto-failover)",
                                            color = if (!userLockedServer) Color.White else Color(0xFFD0D0D8),
                                            fontSize = 13.sp,
                                            fontWeight = if (!userLockedServer) FontWeight.Bold else FontWeight.Medium
                                        )
                                        if (!userLockedServer) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (isProbingServers) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.6.dp,
                                                color = Color(0xFF9A9AA0)
                                            )
                                            Text(
                                                text = "Searching more servers...",
                                                color = Color(0xFF9A9AA0),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    visibleServers.forEach { srv ->
                                        val isSel = srv.id == selectedServerId
                                        val isProbing = srv.id in probingServerIds || (isSel && isLoadingStream)
                                        val isFound = srv.id in verifiedServerIds || (isSel && !isLoadingStream && streamResult?.success == true)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = srv.label,
                                                    color = if (isSel) Color.White else Color(0xFFD0D0D8),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                                )
                                                if (srv.isDirect) {
                                                    when {
                                                        isProbing -> CircularProgressIndicator(
                                                            modifier = Modifier.size(10.dp),
                                                            strokeWidth = 1.4.dp,
                                                            color = Color.White
                                                        )
                                                        isFound -> Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.White)
                                                        )
                                                        else -> Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(0xFF6B6B73))
                                                        )
                                                    }
                                                }
                                            }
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

                    if (showManualSearchDialog) {
                        AlertDialog(
                            onDismissRequest = { showManualSearchDialog = false },
                            containerColor = Color(0xFF141418),
                            titleContentColor = Color.White,
                            title = {
                                Text(
                                    "Wrong show? Search ${currentServer.label}",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = manualSearchQuery,
                                            onValueChange = { manualSearchQuery = it },
                                            singleLine = true,
                                            label = { Text("Search title", fontSize = 12.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color.White,
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedLabelColor = Color.White,
                                                unfocusedLabelColor = Color(0xFFA1A1AA),
                                                cursorColor = Color.White
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White)
                                                .clickable(enabled = !isSearchingManual) {
                                                    runManualSearch(manualSearchQuery)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSearchingManual) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.Black
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.Search,
                                                    contentDescription = "Search",
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!manualSearchError.isNullOrBlank()) {
                                        Text(
                                            text = manualSearchError.orEmpty(),
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 12.sp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 260.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        manualCandidates.forEach { cand ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .mochyPress { pickManualCandidate(cand) }
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color.White.copy(alpha = 0.06f))
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(38.dp)
                                                        .height(54.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White.copy(alpha = 0.08f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (cand.posterUrl.startsWith("http")) {
                                                        AsyncImage(
                                                            model = cand.posterUrl,
                                                            contentDescription = null,
                                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Default.Search,
                                                            contentDescription = null,
                                                            tint = Color.White.copy(alpha = 0.45f),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cand.title,
                                                        color = Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val metaLine = listOfNotNull(
                                                        cand.year?.toString(),
                                                        cand.type.uppercase()
                                                    ).joinToString(" · ")
                                                    if (metaLine.isNotBlank()) {
                                                        Text(
                                                            text = metaLine,
                                                            color = Color(0xFFA1A1AA),
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showManualSearchDialog = false }) {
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
                                        statusTitle = streamStatusText,
                                        subtitle = if (slowExtractionElapsed) {
                                            "Still trying mirrors on ${currentServer.label} — switch server or search manually"
                                        } else {
                                            details?.title?.takeIf { it.isNotBlank() } ?: currentServer.label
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
                                    val downloadableFiles = streamResult?.downloadableFiles.orEmpty()
                                    val magnetUris = streamResult?.externalTorrentUris.orEmpty()
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(20.dp)
                                    ) {
                                        if (downloadableFiles.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(Color(0x2622C55E))
                                                    .border(1.dp, Color(0x6622C55E), RoundedCornerShape(20.dp))
                                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Download, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = "CAN BE DOWNLOADED",
                                                    color = Color(0xFF4ADE80),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp
                                                )
                                            }
                                        }
                                        Text(
                                            text = streamError ?: "Stream unavailable",
                                            color = Color(0xFFB4B4BC),
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            maxLines = 6,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (downloadableFiles.isNotEmpty()) {
                                                val dlAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                                                val dlInk = com.nyyrox.aniverse.ui.components.contrastOnAccent(dlAccent)
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(dlAccent)
                                                        .clickable {
                                                            downloadTargetSeason = currentSeason
                                                            downloadTargetEpisode = currentEpisode
                                                            val epDot = epName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                                                            downloadTargetEpTitle = if (isTv) "S$currentSeason E$currentEpisode$epDot" else details?.title
                                                            downloadTargetRange = null
                                                            showDownloadOptionsSheet = true
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Default.Download, null, tint = dlInk, modifier = Modifier.size(16.dp))
                                                    Text("Download (${downloadableFiles.size})", color = dlInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                            } else if (magnetUris.isNotEmpty()) {
                                                val primaryUri = magnetUris.first()
                                                val magnetAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                                                val magnetInk = com.nyyrox.aniverse.ui.components.contrastOnAccent(magnetAccent)
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(magnetAccent)
                                                        .clickable {
                                                            runCatching {
                                                                val intent = android.content.Intent(
                                                                    android.content.Intent.ACTION_VIEW,
                                                                    android.net.Uri.parse(primaryUri)
                                                                ).apply {
                                                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                }
                                                                context.startActivity(android.content.Intent.createChooser(intent, "Open Torrent / Magnet"))
                                                            }.onFailure {
                                                                Toast.makeText(context, "No torrent app found — copying magnet URI instead", Toast.LENGTH_SHORT).show()
                                                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Magnet URI", primaryUri))
                                                            }
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Default.Download, null, tint = magnetInk, modifier = Modifier.size(16.dp))
                                                    Text("Open Magnet", color = magnetInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color(0xFF2A2A32))
                                                        .clickable {
                                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("Magnet URI", primaryUri))
                                                            Toast.makeText(context, "Magnet link copied", Toast.LENGTH_SHORT).show()
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                                ) {
                                                    Text("Copy Magnet", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color.White)
                                                        .clickable {
                                                            liveAutoRefreshCount = 0
                                                            loadDirectStream(forceFreshLive = isLive || streamResult?.isLive == true)
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                                    Text("Retry", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .mochyPress { openManualSearchDialog() }
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(Color(0xFF2A2A32))
                                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                                            ) {
                                                Text("Search Match", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            val fallback = if (partyController?.isPartyGuest == true) null else {
                                                visibleServers.dropWhile { it.id != currentServer.id }.drop(1).firstOrNull { it.isDirect || it.embedUrl.isNotBlank() }
                                                    ?: visibleServers.find { !it.isDirect && it.embedUrl.isNotBlank() }
                                            }
                                            if (fallback != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .mochyPress { switchToServer(fallback.id) }
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color(0xFF222226))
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
                                    episode = if (isTv) currentEpisode else 0,
                                    episodeTitle = if (isTv) epName else details?.tagline?.takeIf { it.isNotBlank() },
                                    episodeItems = if (isTv) {
                                        remember(episodes) {
                                            episodes.map { ep ->
                                                com.nyyrox.aniverse.player.CinePlayerEpisodeItem(
                                                    number = ep.episodeNumber,
                                                    title = ep.name,
                                                    stillUrl = ep.stillUrl,
                                                    overview = ep.overview
                                                )
                                            }
                                        }
                                    } else emptyList(),
                                    logoUrl = details?.logoUrl?.takeIf { it.isNotBlank() },
                                    overview = if (isTv) null else details?.overview?.takeIf { it.isNotBlank() },
                                    metaYear = details?.year?.takeIf { it.isNotBlank() },
                                    metaRating = details?.rating?.takeIf { it > 0.0 }?.let { "★ %.1f".format(it) },
                                    metaGenres = details?.genres?.map { it.name }.orEmpty(),
                                    metaCast = details?.cast?.take(4)?.map { it.name }.orEmpty(),
                                    nextEpisodeTitle = nextEpObj?.name,
                                    nextEpisodeImage = nextEpObj?.stillUrl?.takeIf { it.isNotBlank() }
                                        ?: details?.backdropUrl
                                        ?: details?.posterUrl,
                                    posterUrl = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: details?.posterUrl,
                                    streamUrl = currentStreamUrl,
                                    isDirectStream = true,
                                    useStreamProxy = activeStream?.useProxy == true,
                                    isHls = activeStream?.format.equals("hls", ignoreCase = true) || streamResult?.format.equals("hls", ignoreCase = true),
                                    isDash = activeStream?.format.equals("dash", ignoreCase = true) || streamResult?.format.equals("dash", ignoreCase = true),
                                    drmScheme = activeStream?.drmScheme,
                                    drmKeyId = activeStream?.drmKeyId,
                                    drmKey = activeStream?.drmKey,
                                    drmLicenseUrl = activeStream?.drmLicenseUrl,
                                    drmHeaders = activeStream?.drmHeaders.orEmpty(),
                                    isLiveStream = isLive || streamResult?.isLive == true,
                                    isSeekable = if (isLive || streamResult?.isLive == true) false else activeStream?.isSeekable ?: true,
                                    isDub = selectedDub != null,
                                    audioMode = selectedDub?.let { "DUB" },
                                    headers = effectiveStreamHeaders,
                                    externalSubtitles = subtitleTracks,
                                    isFullscreen = isFullscreen,
                                    onToggleFullscreen = { toggleFullscreen() },
                                    onBack = handleExit,
                                    onCollapseToMiniPlayer = if (partyController == null) handleExit else null,
                                    onDragDownDelta = if (partyController == null) { dy ->
                                        if (!isFullscreen && !isScreenExiting) {
                                            val next = (dy / maxDragPx).coerceIn(0f, 1f)
                                            scope.launch { dragProgress.snapTo(next) }
                                        }
                                    } else null,
                                    onDragDownRelease = if (partyController == null) { dy ->
                                        if (!isFullscreen && !isScreenExiting) {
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
                                    initialTimeMs = if (partyController != null && partyController?.isHost == false) 0L else savedPos,
                                    anilistId = syntheticPlayerId,
                                    season = if (isTv) currentSeason else 0,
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
                                    onSearchMatchClick = { openManualSearchDialog() },
                                    onSearchSource = { q ->
                                        runCatching {
                                            val activeExt = pinnedExtensionReq ?: extReq
                                            if (isExtensionLocked && activeExt != null) {
                                                com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.searchStrictExtensionMatches(
                                                    serverId = activeExt.item.serverId,
                                                    query = q,
                                                    type = type
                                                )
                                            } else {
                                                com.nyyrox.aniverse.data.movie.MovieRepository.searchManualCandidates(
                                                    serverId = selectedServerId,
                                                    query = q,
                                                    type = type
                                                )
                                            }
                                        }.getOrDefault(emptyList())
                                    },
                                    onPickSearchMatch = { cand -> pickManualCandidate(cand) },
                                    externalAudioTracks = externalAudioTracks,
                                    onSelectAudioTrack = { track ->
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can switch audio", Toast.LENGTH_SHORT).show()
                                        } else {
                                            selectedDub = track.id
                                            selectedStreamUrl = null
                                            storage.setPreferredMovieDub(id, type, track.id)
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
                                        storage.setPreferredMovieQuality(id, type, null)
                                        Toast.makeText(context, "Quality: Auto", Toast.LENGTH_SHORT).show()
                                    },
                                    onSelectQualityTrack = { qual ->
                                        isAutoQuality = false
                                        selectedQuality = qual.id
                                        selectedStreamUrl = qual.streamUrl
                                        storage.setPreferredMovieQuality(id, type, qual.id)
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
                                        if (vm != null) {
                                            vm.saveMovieProgress(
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
                                        } else {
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
                                        }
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
                                        val nextUntried = sameResUntried ?: allCands.firstOrNull { cand ->
                                            cand.streamUrl != currentStreamUrl && cand.streamUrl !in failedStreamUrls
                                        }
                                        val isLivePlayback = isLive || streamResult?.isLive == true
                                        if (nextUntried != null) {
                                            failedStreamUrls = failedStreamUrls + currentStreamUrl
                                            selectedQuality = nextUntried.quality
                                            selectedStreamUrl = nextUntried.streamUrl
                                            Toast.makeText(context, "Trying alternate ${currentServer.label} link (${nextUntried.quality})...", Toast.LENGTH_SHORT).show()
                                        } else if (isLivePlayback && liveAutoRefreshCount < 2 && (System.currentTimeMillis() - lastLiveRefreshAtMs) >= 8_000L) {
                                            Toast.makeText(context, "Refreshing ${currentServer.label} live stream...", Toast.LENGTH_SHORT).show()
                                            refreshLiveStream(manual = false)
                                        } else if (selectedServerId == "downloaded_offline" || streamResult?.server == "Offline Download") {
                                            streamError = "Offline downloaded file failed to play."
                                            streamResult = null
                                        } else if (!currentServer.isDirect) {
                                            Toast.makeText(context, "Direct stream failed — switching to ${currentServer.label} sniffer...", Toast.LENGTH_SHORT).show()
                                            streamResult = null
                                            streamError = null
                                            hybridSnifferFallback = true
                                        } else if (!tryAutoAdvanceServer(currentServer, "${currentServer.label} failed")) {
                                            streamError = "${currentServer.label} link failed to play. Try another server."
                                            streamResult = null
                                        }
                                    },
                                    onRefreshLiveStream = if (isLive || streamResult?.isLive == true) {
                                        { refreshLiveStream(manual = true) }
                                    } else null,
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
                        } else {
                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CineStreamLoader(
                                        statusTitle = streamStatusText,
                                        subtitle = details?.title?.takeIf { it.isNotBlank() } ?: currentServer.label
                                    )
                                }
                                Box(Modifier.align(Alignment.TopCenter)) {
                                    LoadingTopControlsOverlay()
                                }
                            }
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
                                            val fallback = if (partyController?.isPartyGuest == true) null else {
                                                visibleServers.dropWhile { it.id != currentServer.id }.drop(1)
                                                    .firstOrNull { it.isDirect || it.embedUrl.isNotBlank() }
                                                    ?: visibleServers.firstOrNull { it.id != currentServer.id && (it.isDirect || it.embedUrl.isNotBlank()) }
                                            }
                                            if (fallback != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .mochyPress { switchToServer(fallback.id) }
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(Color(0xFF222226))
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
        }

        val d = details
        val animeMirror = remember(d) { d?.toAnime() }
        val epGridColumns = if (useTabletSplitLayout) 4 else 5
        var isSpoilerFree by remember { mutableStateOf(storage.isSpoilerFreeMode()) }

        val renderHeaderSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            // 1. Header: title + series ep line (hidden for movies!) + quiet meta line + Watch Together chip
            item(key = "header") {
                val metaLine = listOfNotNull(
                    d?.rating?.takeIf { it > 0 && !isLive }?.let { "★ ${String.format(Locale.US, "%.1f", it)}" },
                    when {
                        isLive -> "Live Stream"
                        type.equals("torrent", ignoreCase = true) -> "Torrent"
                        isTv -> "TV Series"
                        else -> "Movie"
                    },
                    d?.runtime?.takeIf { it > 0 && !isLive }?.let { "${it}m" },
                    d?.year?.takeIf { it.isNotBlank() }?.take(4)
                ).joinToString("  ·  ")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isLive) {
                            Row(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444))
                                )
                                Text(
                                    text = "LIVE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    letterSpacing = 0.7.sp
                                )
                            }
                        }
                        Text(
                            text = d?.title ?: (if (isLoadingDetails) "Loading..." else if (isLive) "Live Stream" else if (isTv) "Series" else "Movie"),
                            fontSize = if (useTabletSplitLayout) 21.sp else 24.sp,
                            lineHeight = if (useTabletSplitLayout) 27.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = playerTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isTv) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .size(34.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val next = !isSpoilerFree
                                        isSpoilerFree = next
                                        storage.setSpoilerFreeMode(next)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSpoilerFree) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (isSpoilerFree) "Show episode spoilers" else "Hide episode spoilers",
                                    tint = if (isSpoilerFree) playerTextPrimary else playerTextMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(34.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { showReportBugDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BugReport,
                                contentDescription = "Report issue",
                                tint = playerTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (isTv) {
                        Spacer(Modifier.height(8.dp))
                        val epSpoilerMod = if (isSpoilerFree) {
                            Modifier
                                .blur(5.dp, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                                .then(
                                    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) Modifier.alpha(0.08f)
                                    else Modifier.alpha(0.72f)
                                )
                        } else {
                            Modifier
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "S$currentSeason · Ep $currentEpisode  ·  ",
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = playerTextSecondary
                            )
                            Text(
                                text = epName?.takeIf { it.isNotBlank() } ?: "Episode $currentEpisode",
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = playerTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = epSpoilerMod.weight(1f, fill = false)
                            )
                        }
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(end = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isExtensionLocked) {
                            PartyEntryChip(
                                party = partyController,
                                busy = isPartyBusy,
                                onClick = { showPartySheet = true }
                            )
                        }

                        // Server Switcher Chip (locked to originating extension when in extension mode)
                        if (isExtensionLocked) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Dns, contentDescription = "Extension Source", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = currentServer.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = playerTextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "EXT",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = playerTextMuted
                                )
                            }
                        } else run {
                            var pageServerMenuOpen by remember { mutableStateOf(false) }
                            val menuBg = if (isDark) Color(0xFF1C1C1C) else Color.White
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(playerSurface)
                                        .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                        .zenkaiFocus(RoundedCornerShape(20.dp))
                                        .mochyPress { pageServerMenuOpen = true }
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isProbingServers) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp,
                                            color = playerTextPrimary
                                        )
                                    } else {
                                        Icon(Icons.Default.Dns, contentDescription = "Switch Server", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                    }
                                    Text(
                                        text = when {
                                            isProbingServers && verifiedServerIds.isEmpty() -> "Searching servers..."
                                            isLoadingStream && slowExtractionElapsed -> "Wait/Switch · ${currentServer.label}"
                                            else -> currentServer.label
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = playerTextPrimary,
                                        maxLines = 1
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = "Switch Server",
                                        tint = playerTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = pageServerMenuOpen,
                                    onDismissRequest = { pageServerMenuOpen = false },
                                    modifier = Modifier.background(Color(0xFF141416))
                                ) {
                                    val installedExtServerIds = remember(installedExtensions) {
                                        installedExtensions.map { it.serverId.lowercase() }.toSet()
                                    }
                                    val preInstalledServers = remember(visibleServers, installedExtServerIds) {
                                        visibleServers.filter { srv ->
                                            srv.id.lowercase() !in installedExtServerIds
                                        }
                                    }
                                    val installedExtServers = remember(visibleServers, installedExtServerIds) {
                                        visibleServers.filter { srv ->
                                            srv.id.lowercase() in installedExtServerIds
                                        }
                                    }
                                    var serverTabPage by remember(pageServerMenuOpen) {
                                        mutableIntStateOf(
                                            if (selectedServerId.lowercase() in installedExtServerIds && installedExtServers.isNotEmpty()) 1 else 0
                                        )
                                    }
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
                                            onClick = { pageServerMenuOpen = false }
                                        )
                                    }
                                    if (partyController == null && extLockedServer == null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF1C1C1F))
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            listOf(
                                                0 to "Pre-Installed",
                                                1 to "Extensions (${installedExtServers.size})"
                                            ).forEach { (tabIdx, tabLabel) ->
                                                val selTab = serverTabPage == tabIdx
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .mochyPress { serverTabPage = tabIdx }
                                                        .clip(CircleShape)
                                                        .background(if (selTab) Color.White else Color.Transparent)
                                                        .padding(vertical = 6.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = tabLabel,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selTab) Color.Black else Color(0xFF9A9AA0),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (serverTabPage == 0 || partyController != null || extLockedServer != null) {
                                        if (isCurrentDownloaded) {
                                            val isOfflineSel = streamResult?.server == "Offline Download" || selectedServerId == "downloaded_offline"
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Downloaded (Offline)",
                                                        color = if (isOfflineSel) Color.White else Color(0xFF9A9AA0),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isOfflineSel) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                },
                                                onClick = {
                                                    pageServerMenuOpen = false
                                                    switchToServer("downloaded_offline")
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Auto (Auto-failover)",
                                                    color = if (!userLockedServer) Color.White else Color(0xFF9A9AA0),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (!userLockedServer) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                pageServerMenuOpen = false
                                                if (partyController?.isPartyGuest == true) {
                                                    Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    switchToServer("auto", lockManual = false)
                                                }
                                            }
                                        )
                                        preInstalledServers.forEach { srv ->
                                            val sel = srv.id == selectedServerId
                                            val isProbing = srv.id in probingServerIds || (sel && isLoadingStream)
                                            val isFound = srv.id in verifiedServerIds || (sel && !isLoadingStream && streamResult?.success == true)
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = srv.label,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (sel) playerTextPrimary else playerTextSecondary
                                                        )
                                                        if (srv.isDirect) {
                                                            when {
                                                                isProbing -> CircularProgressIndicator(
                                                                    modifier = Modifier.size(10.dp),
                                                                    strokeWidth = 1.4.dp,
                                                                    color = Color.White
                                                                )
                                                                isFound -> Box(
                                                                    modifier = Modifier
                                                                        .size(6.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White)
                                                                )
                                                                else -> Box(
                                                                    modifier = Modifier
                                                                        .size(6.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color(0xFF6B6B73))
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    pageServerMenuOpen = false
                                                    if (partyController?.isPartyGuest == true) {
                                                        Toast.makeText(context, "Only the party host can switch servers", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        switchToServer(srv.id)
                                                    }
                                                }
                                            )
                                        }
                                        if (isProbingServers) {
                                            DropdownMenuItem(
                                                enabled = false,
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(13.dp),
                                                            strokeWidth = 1.6.dp,
                                                            color = Color(0xFF9A9AA0)
                                                        )
                                                        Text(
                                                            text = "Searching more servers...",
                                                            fontSize = 12.sp,
                                                            color = Color(0xFF9A9AA0)
                                                        )
                                                    }
                                                },
                                                onClick = {}
                                            )
                                        }
                                    } else {
                                        if (installedExtServers.isEmpty()) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = if (isTv) "No series extensions installed" else "No movie extensions installed",
                                                        color = playerTextMuted,
                                                        fontSize = 12.sp
                                                    )
                                                },
                                                onClick = { pageServerMenuOpen = false }
                                            )
                                        } else {
                                            installedExtServers.forEach { srv ->
                                                val sel = srv.id == selectedServerId
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = srv.label,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (sel) playerTextPrimary else playerTextSecondary
                                                        )
                                                    },
                                                    onClick = {
                                                        pageServerMenuOpen = false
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

                        if (!isLive) {
                            // Download Chip (moved from compact player HUD)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .mochyPress { handleDownloadClick() }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCurrentDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                    contentDescription = "Download",
                                    tint = when {
                                        isCurrentDownloaded -> Color(0xFF4CAF50)
                                        isCurrentDownloading -> Color(0xFFFFB300)
                                        else -> playerTextPrimary
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        isCurrentDownloaded -> "Saved"
                                        isCurrentDownloading -> "${((currentMovieTask?.progress ?: 0f) * 100f).toInt()}%"
                                        else -> "Download"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = playerTextPrimary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .mochyPress { loadDirectStream() }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Live", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                Text("Reload Live", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playerTextPrimary)
                            }
                        }

                        if (!isLive) {
                            // Wrong show? Search Source Chip
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .mochyPress { openManualSearchDialog() }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search source", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                Text("Wrong title?", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playerTextPrimary)
                            }
                        }

                        // Cast Chip (moved from compact player HUD)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(playerSurface)
                                .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                .zenkaiFocus(RoundedCornerShape(20.dp))
                                .mochyPress { showPageCastSheet = true }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = "Cast", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                            Text("Cast", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playerTextPrimary)
                        }
                    }
                }
            }
        }

        val renderEpisodesOrMovieSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (isLive) {
                item(key = "live-stream-card") {
                    val liveFmt = "Live Stream"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = if (useTabletSplitLayout) 16.dp else 22.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF101014))
                            .border(1.dp, Color(0xFF27272F), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444))
                                )
                                Text(
                                    text = "LIVE BROADCAST",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = 0.6.sp
                                )
                            }
                            val liveAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                            Text(
                                text = liveFmt,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = liveAccent
                            )
                        }
                        if (!d?.overview.isNullOrBlank()) {
                            Text(
                                text = d!!.overview,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = playerTextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val liveMirrors = streamResult?.streams.orEmpty()
                        if (liveMirrors.size > 1) {
                            Text(
                                text = "Streams (${liveMirrors.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = playerTextMuted
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                liveMirrors.forEach { opt ->
                                    val isSel = opt.streamUrl == currentStreamUrl
                                    val mirrorAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) mirrorAccent.copy(alpha = 0.16f) else Color(0xFF16161C))
                                            .border(
                                                1.dp,
                                                if (isSel) mirrorAccent else Color(0xFF23232C),
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                selectedQuality = opt.quality
                                                selectedStreamUrl = opt.streamUrl
                                                isAutoQuality = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = opt.quality,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = if (isSel) "Playing" else opt.format.uppercase(Locale.US),
                                            fontSize = 11.sp,
                                            color = if (isSel) Color(0xFFFF6B7A) else playerTextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isMovie) {
                item(key = "movie-section-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = if (useTabletSplitLayout) 18.dp else 28.dp, bottom = 8.dp),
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
                            .padding(top = if (useTabletSplitLayout) 18.dp else 32.dp, bottom = 8.dp),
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
                                        .mochyPress { seasonMenuOpen = true }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(playerSurfaceElevated)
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
                                        .mochyPress { rangeMenuOpen = true }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(playerSurfaceElevated)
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
                            pageEps.chunked(epGridColumns).forEach { rowEps ->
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
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isCurrent) activeBg else playerSurfaceElevated)
                                                .border(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) activeBg else playerBorder, RoundedCornerShape(14.dp))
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
                                    repeat(epGridColumns - rowEps.size) { Spacer(Modifier.weight(1f)) }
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
                            overview = ep.overview.takeIf { it.isNotBlank() },
                            spoilerFree = isSpoilerFree
                        )
                    }
                }
                val nextSeasonObj = if (episodes.isNotEmpty() && currentEpisode >= episodes.size) {
                    validSeasons.firstOrNull { it.seasonNumber == currentSeason + 1 && it.isReleased() }
                } else {
                    null
                }
                if (nextSeasonObj != null) {
                    item(key = "next_season_banner") {
                        PlayerNextSeasonCard(
                            title = nextSeasonObj.name.ifBlank { "Season ${nextSeasonObj.seasonNumber}" },
                            subtitle = "${nextSeasonObj.episodeCount} episodes · Released",
                            coverUrl = d?.posterUrl ?: d?.backdropUrl,
                            buttonLabel = "Play S${nextSeasonObj.seasonNumber}",
                            onClick = {
                                if (partyController?.isPartyGuest == true) {
                                    Toast.makeText(context, "Only the party host can switch seasons", Toast.LENGTH_SHORT).show()
                                } else {
                                    currentSeason = nextSeasonObj.seasonNumber
                                    currentEpisode = 1
                                    selectedEpPage = 0
                                }
                            }
                        )
                    }
                }
            }
        }

        val renderOverviewAndCollectionSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (!isLive) {
                item(key = "comments_section") {
                    Spacer(Modifier.height(18.dp))
                    com.nyyrox.aniverse.ui.components.ZenkaiCommentsSection(
                        targetId = "${type.lowercase()}:$id",
                        targetType = if (isTv) "tv" else "movie",
                        targetTitle = d?.title ?: details?.title,
                        targetPoster = d?.posterUrl ?: details?.poster,
                        currentUserId = (vm?.authState as? com.nyyrox.aniverse.data.supabase.AuthState.LoggedIn)?.userId
                            ?: vm?.supabaseRepo?.getCurrentUserId(),
                        tokenProvider = { vm?.supabaseRepo?.getAuthToken() },
                        onOpenUserProfile = { uidOrHandle -> vm?.openPublicProfile(uidOrHandle) },
                        inlineEmbedded = true
                    )
                }
            }
            if (animeMirror != null && !isLive) {
                item(key = "overview_section") {
                    Spacer(Modifier.height(if (useTabletSplitLayout) 20.dp else 32.dp))
                    PlayerOverview(
                        anime = animeMirror,
                        episode = currentEpisode,
                        episodeName = epName,
                        episodeOverview = currentEpObj?.overview,
                        isMovie = isMovie,
                        maxEpisode = if (isTv) episodes.size else 1,
                        seasonNumber = if (isTv) currentSeason else null,
                        spoilerFree = isSpoilerFree
                    )
                }
            }

            val releasedSeasons = d?.seasons?.filter { it.seasonNumber > 0 && it.isReleased() }.orEmpty()
            if (isTv && releasedSeasons.size > 1) {
                item(key = "seasons_watch_order_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Hairline()
                        Spacer(Modifier.height(6.dp))
                        SectionLabel("WATCH ORDER · SEASONS")
                        releasedSeasons.forEach { s ->
                            val isActiveSeason = s.seasonNumber == currentSeason
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isActiveSeason) playerSurfaceElevated else playerSurface)
                                    .border(
                                        if (isActiveSeason) 1.2.dp else 0.8.dp,
                                        if (isActiveSeason) playerTextPrimary else playerBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (partyController?.isPartyGuest == true) {
                                            Toast.makeText(context, "Only the party host can switch seasons", Toast.LENGTH_SHORT).show()
                                        } else {
                                            currentSeason = s.seasonNumber
                                            currentEpisode = 1
                                            selectedEpPage = 0
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = s.name.ifBlank { "Season ${s.seasonNumber}" },
                                        fontSize = 14.sp,
                                        fontWeight = if (isActiveSeason) FontWeight.Bold else FontWeight.SemiBold,
                                        color = playerTextPrimary
                                    )
                                    Text(
                                        text = "${s.episodeCount} episodes",
                                        fontSize = 12.sp,
                                        color = playerTextMuted
                                    )
                                }
                                Text(
                                    text = if (isActiveSeason) "Playing" else "Play",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActiveSeason) playerTextPrimary else playerTextSecondary
                                )
                            }
                        }
                    }
                }
            }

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
                            SectionLabel(if (collectionList.size > 1) "WATCH ORDER · COLLECTION" else "MORE IN THIS COLLECTION")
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
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(playerSurfaceElevated)
                                            .border(
                                                if (isCurItem) 1.5.dp else 0.8.dp,
                                                if (isCurItem) playerTextPrimary else playerBorder,
                                                RoundedCornerShape(14.dp)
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

        val splitVideoHeight = minOf(
            deviceProfile.widthDp * 0.54f * 9f / 16f,
            deviceProfile.heightDp * 0.54f
        ).dp
        val portraitVideoHeight = minOf(
            deviceProfile.widthDp * 9f / 16f,
            deviceProfile.heightDp * 0.40f
        ).dp
        val phoneVideoHeight = (deviceProfile.widthDp * 9f / 16f).dp
        val nonFullscreenVideoHeight = when {
            useTabletSplitLayout -> splitVideoHeight
            isPortraitTablet -> portraitVideoHeight
            else -> phoneVideoHeight
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isFullscreen) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(if (isDark) Color.Black.copy(alpha = bgAlpha) else Color.White.copy(alpha = bgAlpha))
                    )
                }

                if (!isFullscreen) {
                    if (useTabletSplitLayout) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(playerBg.copy(alpha = bgAlpha))
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                            ) {
                                Spacer(Modifier.height(splitVideoHeight))
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .then(belowDragModifier)
                                        .background(playerBg),
                                    contentPadding = PaddingValues(bottom = 28.dp)
                                ) {
                                    renderHeaderSection()
                                    renderOverviewAndCollectionSection()
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(playerHairline)
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                                    .then(belowDragModifier)
                                    .background(playerBg),
                                contentPadding = PaddingValues(bottom = 32.dp)
                            ) {
                                renderEpisodesOrMovieSection()
                            }
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Spacer(Modifier.height(nonFullscreenVideoHeight))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .then(belowDragModifier)
                                    .background(playerBg)
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 32.dp)
                                ) {
                                    renderHeaderSection()
                                    renderEpisodesOrMovieSection()
                                    renderOverviewAndCollectionSection()
                                }
                            }
                        }
                    }
                }
            }

            // Single unconditional VideoPlayerFrame slot so toggling fullscreen never disposes or reloads the player
            Box(
                modifier = if (isFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                } else {
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(if (useTabletSplitLayout) 0.54f else 1f)
                }
            ) {
                Column(modifier = if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                    Spacer(
                        modifier = if (!isFullscreen) {
                            Modifier.windowInsetsTopHeight(WindowInsets.statusBars)
                        } else {
                            Modifier.height(0.dp)
                        }
                    )
                    key("video_player_slot") {
                        Box(
                            modifier = when {
                                isFullscreen -> Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                                useTabletSplitLayout -> Modifier
                                    .fillMaxWidth()
                                    .height(splitVideoHeight)
                                    .background(Color.Black.copy(alpha = if (progress > 0f) 0f else bgAlpha))
                                isPortraitTablet -> Modifier
                                    .fillMaxWidth()
                                    .height(portraitVideoHeight)
                                    .background(Color.Black.copy(alpha = if (progress > 0f) 0f else bgAlpha))
                                else -> Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            VideoPlayerFrame(
                                when {
                                    isFullscreen -> Modifier.fillMaxSize()
                                    useTabletSplitLayout || isPortraitTablet -> Modifier.fillMaxHeight().aspectRatio(16f / 9f)
                                    else -> Modifier.fillMaxSize()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDownloadOptionsSheet) {
        val fullPoster = DownloadManager.normalizeTmdbImageUrl(details?.poster, isBackdrop = false)
        val fullBackdrop = DownloadManager.normalizeTmdbImageUrl(details?.backdrop ?: details?.poster, isBackdrop = true)
        var downloadServerId by remember(selectedServerId, extLockedServer) {
            mutableStateOf(
                (extLockedServer?.id ?: selectedServerId)
                    .takeIf { MovieRepository.isTmdbDirectServerId(it) }
                    ?: "moviebox"
            )
        }
        val hintHolder = remember {
            object {
                var value: com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint? = null
            }
        }
        val activePlayingUrlForSheet = when {
            streamResult?.server == "Offline Download" -> null
            selectedStreamUrl?.startsWith("http", ignoreCase = true) == true -> selectedStreamUrl
            currentStreamUrl.startsWith("http", ignoreCase = true) -> currentStreamUrl
            else -> null
        }
        val effectiveSheetExtReq = pinnedExtensionReq ?: extReq
        val effectiveSheetExtToken = effectiveSheetExtReq?.token ?: extensionRequestToken
        val activeSheetDetails = pinnedExtDetailState?.details ?: details
        DownloadMovieOptionsSheet(
            movieId = id,
            title = activeSheetDetails?.title ?: "Movie",
            type = type,
            season = downloadTargetSeason,
            episode = downloadTargetEpisode,
            episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
            episodesRange = downloadTargetRange,
            poster = fullPoster,
            backdrop = fullBackdrop,
            overview = activeSheetDetails?.overview,
            year = activeSheetDetails?.year,
            imdbId = activeSheetDetails?.imdbId,
            initialQuality = selectedQuality,
            initialDubId = selectedDub,
            initialServerId = downloadServerId,
            onServerChange = { downloadServerId = it },
            availableDubs = streamResult?.dubs,
            availableStreams = remember(streamResult) {
                (streamResult?.streams.orEmpty() + streamResult?.downloadableFiles.orEmpty())
                    .distinctBy { it.downloadUrl?.takeIf { u -> u.isNotBlank() } ?: it.streamUrl }
                    .ifEmpty { null }
            },
            initialStreamUrl = activePlayingUrlForSheet,
            initialExtensionToken = effectiveSheetExtToken,
            initialPinnedCandidate = pinnedManualCandidate,
            initialPinnedExtensionReq = effectiveSheetExtReq,
            onDismiss = {
                showDownloadOptionsSheet = false
                downloadTargetRange = null
            },
            onSelectionHint = { hintHolder.value = it },
            onStartDownload = { quality, dubId, selectedSubLangs, exportTo ->
                showDownloadOptionsSheet = false
                downloadTargetRange = null
                val targetEpObj = episodes.firstOrNull { it.episodeNumber == downloadTargetEpisode }
                downloadManager.downloadMovie(
                    id = id,
                    title = activeSheetDetails?.title ?: "Movie",
                    poster = fullPoster,
                    backdrop = fullBackdrop,
                    overview = activeSheetDetails?.overview,
                    year = activeSheetDetails?.year,
                    type = type,
                    season = downloadTargetSeason,
                    episode = downloadTargetEpisode,
                    episodeTitle = downloadTargetEpTitle ?: if (isTv) "S$downloadTargetSeason E$downloadTargetEpisode" else null,
                    quality = quality,
                    dubId = dubId,
                    selectedSubtitleLanguages = selectedSubLangs,
                    serverId = downloadServerId,
                    imdbId = activeSheetDetails?.imdbId,
                    exportTo = exportTo,
                    selectionHint = hintHolder.value,
                    episodeStill = targetEpObj?.stillUrl ?: fullBackdrop ?: fullPoster,
                    episodeOverview = targetEpObj?.overview?.takeIf { it.isNotBlank() } ?: activeSheetDetails?.overview,
                    runtime = targetEpObj?.runtime ?: activeSheetDetails?.runtime,
                    seasons = activeSheetDetails?.seasons.orEmpty(),
                    genres = activeSheetDetails?.genres?.map { it.name }.orEmpty(),
                    rating = activeSheetDetails?.rating,
                    status = activeSheetDetails?.status
                )
                Toast.makeText(
                    context,
                    "Download queued: ${downloadTargetEpTitle ?: (activeSheetDetails?.title ?: "Movie")} ($quality)",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onStartBatchDownload = { batchSeason, eps, quality, dubId, selectedSubLangs, exportTo ->
                showDownloadOptionsSheet = false
                downloadTargetRange = null
                val titlesMap = episodes.associate { it.episodeNumber to it.name }
                val stillsMap = episodes.mapNotNull { ep -> ep.stillUrl?.let { ep.episodeNumber to it } }.toMap()
                val overviewsMap = episodes.mapNotNull { ep -> ep.overview.takeIf { it.isNotBlank() }?.let { ep.episodeNumber to it } }.toMap()
                val runtimesMap = episodes.mapNotNull { ep -> ep.runtime?.let { ep.episodeNumber to it } }.toMap()
                downloadManager.downloadMovieEpisodes(
                    id = id,
                    title = activeSheetDetails?.title ?: "Series",
                    poster = fullPoster,
                    backdrop = fullBackdrop,
                    overview = activeSheetDetails?.overview,
                    year = activeSheetDetails?.year,
                    season = batchSeason,
                    episodes = eps,
                    episodeTitles = titlesMap,
                    quality = quality,
                    dubId = dubId,
                    selectedSubtitleLanguages = selectedSubLangs,
                    serverId = downloadServerId,
                    imdbId = activeSheetDetails?.imdbId,
                    exportTo = exportTo,
                    selectionHint = hintHolder.value,
                    episodeStills = stillsMap,
                    episodeOverviews = overviewsMap,
                    episodeRuntimes = runtimesMap,
                    seasons = activeSheetDetails?.seasons.orEmpty(),
                    genres = activeSheetDetails?.genres?.map { it.name }.orEmpty(),
                    rating = activeSheetDetails?.rating,
                    status = activeSheetDetails?.status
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
                        if (latestBuiltinServers.none { it.id.equals(latestSelectedServerId, ignoreCase = true) }) {
                            switchToServer("auto", lockManual = false)
                        }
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

    if (showPageCastSheet) {
        val pageSub = subtitleTracks.firstOrNull()
        val castReq = currentStreamUrl.takeIf { it.isNotBlank() }?.let { rawUrl ->
            com.nyyrox.aniverse.player.CastMediaRequest(
                title = details?.title ?: "Watching",
                episodeTitle = if (isTv) "S$currentSeason · Ep $currentEpisode" else epName,
                posterUrl = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: details?.posterUrl,
                rawStreamUrl = rawUrl,
                headers = activeStream?.headers?.takeIf { it.isNotEmpty() } ?: streamResult?.headers.orEmpty(),
                subtitleUrl = pageSub?.url,
                subtitleLabel = pageSub?.label ?: "Subtitles",
                isHls = activeStream?.format.equals("hls", true) || streamResult?.format.equals("hls", true),
                positionMs = 0L
            )
        }
        com.nyyrox.aniverse.ui.components.CastAndProxySheet(
            onDismiss = { showPageCastSheet = false },
            currentMedia = castReq
        )
    }

    if (showReportBugDialog) {
        val issueOptions = listOf(
            "Not Working",
            "Wrong Show / Not Matched",
            "Broken Audio / Subtitles",
            "Missing Episode"
        )
        var selectedIssue by remember { mutableStateOf(issueOptions.first()) }
        var issueNotes by remember { mutableStateOf("") }
        var includeErrorLogs by remember { mutableStateOf(true) }
        var isSendingReport by remember { mutableStateOf(false) }
        var notLoggedInReport by remember { mutableStateOf<com.nyyrox.aniverse.data.ReportSendResult.NotLoggedIn?>(null) }
        var failedReport by remember { mutableStateOf<com.nyyrox.aniverse.data.ReportSendResult.Failed?>(null) }
        val showTitle = details?.title ?: "Unknown Title"
        val epTag = if (isTv) "S${currentSeason}E${currentEpisode}" else "Movie"
        val srvTag = allServers.firstOrNull { it.id == selectedServerId }?.label ?: selectedServerId

        AlertDialog(
            onDismissRequest = { if (!isSendingReport) showReportBugDialog = false },
            containerColor = playerSurface,
            titleContentColor = playerTextPrimary,
            textContentColor = playerTextSecondary,
            title = {
                Text(
                    text = "Report Issue",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$showTitle ($epTag) · Server: $srvTag",
                        fontSize = 12.sp,
                        color = playerTextMuted
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        issueOptions.forEach { opt ->
                            val isSel = selectedIssue == opt
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) playerSurfaceElevated else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (isSel) playerTextPrimary else playerBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedIssue = opt }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opt,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) playerTextPrimary else playerTextSecondary
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = issueNotes,
                        onValueChange = { issueNotes = it },
                        placeholder = { Text("Optional details (e.g. wrong movie played)", fontSize = 12.sp) },
                        singleLine = false,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = playerTextPrimary,
                            unfocusedTextColor = playerTextPrimary,
                            focusedBorderColor = playerTextPrimary,
                            unfocusedBorderColor = playerBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochyPress { includeErrorLogs = !includeErrorLogs }
                            .clip(RoundedCornerShape(8.dp))
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = includeErrorLogs,
                            onCheckedChange = { includeErrorLogs = it }
                        )
                        Text(
                            text = "Attach compressed runtime & error logs (report.txt)",
                            fontSize = 12.sp,
                            color = playerTextSecondary
                        )
                    }
                    if (notLoggedInReport != null) {
                        Text(
                            text = "Report & logs copied to clipboard. Sign in to send directly to Community #error-reports, or share the compressed report.",
                            fontSize = 12.sp,
                            color = Color(0xFFFBBF24)
                        )
                    } else if (failedReport != null) {
                        Text(
                            text = "Could not upload (${failedReport?.error ?: "network error"}). Report & logs copied to clipboard — you can share the compressed report.",
                            fontSize = 12.sp,
                            color = Color(0xFFF87171)
                        )
                    }
                }
            },
            confirmButton = {
                val activeShareReport = notLoggedInReport?.let { it.reportText to it.compressedZip }
                    ?: failedReport?.let { it.reportText to it.compressedZip }
                if (activeShareReport != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val (reportTxt, zipFile) = activeShareReport
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    if (zipFile != null && zipFile.exists()) {
                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            zipFile
                                        )
                                        setType("application/zip")
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    } else {
                                        setType("text/plain")
                                    }
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "Zenkai Issue Report: $showTitle")
                                    putExtra(android.content.Intent.EXTRA_TEXT, reportTxt.take(4000))
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, "Share Report"))
                            }
                        ) {
                            Text("Share Report", color = playerTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        if (notLoggedInReport != null) {
                            TextButton(
                                onClick = {
                                    showReportBugDialog = false
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(context, com.nyyrox.aniverse.ProfileActivity::class.java)
                                        )
                                    }
                                }
                            ) {
                                Text("Login to Send", color = Color(0xFF60A5FA), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    TextButton(
                        enabled = !isSendingReport,
                        onClick = {
                            val summary = buildString {
                                appendLine("Title: $showTitle")
                                appendLine("TMDB ID: $id ($type)")
                                if (isTv) appendLine("Episode: $epTag")
                                appendLine("Server: $srvTag ($selectedServerId)")
                                appendLine("Issue: $selectedIssue")
                                if (!streamError.isNullOrBlank()) appendLine("Player Error: $streamError")
                                if (issueNotes.isNotBlank()) appendLine("Notes: ${issueNotes.trim()}")
                            }
                            isSendingReport = true
                            scope.launch {
                                val res = com.nyyrox.aniverse.data.CommunityErrorReporter.sendReportWithAttachment(
                                    context = context,
                                    vm = vm,
                                    title = "[$selectedIssue] $showTitle ($epTag)",
                                    summary = summary,
                                    includeLogs = includeErrorLogs,
                                    mediaId = id.toString(),
                                    mediaTitle = showTitle
                                )
                                isSendingReport = false
                                when (res) {
                                    is com.nyyrox.aniverse.data.ReportSendResult.Sent -> {
                                        Toast.makeText(context, "Sent to Community Error Reports", Toast.LENGTH_SHORT).show()
                                        showReportBugDialog = false
                                    }
                                    is com.nyyrox.aniverse.data.ReportSendResult.NotLoggedIn -> {
                                        runCatching {
                                            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            cb.setPrimaryClip(android.content.ClipData.newPlainText("Zenkai Bug Report", res.reportText))
                                        }
                                        notLoggedInReport = res
                                        Toast.makeText(context, "Copied! Login or share report.txt", Toast.LENGTH_SHORT).show()
                                    }
                                    is com.nyyrox.aniverse.data.ReportSendResult.Failed -> {
                                        runCatching {
                                            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            cb.setPrimaryClip(android.content.ClipData.newPlainText("Zenkai Bug Report", res.reportText))
                                        }
                                        failedReport = res
                                        Toast.makeText(context, "Report copied to clipboard", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (isSendingReport) "Sending..." else "Send Report", color = playerTextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportBugDialog = false }) {
                    Text("Cancel", color = playerTextMuted)
                }
            }
        )
    }
}
