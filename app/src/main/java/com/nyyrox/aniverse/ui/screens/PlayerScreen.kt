@file:OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import com.nyyrox.aniverse.player.CineStreamLoader
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.TextStyle

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Visibility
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
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nyyrox.aniverse.data.filler.AnimeFillerInfo
import com.nyyrox.aniverse.data.filler.AnimeFillerRepository
import com.nyyrox.aniverse.ui.components.EpisodeFillerBadge
import com.nyyrox.aniverse.ui.theme.ZenkaiFontFamily
import com.nyyrox.aniverse.ui.theme.LocalThemeSettings
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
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
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nyyrox.aniverse.data.ALL_PROVIDERS
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.DUB_PROVIDERS
import com.nyyrox.aniverse.data.Provider
import com.nyyrox.aniverse.data.SUB_PROVIDERS
import com.nyyrox.aniverse.ui.theme.OttBg
import com.nyyrox.aniverse.ui.theme.OttCardShape
import com.nyyrox.aniverse.ui.components.DownloadAnimeOptionsSheet
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.ui.theme.OttPrimary
import com.nyyrox.aniverse.ui.theme.OttSecondary
import com.nyyrox.aniverse.ui.theme.OttSurface
import com.nyyrox.aniverse.ui.theme.OttSurfaceBorder
import com.nyyrox.aniverse.ui.theme.OttSurfaceElevated
import com.nyyrox.aniverse.ui.theme.OttTextMuted
import com.nyyrox.aniverse.ui.theme.OttTextPrimary
import com.nyyrox.aniverse.ui.theme.OttTextSecondary
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.nyyrox.aniverse.data.download.DownloadStatus
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@androidx.compose.runtime.NonRestartableComposable
@Composable
fun PlayerScreen(
    vm: MainViewModel,
    animeId: Int,
    initialEpisode: Int,
    initialProviderId: String?,
    onBack: () -> Unit,
    onPlayAnime: (Int, Int) -> Unit = { _, _ -> },
    liquidGlass: Boolean = true, // wire to your settings toggle; false = flat AMOLED cards
    partyRoomId: String? = null,
    hostPartyOnStart: Boolean = false
) {
    val context = LocalContext.current
    val c = LocalAppColors.current
    val isDark = LocalIsDark.current

    // Mini player: hide it while this screen is open; drop a parked player that isn't this episode
    DisposableEffect(Unit) {
        com.nyyrox.aniverse.player.MiniPlayerManager.fullScreenOpen = true
        com.nyyrox.aniverse.player.MiniPlayerManager.parked?.let {
            if (it.routeAnimeId != animeId || it.episode != initialEpisode) {
                com.nyyrox.aniverse.player.MiniPlayerManager.release(context)
            }
        }
        onDispose { com.nyyrox.aniverse.player.MiniPlayerManager.fullScreenOpen = false }
    }

    DisposableEffect(Unit) {
        vm.setActivityMode(com.nyyrox.aniverse.data.CurrentActivityMode.WATCHING_ANIME)
        onDispose {
            vm.setActivityMode(com.nyyrox.aniverse.data.CurrentActivityMode.EXPLORING_APP)
            vm.updateCurrentActivity(null, null, null)
            vm.syncTimeSpentAndReadingToCloud()
        }
    }

    LaunchedEffect(animeId) {
        if (vm.selected?.id != animeId) {
            vm.loadAnimeForPlayer(animeId)
        }
    }

    val downloadedEpForFallback = remember(animeId, initialEpisode) {
        vm.getDownloadedAnimeEpisode(animeId, initialEpisode)
    }
    val downloadedEpisodesForAnime = remember(animeId) {
        vm.downloadManager.getDownloadedEpisodesForAnime(animeId)
    }
    val offlineAnimeDetails = remember(animeId) {
        vm.downloadManager.getOfflineAnimeDetails(animeId)
    }
    val anime = vm.selected?.takeIf { it.id == animeId } ?: offlineAnimeDetails ?: downloadedEpForFallback?.let { ep ->
        val maxDownloadedEp = downloadedEpisodesForAnime.maxOfOrNull { it.episode } ?: ep.episode
        Anime(
            id = ep.animeId,
            title = ep.animeTitle.ifBlank { "Anime #$animeId" },
            cover = ep.animeCover,
            banner = ep.animeCover,
            episodes = maxDownloadedEp,
            status = "FINISHED",
            format = "TV"
        )
    } ?: if (animeId > 0) {
        Anime(
            id = animeId,
            title = "Anime #$animeId",
            cover = "",
            banner = null,
            episodes = maxOf(initialEpisode, 12),
            status = "RELEASING",
            format = "TV"
        )
    } else null

    if (anime == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .background(c.bg),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 14.dp, top = 8.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(c.surfaceElevated)
            ) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = c.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (vm.detailError != null || animeId <= 0) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Missing AniList ID",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Please check if the requested show is missing an AniList ID on the server. If we made a mistake, please contact us in the Community tab for fixes!",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = OttPillShape
                    ) {
                        Text("Go Back", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                CircularProgressIndicator(color = c.accent)
            }
        }
        return
    }

    val maxEpisode = maxOf(anime.episodes ?: 1, anime.nextEpisode ?: 1)
    var currentEpisode by remember(animeId, initialEpisode) { mutableIntStateOf(initialEpisode) }

    var fillerInfo by remember(anime.id) {
        mutableStateOf(AnimeFillerRepository.getCachedFillerInfo(anime.id) ?: AnimeFillerInfo(anime.id))
    }
    LaunchedEffect(anime.id, anime.title) {
        fillerInfo = AnimeFillerRepository.getFillerInfo(anime.id, anime.title, anime.romajiTitle)
    }

    LaunchedEffect(anime.title, currentEpisode) {
        val title = anime.title ?: "Anime"
        vm.updateCurrentActivity(
            activity = "Watching $title Ep. $currentEpisode",
            activityType = "ANIME",
            targetId = anime.id.toString()
        )
    }
    val storageManager = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var isAutoServer by remember(anime.id) { mutableStateOf(storageManager.isAutoServerEnabled()) }
    var isAcdnMapped by remember(anime.id) {
        mutableStateOf(com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(anime.id))
    }
    LaunchedEffect(anime.id) {
        if (anime.id > 0) {
            val mapped = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.ensureMapped(anime.id)
            if (mapped) {
                isAcdnMapped = true
            }
        }
    }
    val isInitialPartySession = !partyRoomId.isNullOrBlank() || hostPartyOnStart
    var partyController by remember { mutableStateOf<com.nyyrox.aniverse.party.WatchPartyController?>(null) }
    var isPartyBusy by remember { mutableStateOf(false) }
    var showPartySheet by remember { mutableStateOf(false) }
    var showShareMomentDialog by remember { mutableStateOf(false) }
    var activeExoPlayer by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var latestPlayerPosMs by remember(anime.id) { mutableStateOf(0L) }
    var latestPlayerDurMs by remember(anime.id) { mutableStateOf(1440_000L) }
    var partyPinnedServerKey by remember(anime.id) { mutableStateOf<String?>(null) }
    val initialIsDub = remember(anime.id) {
        val prefs = context.getSharedPreferences("playback_settings", android.content.Context.MODE_PRIVATE)
        prefs.getString("default_audio", "sub")?.contains("dub", ignoreCase = true) == true
    }
    var isDubSelected by remember(anime.id) { mutableStateOf(initialIsDub) }
    var currentServerType by remember(anime.id) { mutableStateOf<com.nyyrox.aniverse.data.extractor.ServerType?>(null) }
    var currentProvider by remember(anime.id) {
        val savedId = initialProviderId?.takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) }
            ?: if (!isAutoServer) storageManager.getPreferredServerId() else null
        val extMatch = if (!isInitialPartySession) {
            savedId?.let { idVal ->
                com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(idVal)?.let { ext ->
                    com.nyyrox.aniverse.data.Provider(ext.serverId, ext.name, ext.sourceUrl.ifBlank { ext.manifestUrl }, ext.kind.badge, isDirectStream = true, isMultiAudio = true)
                }
            }
        } else null
        val tmdbMatch = if (!isInitialPartySession) {
            com.nyyrox.aniverse.data.movie.MovieRepository.ANIME_TMDB_DIRECT_SERVERS
                .firstOrNull { it.first.equals(savedId, ignoreCase = true) }
                ?.let { (idKey, label) ->
                    com.nyyrox.aniverse.data.Provider(idKey, label, "https://zenkaii.pages.dev", "IMDb", isDirectStream = true, isMultiAudio = true)
                }
        } else null
        val directMatch = savedId?.let { idVal ->
            ALL_PROVIDERS.firstOrNull { it.id == idVal }
        }
        mutableStateOf(
            extMatch ?: tmdbMatch ?: directMatch ?: if (isAcdnMapped) {
                com.nyyrox.aniverse.data.Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
            } else {
                com.nyyrox.aniverse.data.Provider(if (initialIsDub) "flixcloud-dub" else "flixcloud-sub", "FlixCloud", "https://reanime.to", "HD", isDirectStream = true)
            }
        )
    }

    var directStreamResult by remember(anime.id) {
        mutableStateOf<com.nyyrox.aniverse.data.extractor.DirectStreamResult?>(null)
    }
    var isDirectStreamLoading by remember(anime.id) {
        mutableStateOf(!partyRoomId.isNullOrBlank())
    }
    var directStreamFailed by remember(anime.id) {
        mutableStateOf(false)
    }
    var loadingTargetServerKey by remember(anime.id) { mutableStateOf<String?>(null) }
    var lastLoadedEpDubKey by remember(anime.id) { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var streamReloadNonce by remember { mutableIntStateOf(0) }
    var activeDirectJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var activeDirectSeq by remember { mutableIntStateOf(0) }
    var manualSelectedServer by remember(anime.id) {
        mutableStateOf<com.nyyrox.aniverse.data.extractor.StreamServerOption?>(null)
    }

    var selectedSourceMode by remember { mutableStateOf("DIRECT") }
    val selectedCategory = if (isDubSelected) "DUB" else "SUB"
    var isServerDropdownExpanded by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var sniffedStreamUrl by remember(anime.id) { mutableStateOf<String?>(null) }
    var sniffedStreamHeaders by remember(anime.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var sniffedStreamSubs by remember(anime.id) { mutableStateOf<List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>>(emptyList()) }
    var playInZenkaiPlayer by remember(anime.id) { mutableStateOf(false) }
    var isSniffingStream by remember(anime.id) { mutableStateOf(false) }

    var availableDirectServers by remember(anime.id, currentEpisode, isDubSelected) {
        mutableStateOf(
            com.nyyrox.aniverse.data.extractor.DirectStreamResolver.getDefaultDirectProviders(if (isDubSelected) "dub" else "sub", anime.id)
        )
    }


    // Dynamically track episode audio availability (SUB vs DUB)
    var audioAvailability by remember(anime.id, currentEpisode) {
        val cached = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.getCachedAudioAvailability(anime.id, currentEpisode)
        mutableStateOf(
            cached ?: com.nyyrox.aniverse.data.extractor.EpisodeAudioAvailability(
                hasSub = true,
                hasDub = isAcdnMapped || true,
                hasAcdn = isAcdnMapped
            )
        )
    }

    // Resolve TMDB + IMDb ID for TMDB-based embed and IMDb direct providers
    var tmdbIdState by remember(anime.id) { mutableStateOf<Int?>(null) }
    var tmdbTypeState by remember(anime.id) { mutableStateOf<String?>(null) }
    var isResolvingTmdbId by remember(anime.id) { mutableStateOf(false) }
    var animeTmdbTarget by remember(anime.id) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.MovieRepository.AnimeTmdbTarget?>(null)
    }
    var tmdbMovieResult by remember(anime.id) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.MovieStreamResult?>(null)
    }
    var selectedTmdbQuality by remember(anime.id) { mutableStateOf<String?>(null) }
    var selectedTmdbStreamUrl by remember(anime.id) { mutableStateOf<String?>(null) }
    var isAutoTmdbQuality by remember(anime.id) { mutableStateOf(true) }
    var selectedTmdbDub by remember(anime.id) { mutableStateOf<String?>(null) }
    var failedTmdbUrls by remember(anime.id, currentEpisode, currentProvider.id) { mutableStateOf<Set<String>>(emptySet()) }
    var pinnedAnimeCandidate by remember(anime.id, currentProvider.id) {
        mutableStateOf<com.nyyrox.aniverse.data.movie.MovieManualCandidate?>(null)
    }

    fun applyTmdbMovieResult(
        serverKey: String,
        serverLabel: String,
        res: com.nyyrox.aniverse.data.movie.MovieStreamResult,
        preferredQual: String? = selectedTmdbQuality,
        preferredStreamUrl: String? = selectedTmdbStreamUrl
    ) {
        val streams = res.streams
        val picked = (if (!preferredStreamUrl.isNullOrBlank()) streams.find { it.streamUrl == preferredStreamUrl } else null)
            ?: (if (preferredQual != null) streams.find { it.quality.equals(preferredQual, ignoreCase = true) } else null)
            ?: com.nyyrox.aniverse.data.movie.pickOptimalAutoStream(streams)
            ?: streams.firstOrNull()
        val chosenUrl = picked?.streamUrl?.ifBlank { res.streamUrl } ?: res.streamUrl
        val chosenHeaders = picked?.headers?.takeIf { it.isNotEmpty() } ?: res.headers
        val rawSubs = res.subtitles.map { s ->
            val src = s.source?.takeIf { it.isNotBlank() } ?: serverLabel
            com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                id = s.id,
                url = s.url,
                language = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.normalizeLanguage(s.language),
                label = s.label,
                isDefault = s.language.equals("English", ignoreCase = true) && !src.equals("OpenSubtitles", ignoreCase = true),
                source = src
            )
        }
        val subs = rawSubs.filter { !it.source.equals("OpenSubtitles", ignoreCase = true) } +
            rawSubs.filter { it.source.equals("OpenSubtitles", ignoreCase = true) }
        val prov = com.nyyrox.aniverse.data.Provider(
            serverKey,
            serverLabel,
            "https://zenkaii.pages.dev",
            "IMDb",
            isDirectStream = true,
            isMultiAudio = true
        )
        currentServerType = null
        currentProvider = prov
        tmdbMovieResult = res
        directStreamResult = com.nyyrox.aniverse.data.extractor.DirectStreamResult(
            serverId = serverKey,
            serverName = serverLabel,
            streamUrl = chosenUrl,
            isHls = chosenUrl.contains(".m3u8", ignoreCase = true) || (picked?.format == "hls"),
            audio = if (isDubSelected) "dub" else "sub",
            headers = chosenHeaders,
            subtitles = subs,
            isDirect = true
        )
        directStreamFailed = false
    }

    suspend fun loadTmdbDirectServer(serverKey: String, serverLabel: String, dubOverride: String? = selectedTmdbDub): Boolean {
        val searchTitle = anime.displayTitle.ifBlank { anime.title }
        val installedExt = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(serverKey)
        val target = animeTmdbTarget ?: com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
            anilistId = anime.id,
            episode = currentEpisode,
            title = searchTitle,
            year = anime.seasonYear,
            format = anime.format
        )?.also {
            animeTmdbTarget = it
            if (tmdbIdState == null && it.tmdbId > 0) {
                tmdbIdState = it.tmdbId
                tmdbTypeState = it.tmdbType
            }
        }
        if (target == null && installedExt == null) return false

        val isAnimeMovie = target?.tmdbType.equals("movie", ignoreCase = true) ||
            anime.format.equals("MOVIE", ignoreCase = true)
        val matchingPinnedCand = pinnedAnimeCandidate?.takeIf {
            it.sourceServerId.equals(serverKey, ignoreCase = true)
        }
        val res = if (matchingPinnedCand != null) {
            com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                candidate = matchingPinnedCand,
                fallbackTmdbId = target?.tmdbId ?: 0,
                fallbackType = when {
                    isAnimeMovie -> "movie"
                    installedExt != null -> "anime"
                    else -> target?.tmdbType ?: "tv"
                },
                season = target?.season ?: 1,
                episode = target?.episode ?: currentEpisode,
                dubId = dubOverride,
                fallbackImdbId = target?.imdbId,
                serverId = serverKey
            )
        } else {
            com.nyyrox.aniverse.data.movie.MovieRepository.fetchMovieStream(
                id = target?.tmdbId ?: 0,
                type = when {
                    isAnimeMovie -> "movie"
                    installedExt != null -> "anime"
                    else -> target?.tmdbType ?: "tv"
                },
                season = target?.season ?: 1,
                episode = target?.episode ?: currentEpisode,
                animeEpisode = currentEpisode,
                title = searchTitle,
                year = anime.seasonYear?.toString(),
                dubId = dubOverride,
                imdbId = target?.imdbId,
                serverId = serverKey,
                anilistId = anime.id,
                malId = anime.idMal,
                audio = if (isDubSelected) "dub" else "sub"
            )
        }
        return if (res.success && res.streamUrl.isNotBlank()) {
            applyTmdbMovieResult(serverKey, serverLabel, res)
            true
        } else {
            tmdbMovieResult = null
            false
        }
    }

    var showPageCastSheet by remember { mutableStateOf(false) }
    var showAnimeManualSearchDialog by remember { mutableStateOf(false) }
    var animeManualQuery by remember(anime.id) { mutableStateOf("") }
    var isSearchingAnimeManual by remember { mutableStateOf(false) }
    var animeManualCandidates by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>>(emptyList()) }
    var animeManualError by remember { mutableStateOf<String?>(null) }

    val canSearchCurrentAnimeSource = remember(currentProvider.id) {
        com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(currentProvider.id) != null ||
            com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(currentProvider.id)
    }

    suspend fun searchCurrentAnimeSource(rawQuery: String): List<com.nyyrox.aniverse.data.movie.MovieManualCandidate> {
        val q = rawQuery.trim()
        if (q.length < 2) return emptyList()
        val mediaType = if (anime.format?.equals("MOVIE", ignoreCase = true) == true) "movie" else "tv"
        return runCatching {
            com.nyyrox.aniverse.data.movie.MovieRepository.searchManualCandidates(
                serverId = currentProvider.id,
                query = q,
                type = mediaType
            )
        }.getOrDefault(emptyList())
    }

    fun pickAnimeManualCandidate(cand: com.nyyrox.aniverse.data.movie.MovieManualCandidate) {
        showAnimeManualSearchDialog = false
        val srvId = currentProvider.id
        val srvLabel = currentProvider.name
        pinnedAnimeCandidate = cand.copy(sourceServerId = cand.sourceServerId.ifBlank { srvId })
        isDirectStreamLoading = true
        directStreamFailed = false
        selectedTmdbStreamUrl = null
        selectedTmdbQuality = null
        isAutoTmdbQuality = true
        coroutineScope.launch {
            try {
                val res = com.nyyrox.aniverse.data.movie.MovieRepository.resolveManualCandidate(
                    candidate = cand,
                    fallbackTmdbId = animeTmdbTarget?.tmdbId ?: tmdbIdState ?: 0,
                    fallbackType = if (anime.format?.equals("MOVIE", ignoreCase = true) == true) "movie" else "tv",
                    season = animeTmdbTarget?.season ?: 1,
                    episode = animeTmdbTarget?.episode ?: currentEpisode,
                    dubId = selectedTmdbDub,
                    fallbackImdbId = animeTmdbTarget?.imdbId,
                    serverId = srvId
                )
                if (res.success && res.streamUrl.isNotBlank()) {
                    applyTmdbMovieResult(srvId, srvLabel, res)
                } else {
                    directStreamFailed = true
                    android.widget.Toast.makeText(
                        context,
                        res.error ?: "No playable links for \"${cand.title}\"",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                directStreamFailed = true
            } finally {
                isDirectStreamLoading = false
            }
        }
    }

    LaunchedEffect(anime.id, currentEpisode) {
        isResolvingTmdbId = true
        try {
            val target = com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(
                anilistId = anime.id,
                episode = currentEpisode,
                title = anime.title,
                year = anime.seasonYear,
                format = anime.format
            )
            if (target != null) {
                animeTmdbTarget = target
                if (target.tmdbId > 0) {
                    tmdbIdState = target.tmdbId
                    tmdbTypeState = target.tmdbType
                }
            }
        } catch (_: Exception) {}
        isResolvingTmdbId = false
    }

    LaunchedEffect(anime.id, currentEpisode, isDubSelected, streamReloadNonce) {
        try {
            val serversMap = com.nyyrox.aniverse.data.extractor.ZenkaiBackendResolver.getAvailableServers(
                anilistId = anime.id,
                episode = currentEpisode,
                animeTitle = anime.title
            )
            if (serversMap.isNotEmpty()) {
                val hasDub = serversMap.values.any { it.dub }
                val hasSub = serversMap.values.any { it.sub }
                val hasAcdn = serversMap["acdn"]?.let { it.sub || it.dub || it.multi } == true

                audioAvailability = com.nyyrox.aniverse.data.extractor.EpisodeAudioAvailability(
                    hasSub = hasSub,
                    hasDub = hasDub,
                    hasAcdn = hasAcdn
                )

                val audioKey = if (isDubSelected) "dub" else "sub"
                val valid = serversMap.filter { (_, info) ->
                    if (isDubSelected) info.dub else info.sub
                }.keys

                val filtered = valid.mapNotNull { key ->
                    com.nyyrox.aniverse.data.extractor.DirectStreamResolver.createProviderForDirectKey(
                        key = key,
                        audio = audioKey,
                        anilistId = anime.id
                    )
                }
                if (filtered.isNotEmpty()) {
                    availableDirectServers = filtered
                }
            } else {
                val avail = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.checkEpisodeAudioAvailability(
                    anilistId = anime.id,
                    episode = currentEpisode,
                    animeTitle = anime.title
                )
                audioAvailability = avail
            }

            if (partyController?.isPartyGuest != true && !audioAvailability.hasDub && isDubSelected) {
                isDubSelected = false
                android.widget.Toast.makeText(
                    context,
                    "Dub is not available for Episode $currentEpisode. Switched to Sub.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        } catch (_: Exception) {}
    }

    fun switchToNextServer() {
        val nextServer = when (currentServerType) {
            com.nyyrox.aniverse.data.extractor.ServerType.ACDN -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
            com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD -> com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM
            com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM -> com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
            com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY -> if (isAcdnMapped) com.nyyrox.aniverse.data.extractor.ServerType.ACDN else com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
            null -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
        }
        coroutineScope.launch {
            try {
                val priorityRes = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                    anilistId = anime.id,
                    episode = currentEpisode,
                    isDub = isDubSelected,
                    animeTitle = anime.title,
                    preferredServer = nextServer
                )
                if (priorityRes != null) {
                    currentServerType = priorityRes.serverType
                    currentProvider = priorityRes.provider
                    directStreamResult = priorityRes.result
                }
            } catch (_: Exception) {}
        }
    }

    val season = remember(anime.id, anime.title) { com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(anime.title, anime.romajiTitle) }

    // Fetch direct captions and OpenSubtitles from SubtitleRepository in background
    var externalSubtitles by remember { mutableStateOf<List<com.nyyrox.aniverse.data.subtitles.SubtitleTrack>>(emptyList()) }
    val isCurrentDub = currentProvider.isDub || selectedCategory == "DUB"
    LaunchedEffect(anime.id, currentEpisode, isCurrentDub, currentProvider.name) {
        externalSubtitles = emptyList()
        try {
            val isMovie = anime.format?.equals("MOVIE", ignoreCase = true) == true
            val audioMode = if (isCurrentDub) "dub" else "sub"
            val subs = com.nyyrox.aniverse.data.subtitles.SubtitleRepository.fetchAllSubtitles(
                anilistId = anime.id,
                title = anime.title,
                episode = currentEpisode,
                season = season,
                isMovie = isMovie,
                audio = audioMode,
                activeServerName = currentProvider.name,
                romajiTitle = anime.romajiTitle
            )
            externalSubtitles = subs
        } catch (_: Exception) {}
    }
    var showDownloadOptionsSheet by remember { mutableStateOf(false) }
    var targetDownloadEpisode by remember { mutableIntStateOf(1) }
    var targetDownloadTitle by remember { mutableStateOf<String?>(null) }
    var targetDownloadRange by remember { mutableStateOf<IntRange?>(null) }

    var tmdbEpisodes by remember(anime.id) { mutableStateOf<Map<Int, com.nyyrox.aniverse.data.tmdb.TmdbEpisodeStill>>(emptyMap()) }
    LaunchedEffect(anime.id, anime.title, season) {
        val eps = com.nyyrox.aniverse.data.tmdb.TmdbRepository.fetchEpisodesMapped(
            anilistId = anime.id,
            title = anime.title,
            romajiTitle = anime.romajiTitle,
            season = season,
            totalEpisodes = anime.episodes ?: anime.nextEpisode,
            format = anime.format
        )
        if (eps.isNotEmpty()) {
            tmdbEpisodes = eps
            val currentStill = eps[currentEpisode]?.stillUrl
            if (!currentStill.isNullOrBlank()) {
                vm.updateHistoryEpisodeStill(anime.id, currentEpisode, currentStill)
            }
        }
    }

    // Build / cache AnimeSalt relationship once on player initialization (AniList episode-order authority)
    var animeSaltRel by remember(anime.id) {
        mutableStateOf<com.nyyrox.aniverse.data.animesalt.AnimeSaltSeriesRelationship?>(null)
    }
    // true once the lookup coroutine has finished (whether it found a mapping or not)
    var animeSaltRelChecked by remember(anime.id) { mutableStateOf(false) }
    LaunchedEffect(anime.id) {
        animeSaltRelChecked = false
        if (!isAcdnMapped) {
            com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.ensureMapped(anime.id)
            isAcdnMapped = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(anime.id)
        }
        animeSaltRel = com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.getOrBuildRelationship(
            anilistId = anime.id,
            title = anime.title,
            romajiTitle = anime.romajiTitle,
            tmdbTitle = null,
            format = anime.format,
            totalEpisodes = maxEpisode
        )
        isAcdnMapped = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(anime.id)
        animeSaltRelChecked = true
    }

    // No mapping in anime-mapping.json — show "Unavailable" instead of a spinner
    val animeSaltNoMapping = (!isAcdnMapped || (animeSaltRelChecked && animeSaltRel == null)) &&
            (currentProvider.id.startsWith("animesalt") || currentProvider.id.contains("acdn"))

    val currentAnimeSaltSlug = remember(animeSaltRel, currentEpisode) {
        com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.resolveSlug(
            relationship = animeSaltRel,
            title = anime.title,
            romajiTitle = anime.romajiTitle,
            format = anime.format,
            episode = currentEpisode,
            anilistId = anime.id
        )
    }

    var animeSaltStreamUrl by remember(currentProvider.id, currentEpisode) { mutableStateOf<String?>(null) }
    var animeSaltStreamResolved by remember(currentProvider.id, currentEpisode) { mutableStateOf(false) }

    LaunchedEffect(currentProvider.id, currentEpisode, animeSaltRel) {
        if (currentProvider.id.startsWith("animesalt") && !currentProvider.isDirectStream) {
            animeSaltStreamUrl = null
            animeSaltStreamResolved = false
            val isAbyssServer = currentProvider.id.contains("dub", ignoreCase = true) || currentProvider.id.contains("abyss", ignoreCase = true)
            val resUrl = com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.resolveEpisodeStreamUrl(
                relationship = animeSaltRel,
                title = anime.title,
                romajiTitle = anime.romajiTitle,
                format = anime.format,
                episode = currentEpisode,
                isAbyss = isAbyssServer,
                anilistId = anime.id
            )
            animeSaltStreamUrl = resUrl
            animeSaltStreamResolved = true
        } else {
            animeSaltStreamResolved = false
        }
    }



    var activeInternalAudioTrack by remember(anime.id, currentEpisode) {
        mutableStateOf<com.nyyrox.aniverse.party.AudioTrackRef?>(null)
    }
    var hasMultiAudioInPlayer by remember(anime.id, currentEpisode) { mutableStateOf(false) }

    fun resolveServerTypeForKey(canon: String): com.nyyrox.aniverse.data.extractor.ServerType? = when {
        canon.contains("acdn") || canon.contains("salt") -> com.nyyrox.aniverse.data.extractor.ServerType.ACDN
        canon.contains("flixcloud") || canon.contains("reanime") || canon == "hd-1" -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
        canon.contains("vidstream") || canon == "hd-3" -> com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM
        canon.contains("megaplay") || canon.contains("anikoto") || canon == "hd-2" -> com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
        else -> null
    }

    fun buildAnimeServerOptions(inParty: Boolean): List<com.nyyrox.aniverse.data.extractor.StreamServerOption> {
        val list = mutableListOf<com.nyyrox.aniverse.data.extractor.StreamServerOption>()
        // In WatchTogether, show ONLY pre-installed anime servers (ACDN, FlixCloud, Vidstream, MegaPlay).
        // Installed extensions & external TMDB movie scrapers are excluded so guests stay in sync cleanly.
        if (!inParty) {
            com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getInstalledMovieProviders(mediaType = "anime").forEach { ext ->
                val curUrl = if (currentProvider.id.equals(ext.serverId, ignoreCase = true)) {
                    directStreamResult?.streamUrl.orEmpty()
                } else ""
                list.add(
                    com.nyyrox.aniverse.data.extractor.StreamServerOption(
                        serverId = ext.serverId,
                        serverName = ext.name,
                        streamUrl = curUrl,
                        isHls = true
                    )
                )
            }
        }
        val hasAcdnStream = (isAcdnMapped || audioAvailability.hasAcdn || directStreamResult?.serverName.equals("ACDN", ignoreCase = true)) &&
            com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled("acdn")
        if (hasAcdnStream) {
            val acdnUrl = if (directStreamResult?.serverName.equals("ACDN", ignoreCase = true)) {
                directStreamResult?.streamUrl.orEmpty()
            } else ""
            list.add(
                com.nyyrox.aniverse.data.extractor.StreamServerOption(
                    serverId = "animesalt-direct-dub",
                    serverName = "ACDN",
                    streamUrl = acdnUrl,
                    isHls = true
                )
            )
        }
        val fromDirect = directStreamResult?.availableServers.orEmpty()
        for (prov in availableDirectServers) {
            if (prov.name.equals("ACDN", ignoreCase = true)) continue
            val canonKey = com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(prov.id)
            if (canonKey.isNotBlank() && !com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabled(canonKey)) continue
            val matchingDirect = fromDirect.find { it.serverId == prov.id || it.serverName.equals(prov.name, ignoreCase = true) }
            val sUrl = if (directStreamResult?.serverName.equals(prov.name, ignoreCase = true)) {
                directStreamResult?.streamUrl.orEmpty()
            } else {
                matchingDirect?.streamUrl.orEmpty()
            }
            list.add(
                com.nyyrox.aniverse.data.extractor.StreamServerOption(
                    serverId = prov.id,
                    serverName = prov.name,
                    streamUrl = sUrl,
                    isHls = prov.isDirectStream,
                    headers = matchingDirect?.headers.orEmpty()
                )
            )
        }
        return list
    }

    fun activeCanonicalServerKey(): String {
        if (isDirectStreamLoading && !loadingTargetServerKey.isNullOrBlank()) {
            return com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(loadingTargetServerKey)
        }
        val loadedKey = directStreamResult?.serverId?.takeIf { it.isNotBlank() }
            ?: directStreamResult?.serverName?.takeIf { it.isNotBlank() }
            ?: currentServerType?.name?.lowercase()
            ?: currentProvider.id
        return com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(loadedKey)
    }

    val downloadedAnimeList by vm.downloadManager.downloadedAnime.collectAsState()
    val activeAnimeTasks by vm.downloadManager.animeTasks.collectAsState()
    val isCurrentEpDownloaded = remember(anime.id, currentEpisode, downloadedAnimeList) {
        vm.isAnimeEpisodeDownloaded(anime.id, currentEpisode)
    }
    val downloadedEpInfo = remember(anime.id, currentEpisode, downloadedAnimeList) {
        if (isCurrentEpDownloaded) vm.getDownloadedAnimeEpisode(anime.id, currentEpisode) else null
    }
    val isCurrentEpDownloading = remember(anime.id, currentEpisode, activeAnimeTasks) {
        activeAnimeTasks.containsKey("${anime.id}:$currentEpisode")
    }
    val failedTaskForCurrentAnime = remember(activeAnimeTasks, anime.id) {
        activeAnimeTasks.values.firstOrNull { it.animeId == anime.id && it.status == com.nyyrox.aniverse.data.download.DownloadStatus.FAILED }
    }
    var playOfflineMode by remember(anime.id, currentEpisode, isCurrentEpDownloaded) {
        mutableStateOf(isCurrentEpDownloaded)
    }
    val isPlayingOffline = isCurrentEpDownloaded && playOfflineMode && downloadedEpInfo != null

    suspend fun tryFallbackToBuiltinAnimeServer(failedLabel: String, targetDub: Boolean, targetEpisode: Int = currentEpisode): Boolean {
        if (partyController?.isPartyGuest == true) return false
        val fallback = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
            anilistId = anime.id,
            episode = targetEpisode,
            isDub = targetDub,
            animeTitle = anime.title,
            preferredServer = null
        ) ?: return false
        currentServerType = fallback.serverType
        currentProvider = fallback.provider
        tmdbMovieResult = null
        directStreamResult = fallback.result
        directStreamFailed = false
        android.widget.Toast.makeText(
            context,
            "$failedLabel unavailable — playing via ${fallback.provider.name}",
            android.widget.Toast.LENGTH_SHORT
        ).show()
        return true
    }

    fun loadUnifiedDirectStream(
        requestedServerKey: String? = null,
        targetDub: Boolean = isDubSelected,
        tmdbDubOverride: String? = selectedTmdbDub,
        strictServer: Boolean = false,
        targetEpisode: Int = currentEpisode,
    ) {
        activeDirectJob?.cancel()
        val reqSeq = ++activeDirectSeq
        val inPartySession = partyController != null || isInitialPartySession
        val epDubChanged = lastLoadedEpDubKey != (targetEpisode to targetDub)
        if (epDubChanged || requestedServerKey != null) {
            directStreamResult = null
            manualSelectedServer = null
            sniffedStreamUrl = null
            playInZenkaiPlayer = false
        }
        if (epDubChanged) {
            tmdbMovieResult = null
            selectedTmdbQuality = null
            selectedTmdbStreamUrl = null
            isAutoTmdbQuality = true
            selectedTmdbDub = null
            lastLoadedEpDubKey = targetEpisode to targetDub
        }
        isDirectStreamLoading = true
        directStreamFailed = false

        val autoServer = if (strictServer || requestedServerKey != null) false else storageManager.isAutoServerEnabled()
        val rawExplicitKey = requestedServerKey?.let { com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(it) }
            ?.takeIf { it.isNotBlank() }
            ?: partyPinnedServerKey?.takeIf { partyController?.isHost == false }
            ?: if (!autoServer && !inPartySession) {
                val saved = storageManager.getPreferredServerId()
                val fallback = currentServerType?.name?.lowercase() ?: currentProvider.id
                com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(saved ?: fallback)
            } else if (!autoServer) {
                val fallback = currentServerType?.name?.lowercase() ?: currentProvider.id
                com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(fallback)
                    .takeIf { resolveServerTypeForKey(it) != null }
            } else null

        val explicitKey = if (inPartySession && rawExplicitKey != null && resolveServerTypeForKey(rawExplicitKey) == null) {
            // Unrecognized/non-preinstalled server in WatchTogether -> let Guest fall back to built-in priority
            null
        } else {
            rawExplicitKey
        }
        loadingTargetServerKey = explicitKey

        activeDirectJob = coroutineScope.launch {
            try {
                if (!inPartySession && explicitKey != null && com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(explicitKey)) {
                    val srvKey = explicitKey.lowercase()
                    val srvLabel = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.findInstalledByServerId(srvKey)?.name
                        ?: com.nyyrox.aniverse.data.movie.MovieRepository.ANIME_TMDB_DIRECT_SERVERS
                            .firstOrNull { it.first.equals(srvKey, ignoreCase = true) }?.second
                        ?: srvKey
                    currentServerType = null
                    currentProvider = com.nyyrox.aniverse.data.Provider(
                        srvKey, srvLabel, "https://zenkaii.pages.dev", "IMDb", isDirectStream = true, isMultiAudio = true
                    )
                    directStreamResult = null
                    val ok = loadTmdbDirectServer(srvKey, srvLabel, tmdbDubOverride)
                    if (reqSeq != activeDirectSeq) return@launch
                    if (!ok && !tryFallbackToBuiltinAnimeServer(srvLabel, targetDub, targetEpisode)) {
                        if (reqSeq != activeDirectSeq) return@launch
                        directStreamResult = null
                        directStreamFailed = true
                    }
                    loadingTargetServerKey = null
                    isDirectStreamLoading = false
                    return@launch
                }

                tmdbMovieResult = null
                val targetType = explicitKey?.let { resolveServerTypeForKey(it) }
                    ?: if (!autoServer && explicitKey != null) currentServerType ?: com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD else null

                if (targetType != null) {
                    currentServerType = targetType
                }

                var priorityRes = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                    anilistId = anime.id,
                    episode = targetEpisode,
                    isDub = targetDub,
                    animeTitle = anime.title,
                    preferredServer = targetType
                )
                if (priorityRes == null && strictServer && targetType != null) {
                    kotlinx.coroutines.delay(500L)
                    if (reqSeq != activeDirectSeq) return@launch
                    priorityRes = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                        anilistId = anime.id,
                        episode = targetEpisode,
                        isDub = targetDub,
                        animeTitle = anime.title,
                        preferredServer = targetType
                    )
                }
                if (reqSeq != activeDirectSeq) return@launch
                if (priorityRes != null) {
                    currentServerType = priorityRes.serverType
                    currentProvider = priorityRes.provider
                    directStreamResult = priorityRes.result
                    directStreamFailed = false
                } else {
                    if (targetType != null) {
                        currentServerType = targetType
                    }
                    directStreamResult = null
                    directStreamFailed = true
                }
                loadingTargetServerKey = null
                isDirectStreamLoading = false
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
                if (reqSeq != activeDirectSeq) return@launch
                loadingTargetServerKey = null
                directStreamFailed = true
                isDirectStreamLoading = false
            }
        }
    }

    LaunchedEffect(anime.id, currentEpisode, streamReloadNonce, playOfflineMode, partyRoomId, partyController != null) {
        if (isPlayingOffline || (isCurrentEpDownloaded && playOfflineMode)) {
            activeDirectJob?.cancel()
            activeDirectSeq++
            isDirectStreamLoading = false
            directStreamFailed = false
            return@LaunchedEffect
        }
        if (!partyRoomId.isNullOrBlank() && partyController == null) {
            // Waiting for party room to connect — only start the spinner if not already loading.
            // The partyController LaunchedEffect will call loadUnifiedDirectStream once it arrives.
            if (!isDirectStreamLoading) isDirectStreamLoading = true
            return@LaunchedEffect
        }
        val party = partyController
        if (party != null && !party.isHost) {
            // Guest: stream loads are driven exclusively by WatchPartyController callbacks
            // (LaunchedEffect(partyController) → loadUnifiedDirectStream).
            // Never touch isDirectStreamLoading here — doing so would race with the guest's load.
            return@LaunchedEffect
        }
        val inPartyNow = party != null || hostPartyOnStart
        val explicitInit = initialProviderId?.takeIf {
            it.isNotBlank() && !it.equals("auto", ignoreCase = true) &&
                (!inPartyNow || resolveServerTypeForKey(com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(it)) != null)
        }
        val prefInit = if (!storageManager.isAutoServerEnabled()) {
            storageManager.getPreferredServerId()?.takeIf {
                !inPartyNow || resolveServerTypeForKey(com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(it)) != null
            }
        } else null
        loadUnifiedDirectStream(
            requestedServerKey = explicitInit ?: prefInit,
            targetDub = isDubSelected,
            tmdbDubOverride = selectedTmdbDub,
            strictServer = explicitInit != null,
            targetEpisode = currentEpisode
        )
    }

    val onSwitchAudioStream: (Boolean) -> Unit = { targetDub ->
        isDubSelected = targetDub
        partyController?.localAudio(targetDub)
        val stayingOnSingleMultiHls = hasMultiAudioInPlayer &&
            tmdbMovieResult == null &&
            directStreamResult?.streamUrl?.isNotBlank() == true
        if (stayingOnSingleMultiHls) {
            val synTrack = com.nyyrox.aniverse.party.AudioTrackRef(
                label = if (targetDub) "English" else "Japanese",
                lang = if (targetDub) "en" else "ja"
            )
            partyController?.localAudioTrack(synTrack)
        } else {
            loadUnifiedDirectStream(
                requestedServerKey = activeCanonicalServerKey().takeIf { it.isNotBlank() },
                targetDub = targetDub,
                tmdbDubOverride = selectedTmdbDub,
                strictServer = !isAutoServer || partyController != null,
                targetEpisode = currentEpisode
            )
        }
    }

    PlayerWatchPartyEffects(
        vm = vm,
        animeId = anime.id,
        animeTitle = anime.title,
        partyRoomId = partyRoomId,
        hostPartyOnStart = hostPartyOnStart,
        partyController = partyController,
        onPartyControllerChange = { partyController = it },
        isPartyBusy = isPartyBusy,
        onPartyBusyChange = { isPartyBusy = it },
        showPartySheet = showPartySheet,
        onShowPartySheetChange = { showPartySheet = it },
        partyPinnedServerKey = partyPinnedServerKey,
        onPartyPinnedServerKeyChange = { partyPinnedServerKey = it },
        currentEpisode = currentEpisode,
        onCurrentEpisodeChange = { currentEpisode = it },
        currentServerType = currentServerType,
        currentProviderId = currentProvider.id,
        isDubSelected = isDubSelected,
        onIsDubSelectedChange = { isDubSelected = it },
        selectedTmdbDub = selectedTmdbDub,
        onSelectedTmdbDubChange = { selectedTmdbDub = it },
        onIsAutoServerChange = { isAutoServer = it },
        tmdbMovieResult = tmdbMovieResult,
        activeInternalAudioTrack = activeInternalAudioTrack,
        hasMultiAudioInPlayer = hasMultiAudioInPlayer,
        isDirectStreamLoading = isDirectStreamLoading,
        directStreamResult = directStreamResult,
        loadingTargetServerKey = loadingTargetServerKey,
        resolveServerTypeForKey = ::resolveServerTypeForKey,
        activeCanonicalServerKey = ::activeCanonicalServerKey,
        loadUnifiedDirectStream = ::loadUnifiedDirectStream
    )

    var malIdState by remember(anime.id) { mutableStateOf<Int?>(anime.idMal) }
    var isResolvingMalId by remember(anime.id) { mutableStateOf(malIdState == null && currentProvider.requiresMalId) }

    LaunchedEffect(anime.id) {
        if (malIdState == null) {
            isResolvingMalId = true
            var id = com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolve(anime.id)?.malId
            if (id == null || id <= 0) {
                id = com.nyyrox.aniverse.data.AniListRepository().fetchMalId(anime.id)
            }
            if (id != null && id > 0) {
                malIdState = id
            }
            isResolvingMalId = false
        }
    }

    val isMovie = remember(anime.format, tmdbTypeState) {
        anime.format.equals("MOVIE", ignoreCase = true) || tmdbTypeState == "movie"
    }

    val animeSaltFailed = currentProvider.id.startsWith("animesalt") &&
            !currentProvider.isDirectStream &&
            animeSaltStreamResolved &&
            animeSaltStreamUrl.isNullOrBlank()

    val isAnimeSaltLoading = currentProvider.id.startsWith("animesalt") &&
            !currentProvider.isDirectStream &&
            !animeSaltNoMapping &&
            !animeSaltStreamResolved

    val isMalIdLoading = currentProvider.requiresMalId && malIdState == null && isResolvingMalId
    val isTmdbIdLoading = currentProvider.requiresTmdbId && tmdbIdState == null && isResolvingTmdbId
    val tmdbFailed = currentProvider.requiresTmdbId && !isResolvingMalId && !isResolvingTmdbId && tmdbIdState == null

    val isStreamLoading = !isPlayingOffline && ((currentProvider.isDirectStream && isDirectStreamLoading) || isAnimeSaltLoading || isMalIdLoading || isTmdbIdLoading)

    // Mini player handoff: keep the parked stream URL (a re-fetched URL differs and would restart the video)
    val adoptUrl = remember(currentEpisode, currentProvider.id) {
        com.nyyrox.aniverse.player.MiniPlayerManager.parked
            ?.takeIf { it.routeAnimeId == animeId && it.episode == currentEpisode && it.providerId == currentProvider.id }
            ?.streamUrl
    }
    val adopting = adoptUrl != null && manualSelectedServer == null

    val activeStreamUrl = when {
        isPlayingOffline -> {
            val rawPath = downloadedEpInfo!!.filePath
            if (rawPath.startsWith("content://", ignoreCase = true)) {
                rawPath
            } else {
                val targetFile = java.io.File(rawPath)
                val epDir = targetFile.parentFile
                val playlistFile = if (epDir != null) java.io.File(epDir, "playlist.m3u8") else null
                if (playlistFile != null && playlistFile.exists() && playlistFile.length() > 0) {
                    playlistFile.absolutePath
                } else {
                    rawPath
                }
            }
        }
        manualSelectedServer != null -> manualSelectedServer!!.streamUrl
        currentProvider.isDirectStream -> directStreamResult?.streamUrl.orEmpty()
        currentProvider.id.startsWith("animesalt") -> animeSaltStreamUrl.orEmpty()
        else -> currentProvider.url(anime.id, currentEpisode, currentAnimeSaltSlug, malIdState, tmdbIdState, isMovie = isMovie)
    }

    val activeDirectHeaders = if (isPlayingOffline) emptyMap() else (manualSelectedServer?.headers ?: directStreamResult?.headers ?: emptyMap())
    val activeDirectSubs = if (isPlayingOffline) (downloadedEpInfo?.subtitles ?: emptyList()) else (directStreamResult?.subtitles ?: emptyList())
    val isDirectStreamActive = isPlayingOffline || (manualSelectedServer?.isHls == true) || (directStreamResult?.isDirect == true)

    // Pre-extract next episode iframe in background so episode switching is instantaneous
    LaunchedEffect(currentEpisode, animeSaltRel) {
        val nextEp = currentEpisode + 1
        if (nextEp <= maxEpisode) {
            val nextSlug = animeSaltRel?.episodeMap?.get(nextEp)?.slug
            if (!nextSlug.isNullOrBlank()) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val isMovie = anime.format?.equals("MOVIE", ignoreCase = true) == true
                        com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.extractServers(nextSlug, isMovie)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    // Fullscreen state & Activity resolution
    var isFullscreen by remember { mutableStateOf(false) }
    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return@remember ctx
            ctx = ctx.baseContext
        }
        null
    }

    // Top strip above the video is always black, so force light status-bar icons here and restore on exit.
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

    // Episode selection & pagination states
    val pageSize = 25
    val pageCount = (maxEpisode + pageSize - 1) / pageSize
    var selectedPage by remember(animeId) { mutableIntStateOf((currentEpisode - 1) / pageSize) }
    var isEpisodeGridView by remember { mutableStateOf(false) }
    // Below-video tab: EPISODES / OVERVIEW / SERVERS (survives fullscreen toggles)
    var detailTab by remember(animeId) { mutableStateOf("EPISODES") }

    // Keep page in sync when episode changes
    LaunchedEffect(currentEpisode) {
        val targetPage = (currentEpisode - 1) / pageSize
        if (targetPage != selectedPage) {
            selectedPage = targetPage
        }
    }

    // Record watch history automatically on load with episode still
    val currentStillUrl = tmdbEpisodes[currentEpisode]?.stillUrl
        ?: vm.tmdbEpisodeStills["${anime.id}_$currentEpisode"]
    LaunchedEffect(currentEpisode, currentStillUrl) {
        vm.recordHistory(anime, currentEpisode, episodeStill = currentStillUrl)
    }

    var isScreenExiting by remember { mutableStateOf(false) }

    // Broadcast initial Discord RPC status immediately on episode/provider mount
    LaunchedEffect(anime.id, currentEpisode, currentProvider.id) {
        val coverUrl = anime.cover.takeIf { it.isNotBlank() } ?: anime.banner
        if (!coverUrl.isNullOrBlank()) {
            com.nyyrox.aniverse.data.discord.DiscordRpcService.preFetchAsset(coverUrl)
        }
        com.nyyrox.aniverse.data.discord.DiscordRpcService.updatePresence(
            animeTitle = anime.title,
            episodeNum = currentEpisode,
            isDub = currentProvider.isDub,
            currentPositionMs = 0L,
            durationMs = 0L,
            isPlaying = true,
            coverUrl = coverUrl
        )
    }

    // Clean up orientation on disposal
    DisposableEffect(Unit) {
        onDispose {
            isScreenExiting = true
            activity?.let { act ->
                act.requestedOrientation = defaultNonFullscreenOrientation
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
            com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
        }
    }

    val dragProgress = remember { Animatable(0f) }
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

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

    LaunchedEffect(animeId, currentEpisode) {
        dragProgress.snapTo(0f)
        isScreenExiting = false
    }

    val handleExit = {
        if (!isScreenExiting) {
            isScreenExiting = true
            coroutineScope.launch {
                // Park player into MiniPlayerManager immediately; MiniPlayerHost takes over from full videoSlot bounds to mini window
                com.nyyrox.aniverse.player.MiniPlayerManager.startAtCollapsed = false
                com.nyyrox.aniverse.player.MiniPlayerManager.parkRequest =
                    com.nyyrox.aniverse.player.MiniPlayerManager.ParkRequest(animeId, currentEpisode, currentProvider.id)
                com.nyyrox.aniverse.player.MiniPlayerManager.parkNow?.invoke()
                com.nyyrox.aniverse.player.MiniPlayerManager.fullScreenOpen = false
                com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                onBack()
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


    // ── Source / audio / Zenkai-player actions ──
    fun selectSourceMode(modeKey: String) {
        selectedSourceMode = modeKey
    }

    fun selectCategory(catKey: String) {
        com.nyyrox.aniverse.util.AppHaptics.tick(context)
        val targetDub = catKey.equals("dub", ignoreCase = true)
        if (targetDub && !audioAvailability.hasDub) {
            android.widget.Toast.makeText(
                context,
                "Dub is not available for Episode $currentEpisode",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        onSwitchAudioStream(targetDub)
    }

    fun toggleZenkaiPlayer() {
        com.nyyrox.aniverse.util.AppHaptics.tick(context)
        if (playInZenkaiPlayer) {
            playInZenkaiPlayer = false
            return
        }
        if (!sniffedStreamUrl.isNullOrBlank()) {
            playInZenkaiPlayer = true
            return
        }
        coroutineScope.launch {
            isSniffingStream = true
            try {
                val sniffed = com.nyyrox.aniverse.player.StreamSniffer.sniff(
                    context = context,
                    embedUrl = activeStreamUrl,
                    timeoutMs = 12000L
                )
                if (sniffed != null && sniffed.streamUrl.isNotBlank()) {
                    sniffedStreamUrl = sniffed.streamUrl
                    sniffedStreamHeaders = sniffed.headers
                    sniffedStreamSubs = sniffed.subtitles
                    playInZenkaiPlayer = true
                } else {
                    android.widget.Toast.makeText(context, "Direct stream could not be extracted", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Extraction failed", android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                isSniffingStream = false
            }
        }
    }

    val progress = dragProgress.value
    val bgAlpha = if (!isFullscreen) (1f - progress * 1.6f).coerceIn(0f, 1f) else 1f

    val playerBg = if (isDark) Color(0xFF0A0A0A) else Color.White
    val playerSurface = if (isDark) Color(0xFF121212) else Color(0xFFF5F5F5)
    val playerSurfaceElevated = if (isDark) Color(0xFF1C1C1C) else Color(0xFFEFEFEF)
    val playerBorder = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    val playerHairline = if (isDark) Color(0x18FFFFFF) else Color(0x12000000)
    val playerTextPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val playerTextSecondary = if (isDark) Color(0xFFA3A3A3) else Color(0xFF525252)
    val playerTextMuted = if (isDark) Color(0xFF737373) else Color(0xFF737373)
    val playerActiveBg = if (isDark) Color.White else Color.Black
    val playerActiveContent = if (isDark) Color.Black else Color.White
    // Brand accent follows active AppTheme / custom combo
    val playerAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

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
                    val currentScale = lerp(1f, targetScale, progress)
                    scaleX = currentScale
                    scaleY = currentScale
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
            // Video Player Container (Morphs into floating mini-player box at bottom-right)
            Box(
                modifier = frameModifier
                    .then(videoDragModifier)
                    .background(Color.Black)
                    .onGloballyPositioned {
                        if (progress == 0f && !isScreenExiting && !isFullscreen) {
                            com.nyyrox.aniverse.player.MiniPlayerManager.videoSlot = it.boundsInRoot()
                        }
                    }
            ) {
            var showAnimeServerDialog by remember { mutableStateOf(false) }

            @Composable
            fun AnimeLoadingTopOverlay() {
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
                                .clickable { showAnimeServerDialog = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.Dns,
                                contentDescription = "Switch Server",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = currentProvider.name,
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

            if (showAnimeServerDialog) {
                val modalOptions = buildAnimeServerOptions(inParty = partyController != null)
                    .map { it.serverId to it.serverName }
                AlertDialog(
                    onDismissRequest = { showAnimeServerDialog = false },
                    containerColor = Color(0xFF141418),
                    titleContentColor = Color.White,
                    title = { Text("Switch Server", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            modalOptions.forEach { (srvId, srvName) ->
                                val isSel = currentProvider.id.equals(srvId, ignoreCase = true) ||
                                    currentProvider.name.equals(srvName, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                                        .clickable {
                                            showAnimeServerDialog = false
                                            if (partyController?.isPartyGuest == true) {
                                                android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                isAutoServer = false
                                                storageManager.setAutoServerEnabled(false)
                                                storageManager.savePreferredServerId(srvId)
                                                vm.setPreferredServer(srvId)
                                                partyController?.localServer(srvId)
                                                loadUnifiedDirectStream(
                                                    requestedServerKey = srvId,
                                                    targetDub = isDubSelected,
                                                    tmdbDubOverride = selectedTmdbDub,
                                                    strictServer = true,
                                                    targetEpisode = currentEpisode
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = srvName,
                                        color = if (isSel) Color.White else Color(0xFFD0D0D8),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (isSel) {
                                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAnimeServerDialog = false }) {
                            Text("Close", color = Color.White)
                        }
                    }
                )
            }

            key(currentEpisode, currentProvider.id) {
                val playingEpisode = currentEpisode
                val savedPos = remember(anime.id, playingEpisode) {
                    vm.getSavedPosition(anime.id, playingEpisode)
                }
                val streamUrlMissing = !adopting && activeStreamUrl.isBlank()
                val waitingForRoomOrLoad = (!partyRoomId.isNullOrBlank() && partyController == null) ||
                    isDirectStreamLoading || isSniffingStream
                if (com.nyyrox.aniverse.player.MiniPlayerManager.expanding) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) // mini player is flying in over this
                } else if ((isStreamLoading || (streamUrlMissing && waitingForRoomOrLoad)) && !adopting) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CineStreamLoader(
                                statusTitle = "Searching ${currentProvider.name}...",
                                subtitle = "${anime.title} · Episode $playingEpisode"
                            )
                        }
                        Box(Modifier.align(Alignment.TopCenter)) {
                            AnimeLoadingTopOverlay()
                        }
                    }
                } else if (!isPlayingOffline && !adopting && ((directStreamFailed && currentProvider.isDirectStream) || animeSaltFailed || animeSaltNoMapping || tmdbFailed || streamUrlMissing)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Stream currently unavailable on ${currentProvider.name}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "This episode or title is not available on this server. Try another server.",
                                    color = Color(0xFFA1A1AA),
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (currentProvider.isDirectStream) {
                                                val retryKey = partyPinnedServerKey?.takeIf { partyController?.isHost == false }
                                                    ?: activeCanonicalServerKey().takeIf { it.isNotBlank() }
                                                loadUnifiedDirectStream(
                                                    requestedServerKey = retryKey,
                                                    targetDub = isDubSelected,
                                                    tmdbDubOverride = selectedTmdbDub,
                                                    strictServer = !isAutoServer || partyController != null,
                                                    targetEpisode = currentEpisode
                                                )
                                            } else {
                                                animeSaltStreamResolved = false
                                                animeSaltStreamUrl = null
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    val nextTmdbFallback = if (partyController == null) {
                                        com.nyyrox.aniverse.data.movie.MovieRepository.ANIME_TMDB_DIRECT_SERVERS
                                            .firstOrNull { (idKey, _) ->
                                                com.nyyrox.aniverse.data.config.ZenkaiPluginManager.isPluginEnabledForType(idKey, "anime") &&
                                                    !idKey.equals(currentProvider.id, ignoreCase = true)
                                            }
                                            ?.let { (idKey, lbl) ->
                                                com.nyyrox.aniverse.data.Provider(
                                                    idKey, lbl, "https://zenkaii.pages.dev", "IMDb", isDirectStream = true, isMultiAudio = true
                                                )
                                            }
                                    } else null
                                    val otherProvider = if (partyController?.isPartyGuest == true) null else {
                                        availableDirectServers.firstOrNull { it.id != currentProvider.id }
                                            ?: nextTmdbFallback
                                    }
                                    if (otherProvider != null) {
                                        OutlinedButton(
                                            onClick = {
                                                isAutoServer = false
                                                storageManager.setAutoServerEnabled(false)
                                                storageManager.savePreferredServerId(otherProvider.id)
                                                vm.setPreferredServer(otherProvider.id)
                                                partyController?.localServer(otherProvider.id)
                                                loadUnifiedDirectStream(
                                                    requestedServerKey = otherProvider.id,
                                                    targetDub = isDubSelected,
                                                    tmdbDubOverride = selectedTmdbDub,
                                                    strictServer = true,
                                                    targetEpisode = currentEpisode
                                                )
                                            },
                                            border = BorderStroke(1.dp, Color(0x40FFFFFF)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Switch to ${otherProvider.name}", color = Color.White, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                        Box(Modifier.align(Alignment.TopCenter)) {
                            AnimeLoadingTopOverlay()
                        }
                    }
                } else if (!isCurrentEpDownloaded && vm.isPlayEmbed && (currentProvider.isEmbedOnly || !currentProvider.isDirectStream) && !playInZenkaiPlayer && partyController == null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        com.nyyrox.aniverse.player.IframePlayerView(
                            embedUrl = activeStreamUrl,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { toggleFullscreen() },
                            onNextEpisode = {
                                if (currentEpisode < maxEpisode) {
                                    currentEpisode += 1
                                }
                            },
                            onStreamDetected = { detectedUrl, headers ->
                                sniffedStreamUrl = detectedUrl
                                sniffedStreamHeaders = headers
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val combinedSubtitles = remember(isPlayingOffline, downloadedEpInfo, externalSubtitles, directStreamResult, currentProvider.name, playInZenkaiPlayer, sniffedStreamSubs, activeDirectSubs) {
                        if (isPlayingOffline) {
                            (downloadedEpInfo?.subtitles ?: emptyList()).ifEmpty { externalSubtitles }
                        } else {
                            val activeServer = (directStreamResult?.serverName ?: currentProvider.name).lowercase(java.util.Locale.US)
                            val directSubsList = (if (playInZenkaiPlayer && sniffedStreamSubs.isNotEmpty()) sniffedStreamSubs else activeDirectSubs)
                            (directSubsList + externalSubtitles)
                                .distinctBy { it.url }
                                .sortedWith(
                                    compareByDescending<com.nyyrox.aniverse.data.subtitles.SubtitleTrack> { track ->
                                        val s = track.source.lowercase(java.util.Locale.US)
                                        val isDirectTrack = directSubsList.any { it.url == track.url }
                                        when {
                                            isDirectTrack -> 100
                                            activeServer.isNotBlank() && (s.contains(activeServer) || activeServer.contains(s)) -> 50
                                            (activeServer.contains("acdn") || activeServer.contains("animesalt")) && s.contains("acdn") -> 50
                                            (activeServer.contains("flix") || activeServer.contains("reanime")) && s.contains("flix") -> 50
                                            activeServer.contains("megaplay") && s.contains("megaplay") -> 50
                                            activeServer.contains("vidstream") && s.contains("vidstream") -> 50
                                            s.contains("flixcloud") || s.contains("megaplay") || s.contains("vidstream") || s.contains("acdn") || s.startsWith("direct") -> 10
                                            else -> 1
                                        }
                                    }.thenByDescending {
                                        it.isDefault
                                    }.thenByDescending {
                                        it.language.equals("English", ignoreCase = true)
                                    }.thenBy {
                                        it.label
                                    }
                                )
                        }
                    }
                    val installedExtensions by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.installedExtensions.collectAsState()
                    val pluginStates by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.plugins.collectAsState()
                    com.nyyrox.aniverse.player.CinePlayerView(
                        props = com.nyyrox.aniverse.player.CinePlayerProps(
                            title = anime.title,
                        episode = playingEpisode,
                        episodeTitle = tmdbEpisodes[playingEpisode]?.name,
                        nextEpisodeTitle = tmdbEpisodes[playingEpisode + 1]?.name,
                        nextEpisodeImage = tmdbEpisodes[playingEpisode + 1]?.stillUrl?.takeIf { it.isNotBlank() }
                            ?: tmdbEpisodes[1]?.stillUrl?.takeIf { it.isNotBlank() }
                            ?: anime.banner?.takeIf { it.isNotBlank() }
                            ?: anime.cover,
                        streamUrl = if (playInZenkaiPlayer && !sniffedStreamUrl.isNullOrBlank()) sniffedStreamUrl!! else (adoptUrl.takeIf { adopting } ?: activeStreamUrl),
                        isDirectStream = if (playInZenkaiPlayer) true else isDirectStreamActive,
                        isHls = if (playInZenkaiPlayer) sniffedStreamUrl.orEmpty().contains(".m3u8", ignoreCase = true) else (directStreamResult?.isHls == true),
                        isMovie = isMovie,
                        isDub = if (isPlayingOffline) {
                            downloadedEpInfo?.audio?.contains("DUB", ignoreCase = true) == true
                        } else {
                            currentProvider.isDub || selectedCategory == "DUB"
                        },
                        audioMode = if (isPlayingOffline) downloadedEpInfo?.audio else (if (currentProvider.isMulti) "MULTI" else if (currentProvider.isDub || selectedCategory == "DUB") "DUB" else "SUB"),
                        headers = if (playInZenkaiPlayer && sniffedStreamHeaders.isNotEmpty()) sniffedStreamHeaders else activeDirectHeaders,
                        externalSubtitles = combinedSubtitles,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = { toggleFullscreen() },
                        onBack = handleExit,
                        onCollapseToMiniPlayer = handleExit,
                        onDragDownDelta = { dy ->
                            if (!isFullscreen && !isScreenExiting) {
                                val next = (dy / maxDragPx).coerceIn(0f, 1f)
                                coroutineScope.launch { dragProgress.snapTo(next) }
                            }
                        },
                        onDragDownRelease = { dy ->
                            if (!isFullscreen && !isScreenExiting) {
                                val releaseProg = (dy / maxDragPx).coerceIn(0f, 1f)
                                coroutineScope.launch {
                                    if (releaseProg > 0.35f) {
                                        isScreenExiting = true
                                        dragProgress.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                                        com.nyyrox.aniverse.player.MiniPlayerManager.startAtCollapsed = true
                                        com.nyyrox.aniverse.player.MiniPlayerManager.parkRequest =
                                            com.nyyrox.aniverse.player.MiniPlayerManager.ParkRequest(animeId, currentEpisode, currentProvider.id)
                                        com.nyyrox.aniverse.player.MiniPlayerManager.parkNow?.invoke()
                                        com.nyyrox.aniverse.player.MiniPlayerManager.fullScreenOpen = false
                                        com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                                        onBack()
                                    } else {
                                        dragProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy))
                                    }
                                }
                            }
                        },
                        initialTimeMs = if (partyController != null && partyController?.isHost == false) 0L else savedPos,
                        startPaused = false,
                        malId = malIdState ?: anime.idMal,
                        anilistId = anime.id,
                        season = season,
                        serverSkipIntervals = remember(isPlayingOffline, downloadedEpInfo, directStreamResult) {
                            if (isPlayingOffline) {
                                listOfNotNull(downloadedEpInfo?.introSkip, downloadedEpInfo?.outroSkip)
                            } else {
                                listOfNotNull(directStreamResult?.introSkip, directStreamResult?.outroSkip)
                            }
                        },
                        maxEpisode = maxEpisode,
                        onSelectEpisode = { newEp ->
                            if (partyController?.isPartyGuest == true) {
                                android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                currentEpisode = newEp
                            }
                        },
                        hasPreviousEpisode = playingEpisode > 1,
                        onPreviousEpisode = {
                            if (partyController?.isPartyGuest == true) {
                                android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                            } else if (currentEpisode > 1) {
                                currentEpisode -= 1
                            }
                        },
                        hasNextEpisode = playingEpisode < maxEpisode,
                        onNextEpisode = {
                            if (partyController?.isPartyGuest == true) {
                                android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                            } else if (currentEpisode < maxEpisode) {
                                currentEpisode += 1
                            }
                        },
                        isAutoPlayNext = vm.isAutoPlayNext,
                        onToggleAutoPlayNext = { vm.setAutoPlayNext(it) },
                        isAutoSkipIntroOutro = vm.isAutoSkipIntroOutro,
                        onToggleAutoSkipIntroOutro = { vm.setAutoSkipIntroOutro(it) },
                        isAutoServer = isAutoServer,
                        onToggleAutoServer = { enabled ->
                            isAutoServer = enabled
                            storageManager.setAutoServerEnabled(enabled)
                        },
                        posterUrl = anime.banner.takeIf { !it.isNullOrBlank() } ?: anime.cover,
                        onProgressUpdate = { pos, dur ->
                            val epStill = tmdbEpisodes[playingEpisode]?.stillUrl
                                ?: vm.tmdbEpisodeStills["${anime.id}_$playingEpisode"]
                            latestPlayerPosMs = pos
                            if (dur > 0L) latestPlayerDurMs = dur
                            vm.recordHistory(anime, playingEpisode, pos, dur, episodeStill = epStill)
                            if (!isScreenExiting) {
                                val coverUrl = anime.cover.takeIf { it.isNotBlank() } ?: anime.banner
                                com.nyyrox.aniverse.data.discord.DiscordRpcService.updatePresence(
                                    animeTitle = anime.title,
                                    episodeNum = playingEpisode,
                                    isDub = currentProvider.isDub,
                                    currentPositionMs = pos,
                                    durationMs = dur,
                                    isPlaying = true,
                                    coverUrl = coverUrl
                                )
                            }
                        },
                        onPlaybackFailed = {
                            if (!isPlayingOffline) {
                            val activeTmdbRes = tmdbMovieResult
                            val currentUrlNow = directStreamResult?.streamUrl.orEmpty()
                            val failedQual = activeTmdbRes?.streams?.firstOrNull { it.streamUrl == currentUrlNow }?.resolutionNum
                            val sameResAlt = failedQual?.let { fq ->
                                activeTmdbRes.streams.firstOrNull { cand ->
                                    cand.resolutionNum == fq && cand.streamUrl != currentUrlNow && cand.streamUrl !in failedTmdbUrls
                                }
                            }
                            val altStream = sameResAlt ?: activeTmdbRes?.streams?.firstOrNull { cand ->
                                cand.streamUrl != currentUrlNow && cand.streamUrl !in failedTmdbUrls
                            }
                            if (activeTmdbRes != null && altStream != null) {
                                failedTmdbUrls = failedTmdbUrls + currentUrlNow
                                selectedTmdbQuality = altStream.quality
                                selectedTmdbStreamUrl = altStream.streamUrl
                                applyTmdbMovieResult(currentProvider.id, currentProvider.name, activeTmdbRes, altStream.quality, altStream.streamUrl)
                            } else if (partyController?.isPartyGuest == true || (currentServerType != null && !storageManager.isAutoServerEnabled())) {
                                // Manual built-in server or WatchParty guest: surface Retry / Switch Server UI cleanly
                                android.util.Log.d("PlayerScreen", "Stream playback failed on ${currentProvider.id} (auto=${storageManager.isAutoServerEnabled()}, srv=$currentServerType)")
                                directStreamFailed = true
                                isDirectStreamLoading = false
                            } else if (currentServerType == null) {
                                // Installed extension / TMDB direct server failed at runtime -> cascade to built-in anime servers
                                val failedLabel = currentProvider.name
                                coroutineScope.launch {
                                    isDirectStreamLoading = true
                                    try {
                                        if (!tryFallbackToBuiltinAnimeServer(failedLabel, isDubSelected)) {
                                            directStreamFailed = true
                                        }
                                    } catch (_: Exception) {
                                        directStreamFailed = true
                                    } finally {
                                        isDirectStreamLoading = false
                                    }
                                }
                            } else {
                                val nextServer = when (currentServerType) {
                                    com.nyyrox.aniverse.data.extractor.ServerType.ACDN -> com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD
                                    com.nyyrox.aniverse.data.extractor.ServerType.FLIXCLOUD -> com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM
                                    com.nyyrox.aniverse.data.extractor.ServerType.VIDSTREAM -> com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY
                                    com.nyyrox.aniverse.data.extractor.ServerType.MEGAPLAY -> null
                                    null -> null
                                }
                                if (nextServer != null) {
                                    coroutineScope.launch {
                                        isDirectStreamLoading = true
                                        try {
                                            val fallback = com.nyyrox.aniverse.data.extractor.DirectStreamResolver.resolvePriorityStream(
                                                anilistId = anime.id,
                                                episode = currentEpisode,
                                                isDub = isDubSelected,
                                                animeTitle = anime.title,
                                                preferredServer = nextServer
                                            )
                                            if (fallback != null) {
                                                currentServerType = fallback.serverType
                                                currentProvider = fallback.provider
                                                directStreamResult = fallback.result
                                                directStreamFailed = false
                                            } else {
                                                directStreamFailed = true
                                            }
                                        } catch (_: Exception) {
                                            directStreamFailed = true
                                        } finally {
                                            isDirectStreamLoading = false
                                        }
                                    }
                                } else {
                                    directStreamFailed = true
                                    isDirectStreamLoading = false
                                }
                            }
                            }
                        },
                        availableServers = remember(isCurrentEpDownloaded, downloadedEpInfo, directStreamResult, availableDirectServers, isAcdnMapped, audioAvailability.hasAcdn, animeTmdbTarget, installedExtensions, pluginStates, partyController) {
                            val list = buildAnimeServerOptions(inParty = partyController != null)
                            if (isCurrentEpDownloaded && downloadedEpInfo != null) {
                                listOf(
                                    com.nyyrox.aniverse.data.extractor.StreamServerOption(
                                        serverId = "downloaded_offline",
                                        serverName = "Downloaded (Offline)",
                                        streamUrl = downloadedEpInfo!!.filePath,
                                        isHls = false,
                                        headers = emptyMap()
                                    )
                                ) + list
                            } else {
                                list
                            }
                        },
                        onSelectServer = { selectedOpt ->
                            if (selectedOpt.serverId == "downloaded_offline") {
                                playOfflineMode = true
                            } else if (partyController?.isPartyGuest == true) {
                                android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                playOfflineMode = false
                                isAutoServer = false
                                storageManager.setAutoServerEnabled(false)
                                storageManager.savePreferredServerId(selectedOpt.serverId)
                                vm.setPreferredServer(selectedOpt.serverId)
                                if (partyController != null) {
                                    playInZenkaiPlayer = true
                                    partyController?.localServer(selectedOpt.serverId)
                                } else {
                                    playInZenkaiPlayer = false
                                }
                                val canon = com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(selectedOpt.serverId)
                                val isKnownBuiltin = resolveServerTypeForKey(canon) != null ||
                                    com.nyyrox.aniverse.data.movie.MovieRepository.isTmdbDirectServerId(selectedOpt.serverId)
                                if (!isKnownBuiltin && selectedOpt.streamUrl.isNotBlank()) {
                                    activeDirectJob?.cancel()
                                    activeDirectSeq++
                                    loadingTargetServerKey = null
                                    isDirectStreamLoading = false
                                    directStreamResult = directStreamResult?.copy(
                                        serverId = selectedOpt.serverId,
                                        serverName = selectedOpt.serverName,
                                        streamUrl = selectedOpt.streamUrl,
                                        isHls = selectedOpt.isHls,
                                        headers = selectedOpt.headers
                                    )
                                } else {
                                    loadUnifiedDirectStream(
                                        requestedServerKey = selectedOpt.serverId,
                                        targetDub = isDubSelected,
                                        tmdbDubOverride = selectedTmdbDub,
                                        strictServer = true,
                                        targetEpisode = currentEpisode
                                    )
                                }
                            }
                        },
                        serverName = directStreamResult?.serverName?.ifBlank { currentProvider.name } ?: currentProvider.name,
                        hasDubAvailable = audioAvailability.hasDub,
                        onSwitchAudioStream = onSwitchAudioStream,
                        externalAudioTracks = remember(tmdbMovieResult?.dubs, selectedTmdbDub) {
                            (tmdbMovieResult?.dubs ?: emptyList()).map { dub ->
                                com.nyyrox.aniverse.player.CinePlayerAudioOption(
                                    id = dub.id,
                                    label = dub.label,
                                    isSelected = if (selectedTmdbDub != null) dub.id == selectedTmdbDub else dub.selected
                                )
                            }
                        },
                        onSelectAudioTrack = if (tmdbMovieResult != null) { track ->
                            selectedTmdbDub = track.id
                            partyController?.localDub(track.id)
                            loadUnifiedDirectStream(
                                requestedServerKey = activeCanonicalServerKey().takeIf { it.isNotBlank() } ?: currentProvider.id,
                                targetDub = isDubSelected,
                                tmdbDubOverride = track.id,
                                strictServer = true
                            )
                        } else null,
                        onActiveAudioTracksState = { selTrack, isMulti ->
                            activeInternalAudioTrack = selTrack?.let {
                                com.nyyrox.aniverse.party.AudioTrackRef(it.label, it.language)
                            }
                            hasMultiAudioInPlayer = isMulti
                        },
                        externalQualityTracks = remember(tmdbMovieResult?.streams, selectedTmdbQuality, selectedTmdbStreamUrl, activeStreamUrl) {
                            (tmdbMovieResult?.streams ?: emptyList()).map { s ->
                                val sizeText = s.sizeLabel ?: s.size?.let { com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.formatBytes(it) }
                                val isSel = if (!selectedTmdbStreamUrl.isNullOrBlank()) {
                                    s.streamUrl == selectedTmdbStreamUrl
                                } else {
                                    activeStreamUrl == s.streamUrl
                                }
                                com.nyyrox.aniverse.player.CinePlayerQualityOption(
                                    id = s.quality,
                                    label = s.quality + (sizeText?.let { " ($it)" } ?: ""),
                                    isSelected = isSel,
                                    streamUrl = s.streamUrl,
                                    resolutionNum = s.resolutionNum,
                                    sizeLabel = sizeText,
                                    sizeBytes = s.size
                                )
                            }
                        },
                        isAutoQuality = if (tmdbMovieResult != null) isAutoTmdbQuality else true,
                        onSelectAutoQuality = if (tmdbMovieResult != null) {
                            {
                                isAutoTmdbQuality = true
                                selectedTmdbQuality = null
                                selectedTmdbStreamUrl = null
                                tmdbMovieResult?.let { applyTmdbMovieResult(currentProvider.id, currentProvider.name, it, null, null) }
                            }
                        } else null,
                        onSelectQualityTrack = if (tmdbMovieResult != null) { qual ->
                            isAutoTmdbQuality = false
                            selectedTmdbQuality = qual.id
                            selectedTmdbStreamUrl = qual.streamUrl
                            tmdbMovieResult?.let { applyTmdbMovieResult(currentProvider.id, currentProvider.name, it, qual.id, qual.streamUrl) }
                        } else null,
                        onAutoSwitchQualityTrack = if (tmdbMovieResult != null) { qual ->
                            selectedTmdbQuality = qual.id
                            selectedTmdbStreamUrl = qual.streamUrl
                            tmdbMovieResult?.let { applyTmdbMovieResult(currentProvider.id, currentProvider.name, it, qual.id, qual.streamUrl) }
                        } else null,
                        tmdbId = animeTmdbTarget?.tmdbId ?: tmdbIdState ?: 0,
                        imdbId = animeTmdbTarget?.imdbId,
                        watchPartyController = partyController,
                        onExoPlayerAvailable = { activeExoPlayer = it },
                        onWatchTogetherClick = { showPartySheet = true },
                        onSearchSource = if (canSearchCurrentAnimeSource) { q -> searchCurrentAnimeSource(q) } else null,
                        onPickSearchMatch = if (canSearchCurrentAnimeSource) { cand -> pickAnimeManualCandidate(cand) } else null
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                    com.nyyrox.aniverse.party.PartyReactionsOverlay(
                        party = partyController,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        }

        val currentEpInfo = tmdbEpisodes[currentEpisode]
        val currentEpTask = if (isCurrentEpDownloading) activeAnimeTasks["${anime.id}:$currentEpisode"] else null
        val isEmbedModeActive = !isCurrentEpDownloaded && vm.isPlayEmbed &&
            (currentProvider.isEmbedOnly || !currentProvider.isDirectStream)
        val customEpName = currentEpInfo?.name?.takeIf {
            it.isNotBlank() && !it.equals("Episode $currentEpisode", ignoreCase = true)
        }
        val isDirect = selectedSourceMode == "DIRECT"
        val epGridColumns = if (useTabletSplitLayout) 4 else 5
        var isSpoilerFree by remember { mutableStateOf(storageManager.isSpoilerFreeMode()) }

        val nextSeasonRel = remember(anime.relations) {
            findNextSeasonRelation(anime.relations)
        }

        val renderHeaderSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            // ───────── Header: title + spoiler-free eye toggle + quiet meta line ─────────
            item(key = "header") {
                val metaLine = listOfNotNull(
                    anime.score?.let { "★ $it%" },
                    anime.format?.takeIf { it.isNotBlank() },
                    anime.duration?.let { "${it}m" }
                ).joinToString("  ·  ")
                val isCurrentFiller = fillerInfo.isFiller(currentEpisode)
                val isCurrentMixed = fillerInfo.isMixed(currentEpisode)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = anime.displayTitle,
                            fontSize = if (useTabletSplitLayout) 21.sp else 24.sp,
                            lineHeight = if (useTabletSplitLayout) 27.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = playerTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isMovie) {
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
                                        storageManager.setSpoilerFreeMode(next)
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
                    }
                    if (!isMovie) {
                        Spacer(Modifier.height(8.dp))
                        val epNameModifier = if (isSpoilerFree) {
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
                                text = "Ep $currentEpisode  ·  ",
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = playerTextSecondary
                            )
                            Text(
                                text = customEpName ?: "Episode $currentEpisode",
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = playerTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = epNameModifier.weight(1f, fill = false)
                            )
                        }
                    }
                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = metaLine,
                            fontSize = 13.sp,
                            color = playerTextMuted
                        )
                    }
                    if (isCurrentFiller || isCurrentMixed) {
                        Spacer(Modifier.height(12.dp))
                        FillerTag(isMixed = isCurrentMixed && !isCurrentFiller)
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.nyyrox.aniverse.party.PartyEntryChip(
                            party = partyController,
                            busy = isPartyBusy,
                            onClick = { showPartySheet = true }
                        )

                        if (currentProvider.isDirectStream) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .clickable { showShareMomentDialog = !showShareMomentDialog }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Movie,
                                    contentDescription = "Share Moment",
                                    tint = playerTextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Share Moment",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = playerTextPrimary
                                )
                            }
                        }

                        // Server Switcher Chip (includes Downloaded (Offline) when episode is downloaded)
                        var pageServerMenuOpen by remember { mutableStateOf(false) }
                        val menuBg = if (isDark) Color(0xFF1C1C1C) else Color.White
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .clickable { pageServerMenuOpen = true }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingOffline) Icons.Default.DownloadDone else Icons.Default.Dns,
                                    contentDescription = "Switch Server",
                                    tint = if (isPlayingOffline) Color(0xFF4ADE80) else playerTextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isPlayingOffline) "Downloaded" else currentProvider.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = playerTextPrimary,
                                    maxLines = 1
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = playerTextMuted, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = pageServerMenuOpen,
                                onDismissRequest = { pageServerMenuOpen = false },
                                modifier = Modifier
                                    .background(menuBg)
                                    .width(268.dp)
                            ) {
                                val dropdownAnimeExts = if (partyController != null) {
                                    emptyList()
                                } else {
                                    com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getInstalledMovieProviders(mediaType = "anime")
                                }
                                val isExtActive = dropdownAnimeExts.any { it.serverId.equals(currentProvider.id, ignoreCase = true) }
                                var serverTabPage by remember(pageServerMenuOpen) { mutableStateOf(if (isExtActive) 1 else 0) }
                                val extIdsSet = dropdownAnimeExts.map { it.serverId.lowercase() }.toHashSet()
                                val preInstalledAnimeServers = buildAnimeServerOptions(inParty = partyController != null)
                                    .filterNot { it.serverId.lowercase() in extIdsSet }

                                // 2-side slider switcher: Pre-Installed | Extensions
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x16FFFFFF))
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        0 to "Pre-Installed",
                                        1 to "Extensions (${dropdownAnimeExts.size})"
                                    ).forEach { (tabIdx, tabLabel) ->
                                        val selTab = serverTabPage == tabIdx
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (selTab) playerTextPrimary else Color.Transparent)
                                                .clickable { serverTabPage = tabIdx }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tabLabel,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selTab) playerBg else playerTextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                if (serverTabPage == 0) {
                                    if (isCurrentEpDownloaded && downloadedEpInfo != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Downloaded (Offline)",
                                                    color = if (isPlayingOffline) Color(0xFF4ADE80) else playerTextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isPlayingOffline) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            onClick = {
                                                pageServerMenuOpen = false
                                                playOfflineMode = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Auto (Best Anime Server)",
                                                color = if (!isPlayingOffline && isAutoServer) Color(0xFF4ADE80) else playerTextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = if (!isPlayingOffline && isAutoServer) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            pageServerMenuOpen = false
                                            if (partyController?.isPartyGuest == true) {
                                                android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                playOfflineMode = false
                                                isAutoServer = true
                                                storageManager.setAutoServerEnabled(true)
                                                loadUnifiedDirectStream(requestedServerKey = null, targetDub = isDubSelected, strictServer = false)
                                            }
                                        }
                                    )
                                    preInstalledAnimeServers.forEach { opt ->
                                        val isSel = !isPlayingOffline && !isAutoServer && (currentProvider.id.equals(opt.serverId, ignoreCase = true) || currentProvider.name.equals(opt.serverName, ignoreCase = true))
                                        val audioTag = when {
                                            opt.serverName.equals("ACDN", ignoreCase = true) -> "MULTI"
                                            isDubSelected -> "DUB"
                                            else -> "SUB"
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = opt.serverName,
                                                        color = if (isSel) playerTextPrimary else playerTextSecondary,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = audioTag,
                                                        color = if (isSel) Color(0xFF4ADE80) else playerTextMuted,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            },
                                            onClick = {
                                                pageServerMenuOpen = false
                                                if (partyController?.isPartyGuest == true) {
                                                    android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                } else {
                                                    playOfflineMode = false
                                                    isAutoServer = false
                                                    storageManager.setAutoServerEnabled(false)
                                                    storageManager.savePreferredServerId(opt.serverId)
                                                    vm.setPreferredServer(opt.serverId)
                                                    partyController?.localServer(opt.serverId)
                                                    loadUnifiedDirectStream(requestedServerKey = opt.serverId, targetDub = isDubSelected, strictServer = true)
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    if (dropdownAnimeExts.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "No anime extensions installed",
                                                    color = playerTextMuted,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            onClick = { pageServerMenuOpen = false }
                                        )
                                    } else {
                                        dropdownAnimeExts.forEach { ext ->
                                            val isSel = !isPlayingOffline && !isAutoServer && currentProvider.id.equals(ext.serverId, ignoreCase = true)
                                            val shortBadge = when (ext.kind) {
                                                com.nyyrox.aniverse.data.config.ExtensionKind.ANIYOMI_EXT -> "AY"
                                                com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN -> "CS3"
                                                com.nyyrox.aniverse.data.config.ExtensionKind.STREMIO_ADDON -> "STR"
                                                else -> "JS"
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        if (ext.iconUrl.isNotBlank()) {
                                                            coil3.compose.AsyncImage(
                                                                model = ext.iconUrl,
                                                                contentDescription = ext.name,
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .clip(RoundedCornerShape(5.dp))
                                                            )
                                                        } else {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .clip(RoundedCornerShape(5.dp))
                                                                    .background(Color(0x22FFFFFF)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(
                                                                    text = shortBadge,
                                                                    fontSize = 8.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = playerTextPrimary
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = ext.name,
                                                            color = if (isSel) playerTextPrimary else playerTextSecondary,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                            modifier = Modifier.weight(1f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = shortBadge,
                                                            color = if (isSel) Color(0xFF4ADE80) else playerTextMuted,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(Color(0x18FFFFFF))
                                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    pageServerMenuOpen = false
                                                    playOfflineMode = false
                                                    isAutoServer = false
                                                    storageManager.setAutoServerEnabled(false)
                                                    storageManager.savePreferredServerId(ext.serverId)
                                                    vm.setPreferredServer(ext.serverId)
                                                    loadUnifiedDirectStream(requestedServerKey = ext.serverId, targetDub = isDubSelected, strictServer = true)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Sub / Dub Quick Switch
                        if (audioAvailability.hasDub || isDubSelected) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .clickable {
                                        if (partyController?.isPartyGuest == true) {
                                            android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            onSwitchAudioStream(!isDubSelected)
                                        }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = "Sub/Dub", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isDubSelected) "Dub" else "Sub",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = playerTextPrimary
                                )
                            }
                        }

                        // Download Chip (moved from compact player HUD)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(playerSurface)
                                .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                .zenkaiFocus(RoundedCornerShape(20.dp))
                                .clickable {
                                    if (!isCurrentEpDownloaded && !isCurrentEpDownloading) {
                                        targetDownloadEpisode = currentEpisode
                                        targetDownloadTitle = tmdbEpisodes[currentEpisode]?.name
                                        targetDownloadRange = null
                                        showDownloadOptionsSheet = true
                                    } else if (isCurrentEpDownloaded) {
                                        android.widget.Toast.makeText(context, "Episode $currentEpisode is already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        val pct = ((currentEpTask?.progress ?: 0f).coerceIn(0f, 1f) * 100f).toInt()
                                        android.widget.Toast.makeText(context, "Downloading Ep $currentEpisode ($pct%)", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isCurrentEpDownloaded -> Icons.Default.DownloadDone
                                    isCurrentEpDownloading -> Icons.Default.Downloading
                                    else -> Icons.Default.Download
                                },
                                contentDescription = "Download",
                                tint = when {
                                    isCurrentEpDownloaded -> Color(0xFF4CAF50)
                                    isCurrentEpDownloading -> Color(0xFFFFB300)
                                    else -> playerTextPrimary
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    isCurrentEpDownloaded -> "Saved"
                                    isCurrentEpDownloading -> "${((currentEpTask?.progress ?: 0f) * 100f).toInt()}%"
                                    else -> "Download"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = playerTextPrimary
                            )
                        }

                        // Direct Source Search Chip
                        if (canSearchCurrentAnimeSource) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(playerSurface)
                                    .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                    .zenkaiFocus(RoundedCornerShape(20.dp))
                                    .clickable {
                                        val seed = animeManualQuery.ifBlank { anime.title }
                                        animeManualQuery = seed
                                        showAnimeManualSearchDialog = true
                                        if (seed.length >= 2 && animeManualCandidates.isEmpty()) {
                                            isSearchingAnimeManual = true
                                            animeManualError = null
                                            coroutineScope.launch {
                                                val hits = searchCurrentAnimeSource(seed)
                                                isSearchingAnimeManual = false
                                                animeManualCandidates = hits
                                                if (hits.isEmpty()) animeManualError = "No results found on ${currentProvider.name}"
                                            }
                                        }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search source", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                                Text("Wrong show?", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playerTextPrimary)
                            }
                        }

                        // Cast Chip (moved from compact player HUD)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(playerSurface)
                                .border(1.dp, playerBorder, RoundedCornerShape(20.dp))
                                .zenkaiFocus(RoundedCornerShape(20.dp))
                                .clickable { showPageCastSheet = true }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = "Cast", tint = playerTextPrimary, modifier = Modifier.size(14.dp))
                            Text("Cast", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playerTextPrimary)
                        }
                    }

                    if (showShareMomentDialog) {
                        val maxSec = (latestPlayerDurMs / 1000f).coerceAtLeast(60f)
                        val curSec = (latestPlayerPosMs / 1000f).coerceIn(0f, maxSec)
                        val anchorSec = if (curSec < 20f) maxSec * 0.45f else curSec
                        val initStart = (anchorSec - 15f).coerceIn(0f, (maxSec - 20f).coerceAtLeast(0f))
                        val initEnd = (initStart + 30f).coerceAtMost(maxSec)
                        var startSec by remember(showShareMomentDialog) { mutableStateOf(initStart) }
                        var endSec by remember(showShareMomentDialog) { mutableStateOf(initEnd) }
                        val latestStartSec by rememberUpdatedState(startSec)
                        val latestEndSec by rememberUpdatedState(endSec)
                        var previewingClip by remember(showShareMomentDialog) { mutableStateOf(false) }
                        var momentStep by remember(showShareMomentDialog) { mutableIntStateOf(0) } // 0 = Select Moment, 1 = Moment Studio Draft
                        var showEmojiStrip by remember(showShareMomentDialog) { mutableStateOf(true) }
                        var momentCaption by remember(showShareMomentDialog) { mutableStateOf("") }
                        var momentNsfw by remember(showShareMomentDialog) { mutableStateOf(false) }
                        var momentSpoiler by remember(showShareMomentDialog) { mutableStateOf(false) }
                        var momentBusy by remember(showShareMomentDialog) { mutableStateOf(false) }
                        val isAdultUser = remember { com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context) }

                        fun fmtSec(s: Float): String {
                            val total = s.toInt().coerceAtLeast(0)
                            return "%02d:%02d".format(total / 60, total % 60)
                        }

                        fun fmtSecDec(s: Float): String {
                            val clamped = s.coerceAtLeast(0f)
                            val mins = (clamped / 60f).toInt()
                            val secs = clamped - mins * 60f
                            return "%02d:%04.1f".format(java.util.Locale.US, mins, secs)
                        }

                        LaunchedEffect(previewingClip, startSec, endSec, activeExoPlayer) {
                            val p = activeExoPlayer ?: return@LaunchedEffect
                            while (previewingClip) {
                                val pos = p.currentPosition
                                val sMs = (startSec * 1000).toLong()
                                val eMs = (endSec * 1000).toLong()
                                if (pos >= eMs || pos < sMs - 500L) {
                                    p.seekTo(sMs)
                                    p.playWhenReady = true
                                }
                                kotlinx.coroutines.delay(150L)
                            }
                        }

                        val clipLen = (endSec - startSec).toInt()
                        val validRange = clipLen >= 5

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF0E0E12))
                                .border(1.dp, playerBorder, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (momentStep == 0) {
                                // ── STEP 1: SELECT MOMENT ──
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close trimmer",
                                            tint = Color(0xFF9CA3AF),
                                            modifier = Modifier.size(18.dp).clickable {
                                                previewingClip = false
                                                showShareMomentDialog = false
                                            }
                                        )
                                        Text("Select Moment", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0xFF064E3B))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("${clipLen} sec", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Start & End Position Readout
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(fmtSecDec(startSec), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("START POSITION", color = Color(0xFF71717A), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Text(fmtSecDec(endSec), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                }

                                // Draggable CinePlayer Timeline Trimmer (zoomed local window so short clips stay wide & two handles never overlap)
                                val winSpanSec = maxOf(90f, (endSec - startSec) * 1.8f).coerceAtMost(maxSec).coerceAtLeast(1f)
                                var winStartSec by remember(showShareMomentDialog) {
                                    mutableStateOf((initStart - winSpanSec * 0.35f).coerceIn(0f, (maxSec - winSpanSec).coerceAtLeast(0f)))
                                }
                                val winEndSec = (winStartSec + winSpanSec).coerceAtMost(maxSec)
                                LaunchedEffect(startSec, endSec, maxSec, winSpanSec) {
                                    if (startSec < winStartSec) {
                                        winStartSec = (startSec - 15f).coerceIn(0f, (maxSec - winSpanSec).coerceAtLeast(0f))
                                    } else if (endSec > winStartSec + winSpanSec) {
                                        winStartSec = (endSec - winSpanSec + 15f).coerceIn(0f, (maxSec - winSpanSec).coerceAtLeast(0f))
                                    }
                                }
                                val latestWinStart by rememberUpdatedState(winStartSec)
                                val latestWinSpan by rememberUpdatedState(winSpanSec)
                                androidx.compose.foundation.layout.BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF070709))
                                        .border(1.dp, Color(0xFF27272E), RoundedCornerShape(12.dp))
                                ) {
                                    val density = androidx.compose.ui.platform.LocalDensity.current
                                    val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                                    val handleW = 24.dp
                                    val handleWPx = with(density) { handleW.toPx() }
                                    val usableWidthPx = (trackWidthPx - handleWPx * 2f).coerceAtLeast(1f)
                                    val startFrac = ((startSec - winStartSec) / winSpanSec).coerceIn(0f, 1f)
                                    val endFrac = ((endSec - winStartSec) / winSpanSec).coerceIn(startFrac, 1f)
                                    val playFrac = (((latestPlayerPosMs / 1000f) - winStartSec) / winSpanSec).coerceIn(0f, 1f)
                                    val startPx = handleWPx + startFrac * usableWidthPx
                                    val endPx = handleWPx + endFrac * usableWidthPx
                                    val rangeWidthPx = (endPx - startPx).coerceAtLeast(6f)
                                    val rangeWidthDp = with(density) { rangeWidthPx.toDp() }

                                    Box(
                                        modifier = Modifier
                                            .offset { androidx.compose.ui.unit.IntOffset(startPx.toInt(), 0) }
                                            .width(rangeWidthDp)
                                            .height(50.dp)
                                            .background(Color(0x3DF43F5E))
                                            .border(1.5.dp, Color(0xFFF43F5E), RoundedCornerShape(4.dp))
                                            .pointerInput(maxSec, usableWidthPx) {
                                                detectHorizontalDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    previewingClip = false
                                                    val deltaSec = (dragAmount / usableWidthPx) * latestWinSpan
                                                    val len = (latestEndSec - latestStartSec).coerceAtLeast(5f)
                                                    val nextS = (latestStartSec + deltaSec).coerceIn(0f, (maxSec - len).coerceAtLeast(0f))
                                                    startSec = nextS
                                                    endSec = (nextS + len).coerceAtMost(maxSec)
                                                    activeExoPlayer?.seekTo((nextS * 1000).toLong())
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (rangeWidthDp >= 58.dp) {
                                            Text(
                                                "${"%.1f".format(java.util.Locale.US, (endSec - startSec).coerceAtLeast(0f))}s",
                                                color = Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                val x = (handleWPx + playFrac * usableWidthPx).toInt().coerceIn(0, (trackWidthPx - 4f).toInt().coerceAtLeast(0))
                                                androidx.compose.ui.unit.IntOffset(x, 0)
                                            }
                                            .width(2.dp)
                                            .height(50.dp)
                                            .background(Color.White)
                                    )
                                    val startHandleX = (startPx - handleWPx).coerceIn(0f, (trackWidthPx - handleWPx * 2f).coerceAtLeast(0f))
                                    Box(
                                        modifier = Modifier
                                            .offset { androidx.compose.ui.unit.IntOffset(startHandleX.toInt(), 0) }
                                            .width(handleW)
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                                            .background(Color(0xFFF43F5E))
                                            .pointerInput(maxSec, usableWidthPx) {
                                                detectHorizontalDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    previewingClip = false
                                                    val deltaSec = (dragAmount / usableWidthPx) * latestWinSpan
                                                    val nextS = (latestStartSec + deltaSec).coerceIn(0f, (latestEndSec - 5f).coerceAtLeast(0f))
                                                    startSec = nextS
                                                    activeExoPlayer?.seekTo((nextS * 1000).toLong())
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Drag start", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    val endHandleX = endPx.coerceIn(startHandleX + handleWPx, (trackWidthPx - handleWPx).coerceAtLeast(0f))
                                    Box(
                                        modifier = Modifier
                                            .offset { androidx.compose.ui.unit.IntOffset(endHandleX.toInt(), 0) }
                                            .width(handleW)
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp))
                                            .background(Color(0xFFF43F5E))
                                            .pointerInput(maxSec, usableWidthPx) {
                                                detectHorizontalDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    previewingClip = false
                                                    val deltaSec = (dragAmount / usableWidthPx) * latestWinSpan
                                                    val nextE = (latestEndSec + deltaSec).coerceIn((latestStartSec + 5f).coerceAtMost(maxSec), maxSec)
                                                    endSec = nextE
                                                    activeExoPlayer?.seekTo((nextE * 1000).toLong())
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Drag end", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(fmtSecDec(winStartSec), color = Color(0xFF71717A), fontSize = 10.sp)
                                    Text("Drag handles to adjust (${"%.1f".format(java.util.Locale.US, (endSec - startSec).coerceAtLeast(0f))}s)", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                    Text(fmtSecDec(winEndSec), color = Color(0xFF71717A), fontSize = 10.sp)
                                }

                                // Clip Duration Presets
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(15, 30, 45, 60).forEach { preset ->
                                        val selected = kotlin.math.abs(clipLen - preset) <= 1
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) Color(0xFFF43F5E) else Color(0xFF18181F))
                                                .clickable {
                                                    previewingClip = false
                                                    endSec = (startSec + preset).coerceAtMost(maxSec)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "${preset} sec",
                                                color = Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Preview + Continue Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF18181F))
                                            .clickable {
                                                val p = activeExoPlayer
                                                if (previewingClip) {
                                                    previewingClip = false
                                                    p?.playWhenReady = false
                                                } else if (p != null) {
                                                    p.seekTo((startSec * 1000).toLong())
                                                    p.playWhenReady = true
                                                    previewingClip = true
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Preview selection", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(if (previewingClip) "Playing selected clip" else "Watch your selected clip", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                        }
                                        Icon(
                                            imageVector = if (previewingClip) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Preview",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Button(
                                        enabled = validRange,
                                        onClick = { momentStep = 1 },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Continue ->", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                // ── STEP 2: MOMENT STUDIO (DRAFT + CAPTION + EMOJIS + PUBLISH) ──
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.clickable { momentStep = 0 }
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                                        Text("Moment Studio", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(Color(0xFF064E3B))
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text("Draft", color = Color(0xFF34D399), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close",
                                            tint = Color(0xFF9CA3AF),
                                            modifier = Modifier.size(18.dp).clickable {
                                                previewingClip = false
                                                showShareMomentDialog = false
                                            }
                                        )
                                    }
                                }

                                // Clip summary + show title
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(anime.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${fmtSec(startSec)} – ${fmtSec(endSec)} · $clipLen seconds selected", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                                    }
                                    Text("EP ${"%02d".format(currentEpisode)}", color = Color(0xFFA1A1AA), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                // Make it yours (Reaction | Edit clip | Spoiler)
                                Text("Make it yours", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (showEmojiStrip) Color(0xFF23232A) else Color(0xFF16161C))
                                            .clickable { showEmojiStrip = !showEmojiStrip }
                                            .padding(10.dp)
                                    ) {
                                        Text("Reaction", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("Choose a vibe", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF16161C))
                                            .clickable { momentStep = 0 }
                                            .padding(10.dp)
                                    ) {
                                        Text("Edit clip", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("Trim your scene", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (momentSpoiler || momentNsfw) Color(0x33F43F5E) else Color(0xFF16161C))
                                            .clickable {
                                                momentSpoiler = !momentSpoiler
                                                if (isAdultUser) momentNsfw = momentSpoiler
                                            }
                                            .padding(10.dp)
                                    ) {
                                        Text("Spoiler", color = if (momentSpoiler) Color(0xFFF87171) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("Protect viewers", color = Color(0xFF9CA3AF), fontSize = 10.sp)
                                    }
                                }

                                if (showEmojiStrip) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("🔥", "💀", "😭", "❤️", "⚡", "👀", "🤯", "👑", "🎬", "✨").forEach { emoji ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xFF18181F))
                                                    .clickable {
                                                        if (momentCaption.length + emoji.length <= 200) {
                                                            momentCaption += emoji
                                                        }
                                                    }
                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                            ) {
                                                Text(emoji, fontSize = 15.sp)
                                            }
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF16161C))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = momentCaption,
                                        onValueChange = { if (it.length <= 200) momentCaption = it },
                                        placeholder = { Text("Write something...", fontSize = 12.sp, color = Color(0xFF71717A)) },
                                        maxLines = 2,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Public post · Visible in Zenkai Hub", color = Color(0xFF9CA3AF), fontSize = 10.5.sp)
                                        Text("${momentCaption.length}/200", color = Color(0xFF71717A), fontSize = 10.5.sp)
                                    }
                                }

                                Button(
                                    enabled = validRange && !momentBusy,
                                    onClick = {
                                        coroutineScope.launch {
                                            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                                            if (token.isNullOrBlank()) {
                                                android.widget.Toast.makeText(context, "Sign in to share moments", android.widget.Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            momentBusy = true
                                            val rawCap = momentCaption.trim()
                                            val finalCap = if (momentSpoiler && !rawCap.contains("||")) "||$rawCap||" else rawCap
                                            val res = com.nyyrox.aniverse.data.community.HubRepository.createMoment(
                                                token = token,
                                                animeId = anime.id.toString(),
                                                animeTitle = anime.title,
                                                animeCover = anime.cover.takeIf { it.isNotBlank() },
                                                episode = currentEpisode,
                                                serverId = currentProvider.id,
                                                audio = if (isDubSelected) "dub" else "sub",
                                                startMs = (startSec * 1000).toLong(),
                                                endMs = (endSec * 1000).toLong(),
                                                caption = finalCap,
                                                isNsfw = isAdultUser && momentNsfw
                                            )
                                            momentBusy = false
                                            res.onSuccess {
                                                previewingClip = false
                                                android.widget.Toast.makeText(context, "Moment published to Zenkai Hub!", android.widget.Toast.LENGTH_SHORT).show()
                                                showShareMomentDialog = false
                                            }.onFailure { err ->
                                                android.widget.Toast.makeText(context, err.message ?: "Failed to share moment", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                ) {
                                    Text(if (momentBusy) "Publishing..." else "Publish Moment", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Embed mode Zenkai Player switch
                    if (isEmbedModeActive || playInZenkaiPlayer) {
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(playerSurface)
                                .border(1.dp, playerBorder, RoundedCornerShape(12.dp))
                                .clickable { toggleZenkaiPlayer() }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isSniffingStream) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = playerTextPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playInZenkaiPlayer) Icons.Default.OpenInBrowser else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = playerTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            isSniffingStream -> "Extracting stream…"
                                            playInZenkaiPlayer -> "Back to embed player"
                                            else -> "Play in Zenkai Player"
                                        },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = playerTextPrimary
                                    )
                                    Text(
                                        text = if (playInZenkaiPlayer) "Return to the web player" else "Native player · ad-free",
                                        fontSize = 11.5.sp,
                                        color = playerTextMuted
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = playerTextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        val renderOfflineBanner: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (isCurrentEpDownloaded && downloadedEpInfo != null) {
                item(key = "offline_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(playerSurface)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = if (isPlayingOffline) Color(0xFF4ADE80) else playerTextPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isPlayingOffline) "Playing offline copy" else "Offline copy available",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = playerTextPrimary
                            )
                        }
                        Text(
                            text = if (isPlayingOffline) "Switch to online" else "Switch to offline",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = playerTextPrimary,
                            modifier = Modifier.clickable { playOfflineMode = !isPlayingOffline }
                        )
                    }
                }
            }
        }

        val renderEpisodesSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (isMovie) {
                item(key = "movie-section-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = if (useTabletSplitLayout) 20.dp else 28.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Movie",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = playerTextPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${anime.duration ?: 100} min",
                            fontSize = 14.sp,
                            color = playerTextMuted
                        )
                    }
                }
                item(key = "movie-item") {
                    val movieStill = tmdbEpisodes[1]?.stillUrl?.takeIf { it.isNotBlank() } ?: anime.banner?.takeIf { it.isNotBlank() } ?: anime.cover
                    val isEpDl = isCurrentEpDownloaded
                    val isEpDling = isCurrentEpDownloading
                    PlayerEpisodeRow(
                        episode = 1,
                        title = customEpName ?: anime.displayTitle,
                        still = movieStill,
                        durationLabel = "${anime.duration ?: 100} min",
                        isSelected = true,
                        isDownloaded = isEpDl,
                        isDownloading = isEpDling,
                        downloadProgress = activeAnimeTasks["${anime.id}:1"]?.progress?.let { it / 100f },
                        isFiller = false,
                        isMixed = false,
                        onDownload = {
                            if (!isEpDl && !isEpDling) {
                                targetDownloadEpisode = 1
                                targetDownloadTitle = customEpName ?: anime.displayTitle
                                targetDownloadRange = null
                                showDownloadOptionsSheet = true
                            } else if (isEpDl) {
                                android.widget.Toast.makeText(context, "Movie is already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        onClick = { /* already playing movie */ },
                        isMovie = true,
                        overview = currentEpInfo?.overview?.takeIf { it.isNotBlank() } ?: anime.description
                    )
                }
            } else {
                val curStart = selectedPage * pageSize + 1
                val curEnd = minOf(curStart + pageSize - 1, maxEpisode)
                val episodeNumbers = (curStart..curEnd).toList()

                item(key = "ep-toolbar") {
                    var rangeMenuOpen by remember { mutableStateOf(false) }
                    var moreMenuOpen by remember { mutableStateOf(false) }
                    val rangeLabels = remember(pageCount, pageSize, maxEpisode) {
                        List(pageCount) { p ->
                            val s = p * pageSize + 1
                            "$s–${minOf(s + pageSize - 1, maxEpisode)}"
                        }
                    }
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
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$maxEpisode",
                            fontSize = 14.sp,
                            color = playerTextMuted
                        )
                        Spacer(Modifier.weight(1f))

                        if (pageCount > 1) {
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(playerSurfaceElevated)
                                        .clickable { rangeMenuOpen = true }
                                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$curStart–$curEnd",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = playerTextPrimary
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = "Choose range",
                                        tint = playerTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = rangeMenuOpen,
                                    onDismissRequest = { rangeMenuOpen = false },
                                    modifier = Modifier.background(menuBg)
                                ) {
                                    rangeLabels.forEachIndexed { page, label ->
                                        val sel = page == selectedPage
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) playerTextPrimary else playerTextSecondary
                                                )
                                            },
                                            onClick = {
                                                selectedPage = page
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
                                contentDescription = "Toggle episode view",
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
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More",
                                    tint = playerTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = { moreMenuOpen = false },
                                modifier = Modifier.background(menuBg)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Download all",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = playerTextPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = playerTextPrimary, modifier = Modifier.size(20.dp))
                                    },
                                    onClick = {
                                        moreMenuOpen = false
                                        targetDownloadEpisode = curStart
                                        targetDownloadTitle = null
                                        targetDownloadRange = curStart..curEnd
                                        showDownloadOptionsSheet = true
                                    }
                                )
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
                            episodeNumbers.chunked(epGridColumns).forEach { rowEps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowEps.forEach { epNum ->
                                        val isCurrent = epNum == currentEpisode
                                        val isEpFiller = fillerInfo.isFiller(epNum)
                                        val isEpMixed = fillerInfo.isMixed(epNum)
                                        val activeBg = if (isDark) Color.White else Color.Black
                                        val activeFg = if (isDark) Color.Black else Color.White
                                        val inactiveBg = playerSurfaceElevated
                                        val inactiveFg = playerTextPrimary
                                        val borderColor = if (isCurrent) activeBg else playerBorder
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isCurrent) activeBg else inactiveBg)
                                                .border(if (isCurrent) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    if (partyController?.isPartyGuest == true) {
                                                        android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                                                        return@clickable
                                                    }
                                                    com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                                    currentEpisode = epNum
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$epNum",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCurrent) activeFg else inactiveFg
                                            )
                                            if (isEpFiller || isEpMixed) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(5.dp)
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isCurrent) activeFg else playerTextMuted)
                                                )
                                            }
                                        }
                                    }
                                    repeat(epGridColumns - rowEps.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(episodeNumbers, key = { it }) { epNum ->
                        val epStillInfo = tmdbEpisodes[epNum]
                        val isEpDl = remember(anime.id, epNum, downloadedAnimeList) {
                            vm.isAnimeEpisodeDownloaded(anime.id, epNum)
                        }
                        val isEpDling = remember(anime.id, epNum, activeAnimeTasks) {
                            activeAnimeTasks.containsKey("${anime.id}:$epNum")
                        }
                        PlayerEpisodeRow(
                            episode = epNum,
                            title = epStillInfo?.name,
                            still = epStillInfo?.stillUrl?.takeIf { it.isNotBlank() }
                                ?: tmdbEpisodes[1]?.stillUrl?.takeIf { it.isNotBlank() }
                                ?: anime.banner?.takeIf { it.isNotBlank() }
                                ?: anime.cover,
                            durationLabel = anime.duration?.let { "$it min" } ?: "24 min",
                            isSelected = epNum == currentEpisode,
                            isDownloaded = isEpDl,
                            isDownloading = isEpDling,
                            downloadProgress = activeAnimeTasks["${anime.id}:$epNum"]?.progress,
                            isFiller = fillerInfo.isFiller(epNum),
                            isMixed = fillerInfo.isMixed(epNum),
                            onDownload = {
                                if (!isEpDl && !isEpDling) {
                                    targetDownloadEpisode = epNum
                                    targetDownloadTitle = epStillInfo?.name
                                    targetDownloadRange = null
                                    showDownloadOptionsSheet = true
                                } else if (isEpDl) {
                                    android.widget.Toast.makeText(context, "Ep $epNum is already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            onClick = {
                                if (partyController?.isPartyGuest == true) {
                                    android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerEpisodeRow
                                }
                                com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                currentEpisode = epNum
                            },
                            overview = epStillInfo?.overview?.takeIf { it.isNotBlank() },
                            spoilerFree = isSpoilerFree
                        )
                    }
                }
                if (currentEpisode >= maxEpisode && nextSeasonRel != null) {
                    nextSeasonBannerItem(nextSeasonRel, onPlayAnime)
                }
            }
        }

        val renderCommentsSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            item(key = "comments_section") {
                Spacer(Modifier.height(18.dp))
                com.nyyrox.aniverse.ui.components.ZenkaiCommentsSection(
                    targetId = anime.id.toString(),
                    targetType = "anime",
                    targetTitle = anime.displayTitle,
                    targetPoster = anime.cover,
                    currentUserId = (vm.authState as? com.nyyrox.aniverse.data.supabase.AuthState.LoggedIn)?.userId
                        ?: vm.supabaseRepo.getCurrentUserId(),
                    tokenProvider = { vm.supabaseRepo.getAuthToken() },
                    onOpenUserProfile = { uidOrHandle -> vm.openPublicProfile(uidOrHandle) },
                    inlineEmbedded = true
                )
            }
        }

        val renderOverviewSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            item(key = "overview_section") {
                Spacer(Modifier.height(if (useTabletSplitLayout) 20.dp else 32.dp))
                PlayerOverview(
                    anime = anime,
                    episode = currentEpisode,
                    episodeName = customEpName,
                    episodeOverview = currentEpInfo?.overview,
                    isMovie = isMovie,
                    maxEpisode = maxEpisode,
                    spoilerFree = isSpoilerFree
                )
            }
        }

        val renderWatchOrderSection: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (anime.relations.isNotEmpty()) {
                item(key = "watch_order_section") {
                    PlayerWatchOrderSection(
                        relations = anime.relations,
                        onOpenRelation = { rel ->
                            val isNovel = rel.format.equals("NOVEL", ignoreCase = true) ||
                                rel.format.equals("LIGHT_NOVEL", ignoreCase = true)
                            val isManga = rel.type.equals("MANGA", ignoreCase = true) ||
                                rel.format.equals("MANGA", ignoreCase = true) ||
                                rel.format.equals("ONE_SHOT", ignoreCase = true) ||
                                rel.relationType.equals("ADAPTATION", ignoreCase = true)
                            when {
                                isNovel -> vm.openNovelDetail(rel.title, rel.title, rel.cover)
                                isManga -> vm.openMangaDetail(rel.id.toString(), rel.title, rel.cover)
                                else -> vm.openDetail(rel.id)
                            }
                        }
                    )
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
            // Status bar background strip + below/side scrollable panes (rendered behind video slot)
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
                                    renderOfflineBanner()
                                    renderCommentsSection()
                                    renderOverviewSection()
                                    renderWatchOrderSection()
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
                                renderEpisodesSection()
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
                                    renderOfflineBanner()
                                    renderEpisodesSection()
                                    renderCommentsSection()
                                    renderOverviewSection()
                                    renderWatchOrderSection()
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



    failedTaskForCurrentAnime?.let { failedTask ->
        AlertDialog(
            onDismissRequest = {
                vm.downloadManager.cancelTask(
                    com.nyyrox.aniverse.data.download.DownloadType.ANIME,
                    failedTask.animeId.toString(),
                    failedTask.episode.toString()
                )
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Download Stopped", fontWeight = FontWeight.Bold, color = c.textPrimary)
                }
            },
            text = {
                Text(
                    text = failedTask.error ?: "Download stopped on ${failedTask.providerName}. Would you like to retry or change server?",
                    color = c.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ep = failedTask.episode
                        val epTitle = failedTask.episodeTitle
                        vm.downloadManager.retryAnimeDownload(
                            anime = anime,
                            episode = ep,
                            provider = null,
                            episodeTitle = epTitle,
                            quality = failedTask.quality,
                            audio = failedTask.audio
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = OttPillShape
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry (${failedTask.providerName})", color = c.onAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val ep = failedTask.episode
                            val epTitle = failedTask.episodeTitle
                            vm.downloadManager.cancelTask(
                                com.nyyrox.aniverse.data.download.DownloadType.ANIME,
                                failedTask.animeId.toString(),
                                failedTask.episode.toString()
                            )
                            val dlQuality = failedTask.quality ?: vm.getLastDownloadQuality() ?: "Auto HD"
                            val dlAudio = failedTask.audio ?: if (isDubSelected) "English (Dub)" else "Japanese (Sub)"
                            vm.downloadAnimeEpisode(
                                anime = anime,
                                episode = ep,
                                provider = currentProvider,
                                episodeTitle = epTitle,
                                quality = dlQuality,
                                audio = dlAudio
                            )
                            android.widget.Toast.makeText(context, "Retrying Ep $ep...", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Retry with Best Server", color = c.textPrimary)
                    }
                    TextButton(
                        onClick = {
                            vm.downloadManager.cancelTask(
                                com.nyyrox.aniverse.data.download.DownloadType.ANIME,
                                failedTask.animeId.toString(),
                                failedTask.episode.toString()
                            )
                        }
                    ) {
                        Text("Dismiss", color = c.textSecondary)
                    }
                }
            },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showDownloadOptionsSheet) {
        PlayerDownloadSheetHost(
            vm = vm,
            anime = anime,
            isMovie = isMovie,
            targetDownloadEpisode = targetDownloadEpisode,
            targetDownloadTitle = targetDownloadTitle,
            targetDownloadRange = targetDownloadRange,
            currentProvider = currentProvider,
            availableDirectServers = availableDirectServers,
            isPlayingOffline = isPlayingOffline,
            selectedTmdbStreamUrl = selectedTmdbStreamUrl,
            activeStreamUrl = activeStreamUrl,
            activeDirectHeaders = activeDirectHeaders,
            tmdbMovieResult = tmdbMovieResult,
            pinnedAnimeCandidate = pinnedAnimeCandidate,
            onDismiss = {
                showDownloadOptionsSheet = false
                targetDownloadRange = null
            },
            onStartClose = {
                showDownloadOptionsSheet = false
                targetDownloadRange = null
            }
        )
    }

    if (showPageCastSheet) {
        val pageCastSub = activeDirectSubs.firstOrNull() ?: externalSubtitles.firstOrNull()
        val castReq = activeStreamUrl.takeIf { it.isNotBlank() }?.let { rawUrl ->
            com.nyyrox.aniverse.player.CastMediaRequest(
                title = anime.title,
                episodeTitle = "Episode $currentEpisode",
                posterUrl = anime.banner?.takeIf { it.isNotBlank() } ?: anime.cover,
                rawStreamUrl = rawUrl,
                headers = activeDirectHeaders,
                subtitleUrl = pageCastSub?.url,
                subtitleLabel = pageCastSub?.label ?: "Subtitles",
                isHls = isDirectStreamActive && (rawUrl.contains(".m3u8", true) || directStreamResult?.isHls == true),
                positionMs = 0L
            )
        }
        com.nyyrox.aniverse.ui.components.CastAndProxySheet(
            onDismiss = { showPageCastSheet = false },
            currentMedia = castReq
        )
    }

    if (showAnimeManualSearchDialog) {
        PlayerAnimeManualSearchDialog(
            providerName = currentProvider.name,
            query = animeManualQuery,
            onQueryChange = { animeManualQuery = it },
            isSearching = isSearchingAnimeManual,
            candidates = animeManualCandidates,
            error = animeManualError,
            onSearch = { q ->
                if (q.length < 2) {
                    animeManualError = "Enter at least 2 characters"
                    animeManualCandidates = emptyList()
                } else {
                    isSearchingAnimeManual = true
                    animeManualError = null
                    coroutineScope.launch {
                        val hits = searchCurrentAnimeSource(q)
                        isSearchingAnimeManual = false
                        animeManualCandidates = hits
                        if (hits.isEmpty()) animeManualError = "No results found on ${currentProvider.name}"
                    }
                }
            },
            onPickCandidate = ::pickAnimeManualCandidate,
            onDismiss = { showAnimeManualSearchDialog = false }
        )
    }
}

@Composable
private fun PlayerWatchPartyEffects(
    vm: MainViewModel,
    animeId: Int,
    animeTitle: String,
    partyRoomId: String?,
    hostPartyOnStart: Boolean,
    partyController: com.nyyrox.aniverse.party.WatchPartyController?,
    onPartyControllerChange: (com.nyyrox.aniverse.party.WatchPartyController?) -> Unit,
    isPartyBusy: Boolean,
    onPartyBusyChange: (Boolean) -> Unit,
    showPartySheet: Boolean,
    onShowPartySheetChange: (Boolean) -> Unit,
    partyPinnedServerKey: String?,
    onPartyPinnedServerKeyChange: (String?) -> Unit,
    currentEpisode: Int,
    onCurrentEpisodeChange: (Int) -> Unit,
    currentServerType: com.nyyrox.aniverse.data.extractor.ServerType?,
    currentProviderId: String,
    isDubSelected: Boolean,
    onIsDubSelectedChange: (Boolean) -> Unit,
    selectedTmdbDub: String?,
    onSelectedTmdbDubChange: (String?) -> Unit,
    onIsAutoServerChange: (Boolean) -> Unit,
    tmdbMovieResult: com.nyyrox.aniverse.data.movie.MovieStreamResult?,
    activeInternalAudioTrack: com.nyyrox.aniverse.party.AudioTrackRef?,
    hasMultiAudioInPlayer: Boolean,
    isDirectStreamLoading: Boolean,
    directStreamResult: com.nyyrox.aniverse.data.extractor.DirectStreamResult?,
    loadingTargetServerKey: String?,
    resolveServerTypeForKey: (String) -> com.nyyrox.aniverse.data.extractor.ServerType?,
    activeCanonicalServerKey: () -> String,
    loadUnifiedDirectStream: (
        requestedServerKey: String?,
        targetDub: Boolean,
        tmdbDubOverride: String?,
        strictServer: Boolean,
        targetEpisode: Int
    ) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val currentProfile = vm.userProfile
    val myUserId = (vm.authState as? com.nyyrox.aniverse.data.supabase.AuthState.LoggedIn)?.userId
        ?: currentProfile.id?.takeIf { it.isNotBlank() && it != "guest" }
    val partyUser = remember(currentProfile, myUserId) {
        val uname = currentProfile.username.ifBlank { "Otaku" }
        val dname = currentProfile.displayName.ifBlank { uname }
        com.nyyrox.aniverse.party.PartyUser(
            id = myUserId,
            username = uname,
            displayName = dname,
            avatar = currentProfile.avatarUrl.takeIf { it.isNotBlank() },
            effectId = currentProfile.textEffectId,
            fontId = currentProfile.equippedFontStyle,
            colorId = currentProfile.nameColor
        )
    }

    val liveHostState by androidx.compose.runtime.rememberUpdatedState(
        com.nyyrox.aniverse.party.HostState(
            episode = currentEpisode,
            server = activeCanonicalServerKey(),
            audio = if (isDubSelected) "dub" else "sub",
            dub = selectedTmdbDub ?: tmdbMovieResult?.dubs?.firstOrNull { it.selected }?.id,
            audioTrack = activeInternalAudioTrack,
            isMultiAudioStream = hasMultiAudioInPlayer,
            isLoadingStream = isDirectStreamLoading,
        )
    )

    val latestCurrentEpisode by androidx.compose.runtime.rememberUpdatedState(currentEpisode)
    val latestIsDubSelected by androidx.compose.runtime.rememberUpdatedState(isDubSelected)
    val latestDirectStreamResult by androidx.compose.runtime.rememberUpdatedState(directStreamResult)
    val latestIsDirectStreamLoading by androidx.compose.runtime.rememberUpdatedState(isDirectStreamLoading)
    val latestHasMultiAudio by androidx.compose.runtime.rememberUpdatedState(hasMultiAudioInPlayer)
    val latestSelectedTmdbDub by androidx.compose.runtime.rememberUpdatedState(selectedTmdbDub)
    val latestLoadingTargetServerKey by androidx.compose.runtime.rememberUpdatedState(loadingTargetServerKey)

    LaunchedEffect(partyRoomId) {
        if (!partyRoomId.isNullOrBlank() && partyController == null) {
            onPartyBusyChange(true)
            try {
                val ctrl = com.nyyrox.aniverse.party.WatchPartyController.join(
                    scope = coroutineScope,
                    cfg = com.nyyrox.aniverse.party.AniverseSupabaseConfig,
                    user = partyUser,
                    roomId = partyRoomId,
                    animeId = animeId,
                    current = { liveHostState }
                )
                onPartyControllerChange(ctrl)
            } catch (e: Exception) {
                android.util.Log.e("PlayerScreen", "Failed to join watch party", e)
            } finally {
                onPartyBusyChange(false)
            }
        }
    }

    LaunchedEffect(hostPartyOnStart) {
        if (hostPartyOnStart && partyController == null) {
            onPartyBusyChange(true)
            try {
                val ctrl = com.nyyrox.aniverse.party.WatchPartyController.host(
                    scope = coroutineScope,
                    cfg = com.nyyrox.aniverse.party.AniverseSupabaseConfig,
                    user = partyUser,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    current = { liveHostState }
                )
                onPartyControllerChange(ctrl)
            } catch (e: Exception) {
                android.util.Log.e("PlayerScreen", "Failed to host watch party", e)
            } finally {
                onPartyBusyChange(false)
            }
        }
    }

    LaunchedEffect(partyController) {
        val ctrl = partyController ?: return@LaunchedEffect

        if (!ctrl.isHost) {
            onIsAutoServerChange(false)
            val initEp = ctrl.initialEpisode.takeIf { it >= 1 } ?: latestCurrentEpisode
            if (initEp != latestCurrentEpisode) {
                onCurrentEpisodeChange(initEp)
            }
            val initAudio = ctrl.initialAudio
            val targetDub = if (initAudio == "dub") true else if (initAudio == "sub") false else latestIsDubSelected
            onIsDubSelectedChange(targetDub)
            val rawInitServer = com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(ctrl.initialServer)
                .takeIf { it.isNotBlank() }
            val initServer = rawInitServer?.takeIf { resolveServerTypeForKey(it) != null }
            onPartyPinnedServerKeyChange(initServer)
            loadUnifiedDirectStream(
                initServer,
                targetDub,
                latestSelectedTmdbDub,
                initServer != null,
                initEp
            )
        } else if (currentServerType == null && !isDirectStreamLoading) {
            loadUnifiedDirectStream(
                null,
                latestIsDubSelected,
                null,
                false,
                latestCurrentEpisode
            )
        }

        ctrl.onEpisode = { ep ->
            if (ep >= 1 && ep != latestCurrentEpisode) {
                onCurrentEpisodeChange(ep)
                if (!ctrl.isHost) {
                    val srv = partyPinnedServerKey ?: activeCanonicalServerKey().takeIf { it.isNotBlank() }
                    loadUnifiedDirectStream(
                        srv,
                        latestIsDubSelected,
                        latestSelectedTmdbDub,
                        srv != null,
                        ep
                    )
                }
            }
        }
        ctrl.onServer = { srvId ->
            val canon = com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(srvId)
            val usableCanon = canon.takeIf { resolveServerTypeForKey(it) != null }
            if (usableCanon != null) {
                onPartyPinnedServerKeyChange(usableCanon)
                onIsAutoServerChange(false)
                val currentlyLoadingCanon = latestLoadingTargetServerKey?.let {
                    com.nyyrox.aniverse.party.WatchPartyController.canonicalServerKey(it)
                }
                val alreadyOnTarget = usableCanon == activeCanonicalServerKey() ||
                    (latestIsDirectStreamLoading && usableCanon == currentlyLoadingCanon)
                val loadNeeded = !alreadyOnTarget || (latestDirectStreamResult == null && !latestIsDirectStreamLoading)
                if (loadNeeded) {
                    loadUnifiedDirectStream(
                        usableCanon,
                        latestIsDubSelected,
                        latestSelectedTmdbDub,
                        true,
                        latestCurrentEpisode
                    )
                }
            }
        }
        ctrl.onDub = { dub ->
            if (dub != latestIsDubSelected) {
                onIsDubSelectedChange(dub)
                val srv = partyPinnedServerKey ?: activeCanonicalServerKey().takeIf { it.isNotBlank() }
                if (!latestHasMultiAudio || latestDirectStreamResult == null) {
                    loadUnifiedDirectStream(
                        srv,
                        dub,
                        latestSelectedTmdbDub,
                        srv != null,
                        latestCurrentEpisode
                    )
                }
            }
        }
        ctrl.onDubId = { dubId ->
            if (dubId.isNotBlank() && dubId != latestSelectedTmdbDub) {
                onSelectedTmdbDubChange(dubId)
                val srv = partyPinnedServerKey?.takeIf { resolveServerTypeForKey(it) != null }
                if (srv != null && !latestHasMultiAudio) {
                    loadUnifiedDirectStream(
                        srv,
                        latestIsDubSelected,
                        dubId,
                        true,
                        latestCurrentEpisode
                    )
                }
            }
        }
        ctrl.onAudioTrack = { track ->
            val inferred = com.nyyrox.aniverse.party.PartySync.inferAudioModeFromTrack(track)
            if (!latestHasMultiAudio && inferred != null) {
                val wantDub = inferred == "dub"
                if (wantDub != latestIsDubSelected) {
                    onIsDubSelectedChange(wantDub)
                    val srv = partyPinnedServerKey ?: activeCanonicalServerKey().takeIf { it.isNotBlank() }
                    loadUnifiedDirectStream(
                        srv,
                        wantDub,
                        latestSelectedTmdbDub,
                        srv != null,
                        latestCurrentEpisode
                    )
                }
            }
        }
    }

    LaunchedEffect(currentEpisode) {
        if (partyController?.isHost == true) {
            partyController?.localEpisode(currentEpisode)
        }
    }
    LaunchedEffect(partyController, currentServerType, currentProviderId, directStreamResult?.serverId, isDirectStreamLoading) {
        if (partyController?.isHost == true && !isDirectStreamLoading) {
            val srv = activeCanonicalServerKey()
            if (srv.isNotBlank()) {
                partyController?.localServer(srv)
            }
        }
    }
    LaunchedEffect(isDubSelected) {
        if (partyController?.isHost == true) {
            partyController?.localAudio(isDubSelected)
        }
    }
    LaunchedEffect(selectedTmdbDub) {
        if (partyController?.isHost == true) {
            partyController?.localDub(selectedTmdbDub)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            partyController?.destroy()
            onPartyControllerChange(null)
        }
    }

    com.nyyrox.aniverse.party.WatchPartyVoiceBridge(partyController)

    if (showPartySheet) {
        com.nyyrox.aniverse.party.PartySheet(
            party = partyController,
            busy = isPartyBusy,
            onStart = {
                onPartyBusyChange(true)
                coroutineScope.launch {
                    try {
                        val ctrl = com.nyyrox.aniverse.party.WatchPartyController.host(
                            scope = coroutineScope,
                            cfg = com.nyyrox.aniverse.party.AniverseSupabaseConfig,
                            user = partyUser,
                            animeId = animeId,
                            animeTitle = animeTitle,
                            current = { liveHostState }
                        )
                        onPartyControllerChange(ctrl)
                    } catch (e: Exception) {
                        android.util.Log.e("PlayerScreen", "Failed to host watch party", e)
                    } finally {
                        onPartyBusyChange(false)
                    }
                }
            },
            onLeave = {
                val ctrl = partyController
                if (ctrl != null && ctrl.isHost) {
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        com.nyyrox.aniverse.party.WatchRoomRepository.deleteWatchRoom(ctrl.roomId)
                    }
                }
                partyController?.destroy()
                onPartyControllerChange(null)
                onShowPartySheetChange(false)
            },
            onDismiss = { onShowPartySheetChange(false) }
        )
    }
}

@Composable
private fun PlayerDownloadSheetHost(
    vm: MainViewModel,
    anime: Anime,
    isMovie: Boolean,
    targetDownloadEpisode: Int,
    targetDownloadTitle: String?,
    targetDownloadRange: IntRange?,
    currentProvider: com.nyyrox.aniverse.data.Provider,
    availableDirectServers: List<com.nyyrox.aniverse.data.Provider>,
    isPlayingOffline: Boolean,
    selectedTmdbStreamUrl: String?,
    activeStreamUrl: String,
    activeDirectHeaders: Map<String, String>,
    tmdbMovieResult: com.nyyrox.aniverse.data.movie.MovieStreamResult?,
    pinnedAnimeCandidate: com.nyyrox.aniverse.data.movie.MovieManualCandidate?,
    onDismiss: () -> Unit,
    onStartClose: () -> Unit
) {
    val context = LocalContext.current
    val animeHintHolder = remember {
        object {
            var value: com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint? = null
        }
    }
    val activePlayingDownloadUrl = when {
        isPlayingOffline -> null
        selectedTmdbStreamUrl?.startsWith("http", ignoreCase = true) == true -> selectedTmdbStreamUrl
        activeStreamUrl.startsWith("http", ignoreCase = true) -> activeStreamUrl
        else -> null
    }
    DownloadAnimeOptionsSheet(
        anime = anime,
        episode = targetDownloadEpisode,
        episodeTitle = targetDownloadTitle ?: if (isMovie) anime.displayTitle else null,
        episodesRange = targetDownloadRange,
        initialProvider = currentProvider,
        availableDirectServers = availableDirectServers,
        initialStreamUrl = activePlayingDownloadUrl,
        initialHeaders = activeDirectHeaders,
        initialStreams = tmdbMovieResult?.streams,
        initialPinnedCandidate = pinnedAnimeCandidate,
        onSelectionHint = { animeHintHolder.value = it },
        onDismiss = onDismiss,
        onStartDownload = { provider, quality, audio, selectedSubLangs, exportTo ->
            onStartClose()
            vm.downloadAnimeEpisode(
                anime = anime,
                episode = targetDownloadEpisode,
                provider = provider,
                episodeTitle = targetDownloadTitle,
                quality = quality,
                audio = audio,
                selectedSubtitleLanguages = selectedSubLangs,
                exportTo = exportTo,
                selectionHint = animeHintHolder.value
            )
            android.widget.Toast.makeText(
                context,
                "Queued ${if (isMovie) "Movie" else "Ep $targetDownloadEpisode"} for download ($quality - $audio)",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        },
        onStartBatchDownload = { eps, provider, quality, audio, selectedSubLangs, exportTo ->
            onStartClose()
            vm.downloadAnimeEpisodes(
                anime = anime,
                episodes = eps,
                provider = provider,
                quality = quality,
                audio = audio,
                selectedSubtitleLanguages = selectedSubLangs,
                exportTo = exportTo,
                selectionHint = animeHintHolder.value
            )
            android.widget.Toast.makeText(
                context,
                "Queued ${eps.size} episodes for download ($quality - $audio)",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    )
}

@Composable
private fun PlayerAnimeManualSearchDialog(
    providerName: String,
    query: String,
    onQueryChange: (String) -> Unit,
    isSearching: Boolean,
    candidates: List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>,
    error: String?,
    onSearch: (String) -> Unit,
    onPickCandidate: (com.nyyrox.aniverse.data.movie.MovieManualCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141418),
        titleContentColor = Color.White,
        title = {
            Text("Search $providerName", fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        label = { Text("Search title", fontSize = 12.sp) },
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable(enabled = !isSearching) { onSearch(query.trim()) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                        } else {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (!error.isNullOrBlank()) {
                    Text(error, color = Color(0xFFA1A1AA), fontSize = 12.sp)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidates.forEach { cand ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable { onPickCandidate(cand) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (cand.posterUrl.startsWith("http")) {
                                AsyncImage(
                                    model = cand.posterUrl,
                                    contentDescription = null,
                                    modifier = Modifier.width(38.dp).height(54.dp).clip(RoundedCornerShape(6.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cand.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(cand.year?.toString(), cand.type.uppercase()).joinToString(" · ")
                                if (meta.isNotBlank()) Text(meta, color = Color(0xFFA1A1AA), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
        }
    )
}

@Composable
private fun GlassmorphicControlChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeAccent: Color = Color.White
) {
    val bgColor = if (isActive) Color.White else Color(0x18FFFFFF)
    val borderColor = if (isActive) Color.White else Color(0x28FFFFFF)
    val contentColor = if (isActive) Color.Black else Color(0xFFCAD5E2)

    Row(
        modifier = modifier
            .clip(OttPillShape)
            .background(bgColor)
            .border(1.dp, borderColor, OttPillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
        }

        Spacer(Modifier.width(4.dp))

        // Clean indicator dot
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isActive) Color.Black else Color(0x35FFFFFF))
        )
    }
}


// ───────── Player UI helpers (theme-aware: LocalAppColors + LocalIsDark, light and dark) ─────────

/**
 * Glass surface kept for other screens. [backdrop] == null means glass is off: a flat themed surface is drawn instead.
 * The player page itself no longer wraps content in this (no cards); it's only for callers that still want a panel.
 */
@Composable
fun Modifier.playerGlass(backdrop: Any? = null, radius: Dp = 22.dp): Modifier {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(c.surface)
        .border(1.dp, c.glass.border, shape)
}

/**
 * PlayerAmbientArt kept as a no-op to eliminate gradients, blurred artwork blobs, and color bleeding.
 */
@Composable
fun PlayerAmbientArt(layer: Any? = null, model: Any? = null, modifier: Modifier = Modifier) {
    // Intentionally no-op: pure black & white design with no artwork blur or gradients
}

/** Glass pill button (circle when [circle]); flat pill with spring press when glass is off. [active] = solid accent. */
@Composable
fun PlayerGlassButton(
    backdrop: Any? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    circle: Boolean = false,
    active: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = LocalIsDark.current
    val sized = if (circle) modifier.width(height) else modifier
    val pad = if (circle) PaddingValues(0.dp) else PaddingValues(horizontal = 14.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "btnPress"
    )
    val activeBg = if (isDark) Color.White else Color.Black
    val inactiveBg = if (isDark) Color(0xFF18181B) else Color(0xFFF4F4F5)
    val borderCol = if (active) activeBg else (if (isDark) Color(0x26FFFFFF) else Color(0x18000000))
    Row(
        modifier = sized
            .height(height)
            .zenkaiFocus(CircleShape, scaleOnFocus = 1.06f, interactionSource = source)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (active) activeBg else inactiveBg)
            .border(1.dp, borderCol, CircleShape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        content = content
    )
}

/** Round tactile action button with a caption underneath. High contrast monochrome style. */
@Composable
private fun PlayerMonochromeAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    isDark: Boolean = true,
    icon: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "btnScale"
    )

    val activeBg = if (isDark) Color.White else Color.Black
    val activeFg = if (isDark) Color.Black else Color.White
    val inactiveBg = if (isDark) Color(0xFF141416) else Color(0xFFF4F4F5)
    val inactiveFg = if (isDark) Color.White else Color.Black
    val borderColor = if (active) activeBg else (if (isDark) Color(0x26FFFFFF) else Color(0x1C000000))

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.3f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .zenkaiFocus(CircleShape, scaleOnFocus = 1.08f, interactionSource = interactionSource)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(if (active) activeBg else inactiveBg)
                .border(1.dp, borderColor, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            icon(if (active) activeFg else inactiveFg)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) (if (isDark) Color.White else Color.Black) else (if (isDark) Color(0xFFA1A1AA) else Color(0xFF71717A)),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PlayerAction(
    label: String,
    backdrop: Any? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val isDark = LocalIsDark.current
    PlayerMonochromeAction(
        label = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        active = active,
        isDark = isDark,
        icon = icon
    )
}

/** Crisp monochrome metadata badge. */
@Composable
private fun MonochromeBadge(
    text: String,
    isDark: Boolean,
    outlined: Boolean = false
) {
    val bg = if (outlined) Color.Transparent else (if (isDark) Color(0xFF18181B) else Color(0xFFF4F4F5))
    val fg = if (isDark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    val border = if (isDark) Color(0x28FFFFFF) else Color(0x20000000)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            color = fg,
            maxLines = 1
        )
    }
}

/** Pure black & white segmented control. */
@Composable
private fun MonochromeSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    disabledLabels: Set<String> = emptySet(),
    onDisabledClick: (String) -> Unit = {},
    isDark: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp
) {
    val containerBg = if (isDark) Color(0xFF121212) else Color(0xFFF2F2F2)
    val containerBorder = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    val activeBg = if (isDark) Color.White else Color.Black
    val activeFg = if (isDark) Color.Black else Color.White
    val inactiveFg = if (isDark) Color(0xFFA3A3A3) else Color(0xFF525252)

    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(containerBg)
            .border(1.dp, containerBorder, RoundedCornerShape(22.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val isDisabled = disabledLabels.contains(label)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(19.dp))
                    .then(
                        if (isDisabled) {
                            Modifier
                                .background(if (selected) activeBg.copy(alpha = 0.2f) else Color.Transparent)
                                .alpha(0.38f)
                                .clickable { onDisabledClick(label) }
                        } else {
                            Modifier
                                .background(if (selected) activeBg else Color.Transparent)
                                .clickable { onSelected(i) }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isDisabled -> if (isDark) Color(0xFF737373) else Color(0xFFA3A3A3)
                        selected -> activeFg
                        else -> inactiveFg
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlayerSegmented(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    disabledLabels: Set<String> = emptySet(),
    onDisabledClick: (String) -> Unit = {},
    backdrop: Any? = null,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    val isDark = LocalIsDark.current
    MonochromeSegmentedControl(
        labels = labels,
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        disabledLabels = disabledLabels,
        onDisabledClick = onDisabledClick,
        isDark = isDark,
        modifier = modifier,
        height = height
    )
}

@Composable
internal fun Hairline(modifier: Modifier = Modifier) {
    val isDark = LocalIsDark.current
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(if (isDark) Color(0x1AFFFFFF) else Color(0x14000000))
    )
}

@Composable
internal fun SectionLabel(text: String) {
    val isDark = LocalIsDark.current
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.3.sp,
        color = if (isDark) Color(0xFF71717A) else Color(0xFF71717A)
    )
}

/** Single-line chip. */
@Composable
fun TagChip(
    text: String,
    fg: Color,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier,
    dot: Boolean = false
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.8.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (dot) Box(Modifier.size(5.dp).clip(CircleShape).background(fg))
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Monochrome filler/mixed tag. No gradients or colors. */
@Composable
fun FillerTag(isMixed: Boolean, modifier: Modifier = Modifier) {
    val isDark = LocalIsDark.current
    val fg = if (isDark) Color.White else Color.Black
    val border = if (isDark) Color(0x35FFFFFF) else Color(0x25000000)
    if (isMixed) {
        TagChip("MIXED", fg, Color.Transparent, border, modifier, dot = true)
    } else {
        TagChip("FILLER", fg, Color.Transparent, border, modifier, dot = true)
    }
}

@Composable
private fun Equalizer(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(420, 560, 360).forEachIndexed { i, ms ->
            val h by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar$i"
            )
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Flat episode row: 16:9 thumbnail, title, overview, tags and a trailing download state,
 * separated by a hairline. Zero gradients, pure black and white.
 */
@Composable
fun PlayerEpisodeRow(
    episode: Int,
    title: String?,
    still: Any?,
    durationLabel: String,
    isSelected: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float?,
    isFiller: Boolean,
    isMixed: Boolean,
    onDownload: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glass: Boolean = true,
    overview: String? = null, // kept for API compatibility; synopsis now lives in the Overview section
    isMovie: Boolean = false,
    spoilerFree: Boolean = false
) {
    val isDark = LocalIsDark.current
    val textPrimary = if (isDark) Color.White else Color(0xFF0A0A0A)
    val textMuted = Color(0xFF737373)
    val borderCol = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    val accent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
    val rowBg = if (isSelected) (if (isDark) Color(0x0FFFFFFF) else Color(0x0A000000)) else Color.Transparent
    val hideSpoilers = spoilerFree && !isMovie
    val thumbBlurMod = if (hideSpoilers) {
        Modifier.blur(8.dp, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)
    } else {
        Modifier
    }
    val titleBlurMod = if (hideSpoilers) {
        Modifier
            .blur(5.dp, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
            .then(
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) Modifier.alpha(0.08f)
                else Modifier.alpha(0.72f)
            )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            // Crimson accent bar replaces the NOW PLAYING badge
            .drawBehind {
                if (isSelected) {
                    drawRect(color = accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                }
            }
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(120.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDark) Color(0xFF1C1C1C) else Color(0xFFEFEFEF))
        ) {
            AsyncImage(
                model = still,
                contentDescription = "Episode $episode",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(thumbBlurMod)
            )
            if (hideSpoilers) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Color.Black.copy(
                                alpha = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) 0.55f else 0.10f
                            )
                        )
                )
            }
            if (!isMovie) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$episode",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            if (isSelected) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Equalizer(accent, Modifier.width(14.dp))
                }
            }
            if (isDownloading && downloadProgress != null) {
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    color = accent,
                    trackColor = Color(0x44FFFFFF)
                )
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title?.takeIf { it.isNotBlank() } ?: "Episode $episode",
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = titleBlurMod
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = durationLabel,
                    fontSize = 12.sp,
                    color = textMuted
                )
                if (isFiller) {
                    TagChip(text = "FILLER", fg = textPrimary, bg = Color.Transparent, border = borderCol)
                } else if (isMixed) {
                    TagChip(text = "MIXED", fg = textPrimary, bg = Color.Transparent, border = borderCol)
                }
            }
        }

        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onDownload),
            contentAlignment = Alignment.Center
        ) {
            when {
                isDownloaded -> Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Downloaded",
                    tint = textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                isDownloading -> CircularProgressIndicator(
                    progress = { (downloadProgress ?: 0f).coerceIn(0.05f, 1f) },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = accent,
                    trackColor = borderCol
                )
                else -> Icon(
                    Icons.Default.Download,
                    contentDescription = "Download episode $episode",
                    tint = textMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** Overview tab: what's playing, the show's facts, genres and synopsis. Pure monochrome styling. */
private fun findNextSeasonRelation(
    relations: List<com.nyyrox.aniverse.data.MediaRelation>
): com.nyyrox.aniverse.data.MediaRelation? = relations.firstOrNull { rel ->
    rel.type.equals("ANIME", ignoreCase = true) &&
        rel.relationType.equals("SEQUEL", ignoreCase = true) &&
        !rel.status.equals("NOT_YET_RELEASED", ignoreCase = true) &&
        !rel.status.equals("CANCELLED", ignoreCase = true)
}

private fun androidx.compose.foundation.lazy.LazyListScope.nextSeasonBannerItem(
    nextSeasonRel: com.nyyrox.aniverse.data.MediaRelation,
    onPlayAnime: (Int, Int) -> Unit
) {
    item(key = "next_season_banner") {
        PlayerNextSeasonCard(
            title = nextSeasonRel.displayTitle,
            subtitle = listOfNotNull(
                nextSeasonRel.format?.takeIf { it.isNotBlank() },
                nextSeasonRel.episodes?.let { "$it eps" }
            ).joinToString(" · ").ifBlank { "Next Season" },
            coverUrl = nextSeasonRel.cover,
            buttonLabel = "Play Next Season",
            onClick = { onPlayAnime(nextSeasonRel.id, 1) }
        )
    }
}

@Composable
internal fun PlayerNextSeasonCard(
    title: String,
    subtitle: String,
    coverUrl: String?,
    buttonLabel: String = "Play Next Season",
    onClick: () -> Unit
) {
    val isDark = LocalIsDark.current
    val surfaceElevated = if (isDark) Color(0xFF141418) else Color(0xFFF4F4F5)
    val borderCol = if (isDark) Color(0x28FFFFFF) else Color(0x1F000000)
    val textPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val textSecondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val accent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceElevated)
            .border(1.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(46.dp)
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE4E4E7))
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "SEASON ENDED · UP NEXT",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = accent
            )
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(accent)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = buttonLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
internal fun PlayerWatchOrderSection(
    relations: List<com.nyyrox.aniverse.data.MediaRelation>,
    onOpenRelation: (com.nyyrox.aniverse.data.MediaRelation) -> Unit
) {
    if (relations.isEmpty()) return
    val isDark = LocalIsDark.current
    val textPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val textSecondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val surfaceElevated = if (isDark) Color(0xFF18181B) else Color(0xFFE4E4E7)
    val borderCol = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)

    val prequels = remember(relations) { relations.filter { it.relationType.equals("PREQUEL", ignoreCase = true) } }
    val sequels = remember(relations) { relations.filter { it.relationType.equals("SEQUEL", ignoreCase = true) } }
    val adaptations = remember(relations) {
        relations.filter { it.relationType.equals("ADAPTATION", ignoreCase = true) || it.relationType.equals("SOURCE", ignoreCase = true) }
    }
    val others = remember(relations) { relations.filter { it !in prequels && it !in sequels && it !in adaptations } }
    val groups = remember(prequels, sequels, adaptations, others) {
        listOf(
            "PREQUEL · WATCH BEFORE" to prequels,
            "SEQUEL · WATCH NEXT" to sequels,
            "SOURCE & ADAPTATION" to adaptations,
            "SIDE STORIES & RELATED" to others
        ).filter { it.second.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Hairline()
        Spacer(Modifier.height(6.dp))
        SectionLabel("WATCH ORDER")
        groups.forEach { (groupTitle, list) ->
            Text(
                text = groupTitle,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = textSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
            list.forEach { rel ->
                val isNotReleased = rel.status.equals("NOT_YET_RELEASED", ignoreCase = true)
                val badge = rel.format?.takeIf { it.isNotBlank() } ?: rel.type
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(surfaceElevated.copy(alpha = 0.65f))
                        .border(0.8.dp, borderCol, RoundedCornerShape(10.dp))
                        .clickable { onOpenRelation(rel) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = rel.cover,
                        contentDescription = rel.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(44.dp)
                            .aspectRatio(0.72f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isDark) Color(0xFF222228) else Color(0xFFD4D4D8))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = rel.displayTitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagChip(
                                text = badge.uppercase(java.util.Locale.US),
                                fg = textPrimary,
                                bg = Color.Transparent,
                                border = borderCol
                            )
                            TagChip(
                                text = rel.displayRelationType,
                                fg = textSecondary,
                                bg = Color.Transparent,
                                border = borderCol
                            )
                            if (isNotReleased) {
                                TagChip(
                                    text = "Upcoming",
                                    fg = textSecondary,
                                    bg = Color.Transparent,
                                    border = borderCol
                                )
                            } else if (rel.episodes != null && rel.episodes > 0) {
                                TagChip(
                                    text = "${rel.episodes} eps",
                                    fg = textSecondary,
                                    bg = Color.Transparent,
                                    border = borderCol
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerOverview(
    anime: Anime,
    episode: Int,
    episodeName: String?,
    episodeOverview: String?,
    isMovie: Boolean,
    maxEpisode: Int,
    seasonNumber: Int? = null,
    spoilerFree: Boolean = false
) {
    val isDark = LocalIsDark.current
    val textPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val textSecondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val textMuted = if (isDark) Color(0xFF71717A) else Color(0xFF71717A)
    val borderCol = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    val surfaceElevated = if (isDark) Color(0xFF18181B) else Color(0xFFE4E4E7)

    val about = remember(anime.description) {
        anime.description?.replace(Regex("<[^>]*>"), "")?.trim()?.takeIf { it.isNotBlank() }
    }
    var aboutExpanded by remember(anime.id) { mutableStateOf(false) }
    var epExpanded by remember(episode) { mutableStateOf(false) }
    val genres = anime.genres.orEmpty()
    val statusText = anime.status?.replace("_", " ")?.lowercase()?.replaceFirstChar { it.uppercase() }
    val facts = listOfNotNull(
        anime.format?.takeIf { it.isNotBlank() }?.let { "Format" to it },
        statusText?.takeIf { it.isNotBlank() }?.let { "Status" to it },
        if (isMovie) null else maxEpisode.takeIf { it > 0 }?.let { "Episodes" to "$it" },
        anime.duration?.let { "Duration" to "$it min" },
        anime.seasonYear?.let { "Year" to "$it" },
        anime.score?.let { "Score" to "$it%" }
    )
    val romaji = anime.romajiTitle?.takeIf { it.isNotBlank() && !it.equals(anime.title, ignoreCase = true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp)
    ) {
        // Currently playing episode
        if (!isMovie && !episodeOverview.isNullOrBlank()) {
            val epSpoilerMod = if (spoilerFree) {
                Modifier
                    .blur(5.dp, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                    .then(
                        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) Modifier.alpha(0.08f)
                        else Modifier.alpha(0.72f)
                    )
            } else {
                Modifier
            }
            SectionLabel(if (seasonNumber != null) "SEASON $seasonNumber · EPISODE $episode" else "EPISODE $episode")
            Spacer(Modifier.height(8.dp))
            if (!episodeName.isNullOrBlank()) {
                Text(
                    text = episodeName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    modifier = epSpoilerMod
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                text = episodeOverview,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = textSecondary,
                maxLines = if (epExpanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                modifier = epSpoilerMod
            )
            if (episodeOverview.length > 170) {
                Text(
                    text = if (epExpanded) "Show less" else "Read more",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { epExpanded = !epExpanded }
                        .padding(vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Hairline()
            Spacer(Modifier.height(20.dp))
        }

        // Poster + facts
        SectionLabel(if (isMovie) "ABOUT THE MOVIE" else "ABOUT THE SERIES")
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AsyncImage(
                model = anime.cover,
                contentDescription = anime.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(104.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(surfaceElevated)
                    .border(1.dp, borderCol, RoundedCornerShape(10.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = anime.displayTitle,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (romaji != null) {
                    Text(
                        text = romaji,
                        fontSize = 12.5.sp,
                        color = textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                facts.forEach { (label, value) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = label,
                            modifier = Modifier.width(66.dp),
                            fontSize = 12.5.sp,
                            color = textMuted
                        )
                        Text(
                            text = value,
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Genres (outlined, monochrome)
        if (genres.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.forEach { genre ->
                    Text(
                        text = genre,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, borderCol, CircleShape)
                            .padding(horizontal = 13.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Synopsis
        if (about != null) {
            Spacer(Modifier.height(22.dp))
            Hairline()
            Spacer(Modifier.height(20.dp))
            SectionLabel("SYNOPSIS")
            Spacer(Modifier.height(8.dp))
            Text(
                text = about,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = textSecondary,
                maxLines = if (aboutExpanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis
            )
            if (about.length > 260) {
                Text(
                    text = if (aboutExpanded) "Show less" else "Read more",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { aboutExpanded = !aboutExpanded }
                        .padding(vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** One row of the server list: radio dot, name, badge. Flat, separated by hairlines. */
@Composable
private fun ServerRow(name: String, badge: String, selected: Boolean, onClick: () -> Unit) {
    val isDark = LocalIsDark.current
    val textPrimary = if (isDark) Color.White else Color(0xFF09090B)
    val textSecondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val borderCol = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(
                        1.5.dp,
                        if (selected) (if (isDark) Color.White else Color.Black) else borderCol,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White else Color.Black)
                    )
                }
            }
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) textPrimary else textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TagChip(badge, textSecondary, Color.Transparent, borderCol)
        }
        Hairline()
    }
}
