package com.nyyrox.aniverse.ui2.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.mapping.AnimeMappingRepository
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieDub
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.detail.DetailSeason
import com.nyyrox.aniverse.ui2.detail.DetailUnit
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.library.WatchStatus
import com.nyyrox.aniverse.ui2.library.WatchlistStore
import com.nyyrox.aniverse.ui2.components.FrostedChromeGlass
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import dev.chrisbanes.haze.HazeState
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

data class VideoSourceOption(
    val id: String,
    val name: String,
    val badge: String,
    val streamUrl: String = "",
    val headers: Map<String, String> = emptyMap(),
)

data class PlayerAudioTrack(
    val id: String,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean,
    val group: Tracks.Group,
)

data class PlayerVideoQuality(
    val id: String,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val height: Int,
    val isSelected: Boolean,
    val group: Tracks.Group,
)

data class VideoPlayerRequest(
    val id: String,
    val media: Media,
    val title: String,
    val metaLine: String = "",
    val synopsis: String = "",
    val posterUrl: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val episodeTitle: String? = null,
    val initialPositionMs: Long = 0L,
    val directStreamUrl: String? = null,
    val overrideSubjectId: String? = null,
    val overrideDetailPath: String? = null,
    val seasons: List<DetailSeason> = emptyList(),
    val units: List<DetailUnit> = emptyList(),
    val related: List<SearchItem> = emptyList(),
)

private fun detectMimeType(url: String): String? {
    val clean = url.substringBefore('?').substringBefore('#').lowercase()
    return when {
        clean.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        clean.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
        clean.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
        clean.endsWith(".mp4") || clean.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
        clean.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
        clean.endsWith(".avi") -> MimeTypes.VIDEO_AVI
        else -> null
    }
}

private fun parseEpisodeNum(unitId: String): Int =
    Regex("""_e(\d+)|ep_(\d+)""").find(unitId)?.groupValues
        ?.drop(1)?.firstOrNull { it.isNotBlank() }?.toIntOrNull() ?: 1

private fun serverFamily(id: String): String {
    val n = id.lowercase()
    return when {
        n.contains("animesalt") || n.contains("acdn") -> "animesalt"
        n.contains("vidstream") -> "vidstream"
        n.contains("megaplay") || n.contains("anikoto") -> "megaplay"
        else -> "flixcloud"
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ZenkaiVideoPlayerScreen(
    request: VideoPlayerRequest,
    onBack: () -> Unit,
    onMinimize: (VideoPlayerRequest) -> Unit = { onBack() },
    isMinimized: Boolean = false,
    onMinimizedChange: (Boolean) -> Unit = { min -> if (min) onMinimize(request) },
    onCollapseProgress: (Float) -> Unit = {},
    hazeState: HazeState? = null,
    onSelectRelated: (SearchItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalZenkaiHaptics.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val scope = rememberCoroutineScope()

    var activeReq by remember(request.id, request.media) { mutableStateOf(request) }
    var isDub by remember(activeReq.id) { mutableStateOf(false) }
    var movieDubs by remember(activeReq.id) { mutableStateOf<List<MovieDub>>(emptyList()) }
    var selectedMovieDubId by remember(activeReq.id) { mutableStateOf<String?>(null) }
    var movieBoxQualities by remember(activeReq.id, activeReq.season, activeReq.episode, selectedMovieDubId) { mutableStateOf<List<VideoSourceOption>>(emptyList()) }
    var resumePendingMs by remember(activeReq.id, activeReq.season, activeReq.episode) {
        mutableLongStateOf(activeReq.initialPositionMs)
    }

    // Persisted 100% Player & Caption Customisation (load BEFORE server list so episode changes never reset server)
    var prefs by remember(context) { mutableStateOf(PlayerPrefs.load(context)) }
    var lockedServerFamily by remember(context) { mutableStateOf(prefs.lastAnimeServerFamily) }
    val updatePrefs: (PlayerCustomizationState.() -> PlayerCustomizationState) -> Unit = { fn ->
        val next = prefs.fn()
        prefs = next
        PlayerPrefs.save(context, next)
    }

    // Populate real server list IMMEDIATELY on open, sorted by the user's locked server family
    val initialAnimeOptions = remember(activeReq.id, activeReq.media, isDub, lockedServerFamily) {
        if (activeReq.media == Media.ANIME) {
            val aniId = activeReq.id.toIntOrNull() ?: 0
            val audio = if (isDub) "dub" else "sub"
            DirectStreamResolver.getDefaultDirectProviders(audio, aniId).map { p ->
                VideoSourceOption(
                    id = p.id,
                    name = p.name,
                    badge = if (p.isMultiAudio) "Multi-Audio" else p.serverBadge,
                )
            }.sortedByDescending { serverFamily(it.id) == lockedServerFamily }
        } else {
            emptyList()
        }
    }

    var sources by remember(activeReq.id, activeReq.media, isDub, lockedServerFamily) {
        mutableStateOf(initialAnimeOptions)
    }
    var selectedSource by remember(activeReq.id, activeReq.media, isDub, lockedServerFamily) {
        mutableStateOf(initialAnimeOptions.firstOrNull { serverFamily(it.id) == lockedServerFamily } ?: initialAnimeOptions.firstOrNull())
    }
    var activeStreamUrl by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(activeReq.directStreamUrl.orEmpty())
    }
    var activeStreamIsHls by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(false)
    }
    var activeHeaders by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var resolving by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var subtitles by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<List<SubtitleTrack>>(emptyList())
    }
    var subtitlesLoading by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf(true)
    }
    var selectedSubtitle by remember(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        mutableStateOf<SubtitleTrack?>(null)
    }
    var audioTracks by remember { mutableStateOf<List<PlayerAudioTrack>>(emptyList()) }
    var manualAudioSelected by remember(activeReq.id, activeReq.episode, activeStreamUrl) { mutableStateOf(false) }
    var videoQualities by remember { mutableStateOf<List<PlayerVideoQuality>>(emptyList()) }

    val hdrSurfaceEnabled = prefs.hdrSurfaceEnabled
    val autoPlayNext = prefs.autoPlayNext
    val subPresetIdx = prefs.subPresetIdx
    val subPresets = remember { listOf("Classic", "Minimal", "High Contrast", "Cinema") }
    var aspectMode by remember { mutableIntStateOf(0) } // 0=Fit, 1=Zoom, 2=Fill
    val aspectModes = remember { listOf("Fit", "Zoom", "Fill") }
    var speedIndex by remember { mutableIntStateOf(1) }
    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var tempBoost2x by remember { mutableStateOf(false) }

    var isFullscreen by remember { mutableStateOf(false) }
    var dragThresholdCrossed by remember { mutableStateOf(false) }
    val collapseAnim = remember { Animatable(if (isMinimized) 1f else 0f) }
    val collapseProgress = collapseAnim.value
    LaunchedEffect(isMinimized) {
        collapseAnim.animateTo(
            targetValue = if (isMinimized) 1f else 0f,
            animationSpec = ZenkaiMotion.Morph,
        )
    }
    LaunchedEffect(collapseProgress) {
        onCollapseProgress(collapseProgress)
    }
    DisposableEffect(Unit) {
        onDispose { onCollapseProgress(1f) }
    }
    var showControls by remember { mutableStateOf(true) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showWrongShowSheet by remember { mutableStateOf(false) }
    var showWatchlistSheet by remember { mutableStateOf(false) }
    var searchingMultiLang by remember { mutableStateOf(false) }
    var failedServerIds by remember(activeReq.id, activeReq.episode, isDub) { mutableStateOf(setOf<String>()) }
    var showEpisodeSwitchSheet by remember { mutableStateOf(false) }
    val watchlistEntries by remember(context) { WatchlistStore.observe(context) }.collectAsState(initial = emptyList())
    val curWatchStatus = watchlistEntries.firstOrNull { it.id == activeReq.id && it.mediaName == activeReq.media.name }?.status
    var selectedChunk by remember(activeReq.id, activeReq.season) { mutableIntStateOf(0) }
    var synopsisExpanded by remember(activeReq.id) { mutableStateOf(false) }
    var watchOrderItems by remember(activeReq.id, activeReq.media) { mutableStateOf<List<Pair<String, SearchItem>>>(emptyList()) }

    // Auto-hydrate full show info, available episodes, seasons & related when opened from Continue Watching or Hero Play
    LaunchedEffect(activeReq.id, activeReq.media) {
        if (activeReq.units.isNotEmpty() && activeReq.synopsis.isNotBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                when (activeReq.media) {
                    Media.ANIME -> {
                        val aniId = activeReq.id.toIntOrNull() ?: return@runCatching
                        val ani = AniListRepository().detail(aniId) ?: return@runCatching
                        val mapped = runCatching {
                            TmdbRepository.fetchEpisodesMapped(
                                anilistId = aniId,
                                title = ani.displayTitle,
                                romajiTitle = ani.romajiTitle,
                                totalEpisodes = ani.episodes,
                                format = ani.format,
                            )
                        }.getOrDefault(emptyMap())
                        val art = runCatching { TmdbRepository.getArtwork(aniId, ani.displayTitle) }.getOrNull()
                        val bd = art?.backdropUrl?.takeIf { it.isNotBlank() && it != "null" } ?: ani.banner ?: ani.cover
                        val aired = ani.nextEpisode?.let { (it - 1).coerceAtLeast(0) }
                        val maxMapped = mapped.keys.maxOrNull() ?: 0
                        val availCount = when {
                            aired != null && aired > 0 -> aired
                            maxMapped > 0 && ani.status.equals("RELEASING", true) -> maxMapped
                            (ani.episodes ?: 0) > 0 -> ani.episodes!!
                            else -> maxMapped
                        }
                        val eps = (1..availCount.coerceAtLeast(0)).map { ep ->
                            val m = mapped[ep]
                            val validStill = m?.stillUrl?.takeIf { it.isNotBlank() && !it.endsWith("/null") && it != "null" }
                            DetailUnit(
                                id = "ep_$ep",
                                title = if (!m?.name.isNullOrBlank() && m?.name != "null") "$ep. ${m?.name}" else "Episode $ep",
                                subtitle = m?.overview?.takeIf { it.isNotBlank() && it != "null" } ?: ani.displayTitle,
                                thumbnailUrl = validStill ?: bd,
                            )
                        }
                        val recs = ani.recommendations.take(12).map { r ->
                            SearchItem(r.id.toString(), Media.ANIME, r.title, listOfNotNull(r.format, r.episodes?.let { "$it ep" }).joinToString(" · "), r.cover, "anilist")
                        }
                        val curEpTitle = eps.firstOrNull { parseEpisodeNum(it.id) == activeReq.episode }?.title
                        activeReq = activeReq.copy(
                            title = activeReq.title.ifBlank { ani.displayTitle },
                            synopsis = activeReq.synopsis.ifBlank { ani.cleanDescription },
                            metaLine = activeReq.metaLine.ifBlank {
                                listOfNotNull(ani.displayFormat, ani.seasonYear?.toString(), ani.formattedStatus).joinToString(" · ")
                            },
                            posterUrl = activeReq.posterUrl ?: ani.cover,
                            episodeTitle = activeReq.episodeTitle ?: curEpTitle,
                            units = if (activeReq.units.isEmpty()) eps else activeReq.units,
                            related = if (activeReq.related.isEmpty()) recs else activeReq.related,
                        )
                    }
                    Media.SERIES -> {
                        val tvId = activeReq.id
                        val raw = TmdbRepository.executeTmdbGet("/tv/$tvId") ?: return@runCatching
                        val obj = org.json.JSONObject(raw)
                        val sArr = obj.optJSONArray("seasons")
                        val seasons = buildList {
                            if (sArr != null) {
                                for (i in 0 until sArr.length()) {
                                    val s = sArr.optJSONObject(i) ?: continue
                                    val sn = s.optInt("season_number", -1)
                                    if (sn <= 0) continue
                                    add(DetailSeason(sn, s.optString("name").ifBlank { "Season $sn" }, s.optInt("episode_count", 0)))
                                }
                            }
                        }
                        val epRaw = TmdbRepository.executeTmdbGet("/tv/$tvId/season/${activeReq.season}")
                        val epArr = epRaw?.let { org.json.JSONObject(it).optJSONArray("episodes") }
                        val eps = buildList {
                            if (epArr != null) {
                                for (i in 0 until epArr.length()) {
                                    val e = epArr.optJSONObject(i) ?: continue
                                    val num = e.optInt("episode_number", i + 1)
                                    val nm = e.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: "Episode $num"
                                    val st = e.optString("still_path").takeIf { it.isNotBlank() && it != "null" && it.startsWith("/") }
                                        ?.let { "https://image.tmdb.org/t/p/w500$it" }
                                    val ov = e.optString("overview").takeIf { it.isNotBlank() && it != "null" }
                                    add(DetailUnit("s${activeReq.season}_e$num", "$num. $nm", ov, st))
                                }
                            }
                        }
                        activeReq = activeReq.copy(
                            synopsis = activeReq.synopsis.ifBlank { obj.optString("overview").takeIf { it != "null" }.orEmpty() },
                            seasons = if (activeReq.seasons.isEmpty()) seasons else activeReq.seasons,
                            units = if (activeReq.units.isEmpty()) eps else activeReq.units,
                        )
                    }
                    Media.MOVIES -> {
                        val raw = TmdbRepository.executeTmdbGet("/movie/${activeReq.id}") ?: return@runCatching
                        val obj = org.json.JSONObject(raw)
                        activeReq = activeReq.copy(
                            synopsis = activeReq.synopsis.ifBlank { obj.optString("overview").takeIf { it != "null" }.orEmpty() },
                        )
                    }
                    else -> {}
                }
            }
        }
    }

    // Fetch Watch Order (Watch Before / Watch After) for Anime (AniList relations) and Movies (TMDB collection)
    LaunchedEffect(activeReq.id, activeReq.media) {
        val aniRepo = AniListRepository()
        watchOrderItems = withContext(Dispatchers.IO) {
            runCatching {
                when (activeReq.media) {
                    Media.ANIME -> {
                        val aniId = activeReq.id.toIntOrNull() ?: return@runCatching emptyList()
                        val edges = aniRepo.fetchAnimeRelations(aniId)?.optJSONArray("edges") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until edges.length()) {
                                val edge = edges.optJSONObject(i) ?: continue
                                val relType = edge.optString("relationType")
                                val label = when (relType) {
                                    "PREQUEL" -> "Watch Before"
                                    "SEQUEL" -> "Watch After"
                                    "SIDE_STORY" -> "Side Story"
                                    "SPIN_OFF" -> "Spin-Off"
                                    else -> continue
                                }
                                val node = edge.optJSONObject("node") ?: continue
                                if (node.optString("type") != "ANIME") continue
                                val nid = node.optInt("id", 0)
                                if (nid <= 0) continue
                                val tObj = node.optJSONObject("title")
                                val t = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                                    ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                                    ?: continue
                                val cov = node.optJSONObject("coverImage")?.optString("large")
                                    ?.takeIf { it.isNotBlank() && it != "null" }
                                val fmt = node.optString("format").takeIf { it.isNotBlank() && it != "null" }
                                val eps = node.optInt("episodes", 0).takeIf { it > 0 }?.let { "$it ep" }
                                add(
                                    label to SearchItem(
                                        id = nid.toString(),
                                        media = Media.ANIME,
                                        title = t,
                                        subtitle = listOfNotNull(fmt, eps).joinToString(" · "),
                                        imageUrl = cov,
                                        sourceKey = "anilist",
                                    ),
                                )
                            }
                        }.sortedBy { (lbl, _) ->
                            when (lbl) {
                                "Watch Before" -> 0
                                "Watch After" -> 1
                                else -> 2
                            }
                        }
                    }
                    Media.MOVIES -> {
                        val movieId = activeReq.id.toIntOrNull() ?: return@runCatching emptyList()
                        val raw = TmdbRepository.executeTmdbGet("/movie/$movieId") ?: return@runCatching emptyList()
                        val colId = org.json.JSONObject(raw).optJSONObject("belongs_to_collection")?.optInt("id", 0) ?: 0
                        if (colId <= 0) return@runCatching emptyList()
                        val colRaw = TmdbRepository.executeTmdbGet("/collection/$colId") ?: return@runCatching emptyList()
                        val partsArr = org.json.JSONObject(colRaw).optJSONArray("parts") ?: return@runCatching emptyList()
                        val sorted = (0 until partsArr.length())
                            .mapNotNull { partsArr.optJSONObject(it) }
                            .sortedBy { it.optString("release_date").ifBlank { "9999" } }
                        val curIdx = sorted.indexOfFirst { it.optInt("id") == movieId }
                        sorted.mapIndexedNotNull { idx, obj ->
                            val pid = obj.optInt("id", 0)
                            if (pid <= 0 || pid == movieId) return@mapIndexedNotNull null
                            val label = if (curIdx >= 0 && idx < curIdx) "Watch Before" else "Watch After"
                            val title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" } ?: return@mapIndexedNotNull null
                            val poster = obj.optString("poster_path")
                                .takeIf { it.isNotBlank() && it != "null" && it.startsWith("/") }
                                ?.let { "https://image.tmdb.org/t/p/w342$it" }
                            val yr = obj.optString("release_date").take(4).takeIf { it.length == 4 }
                            label to SearchItem(
                                id = pid.toString(),
                                media = Media.MOVIES,
                                title = title,
                                subtitle = yr ?: "Movie",
                                imageUrl = poster,
                                sourceKey = "tmdb",
                            )
                        }
                    }
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
        }
    }

    // Gesture HUD state
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudIcon by remember { mutableStateOf<androidx.compose.ui.graphics.vector.ImageVector?>(null) }
    var brightness by remember { mutableFloatStateOf(activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var serverSwitchToken by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var cueText by remember { mutableStateOf("") }
    var externalCues by remember { mutableStateOf<List<Triple<Long, Long, String>>>(emptyList()) }
    var captionStatus by remember { mutableStateOf("idle") } // idle | loading | loaded | error
    var captionError by remember { mutableStateOf<String?>(null) }

    // Fetch & parse external SRT/VTT live without EVER reloading ExoPlayer!
    LaunchedEffect(selectedSubtitle?.url) {
        val url = selectedSubtitle?.url
        if (url.isNullOrBlank()) {
            externalCues = emptyList()
            captionStatus = "idle"
            captionError = null
            return@LaunchedEffect
        }
        captionStatus = "loading"
        captionError = null
        val fetchResult = withContext(Dispatchers.IO) {
            runCatching {
                val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                val srcLow = selectedSubtitle?.source.orEmpty().lowercase()
                val urlLow = url.lowercase()
                val preferredRef = when {
                    srcLow.contains("megaplay") || urlLow.contains("megaplay") || urlLow.contains("vidstream") -> "https://megaplay.buzz/"
                    srcLow.contains("flixcloud") || urlLow.contains("flixcloud") || urlLow.contains("reanime") -> "https://flixcloud.cc/"
                    srcLow.contains("moviebox") || urlLow.contains("aoneroom") -> "https://aoneroom.com/"
                    srcLow.contains("acdn") || urlLow.contains("animesalt") -> "https://animesalt.cc/"
                    else -> null
                }
                val refererCandidates = buildList<String?> {
                    if (preferredRef != null) add(preferredRef)
                    add("https://megaplay.buzz/")
                    add("https://flixcloud.cc/")
                    add("https://reanime.to/")
                    add("https://aoneroom.com/")
                    add(null)
                }.distinct()

                val subClient = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .build()

                var lastCode = 0
                var bodyText = ""
                for (ref in refererCandidates) {
                    val reqBuilder = okhttp3.Request.Builder()
                        .url(url)
                        .header("User-Agent", ua)
                        .header("Accept", "text/vtt,text/plain,*/*")
                    if (ref != null) {
                        reqBuilder.header("Referer", ref)
                        reqBuilder.header("Origin", ref.trimEnd('/'))
                    }
                    val attempt = runCatching {
                        subClient.newCall(reqBuilder.build()).execute().use { r ->
                            lastCode = r.code
                            if (r.isSuccessful) r.body?.string().orEmpty() else ""
                        }
                    }.getOrDefault("")
                    if (attempt.isNotBlank()) {
                        bodyText = attempt
                        break
                    }
                }
                if (bodyText.isBlank()) error(if (lastCode > 0) "HTTP $lastCode" else "Empty caption response")
                val parsed = parseSubtitleCues(bodyText)
                if (parsed.isEmpty()) error("No subtitle cues found")
                parsed
            }
        }
        fetchResult.onSuccess { cues ->
            externalCues = cues
            captionStatus = "loaded"
            captionError = null
        }.onFailure { err ->
            externalCues = emptyList()
            captionStatus = "error"
            captionError = err.message ?: "Failed to download captions"
        }
    }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    val maxEpNum = remember(activeReq.units) {
        activeReq.units.maxOfOrNull { parseEpisodeNum(it.id) } ?: 0
    }
    val hasPrevEp = activeReq.media != Media.MOVIES && activeReq.episode > 1
    val hasNextEp = activeReq.media != Media.MOVIES && (maxEpNum == 0 || activeReq.episode < maxEpNum)

    val goToEpisode: (Int) -> Unit = { targetEp ->
        val safeEp = targetEp.coerceAtLeast(1)
        val unit = activeReq.units.firstOrNull { parseEpisodeNum(it.id) == safeEp }
        activeReq = activeReq.copy(
            episode = safeEp,
            episodeTitle = unit?.title ?: "Episode $safeEp",
            initialPositionMs = 0L,
        )
        resumePendingMs = 0L
    }

    val flashHud: (String, androidx.compose.ui.graphics.vector.ImageVector?) -> Unit = { text, icon ->
        hudLabel = text
        hudIcon = icon
    }

    LaunchedEffect(hudLabel) {
        if (hudLabel != null && !tempBoost2x) {
            delay(950L)
            hudLabel = null
        }
    }

    BackHandler(enabled = !isMinimized) {
        when {
            showWrongShowSheet -> showWrongShowSheet = false
            showSettingsSheet -> showSettingsSheet = false
            showSourceSheet -> showSourceSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            showAudioSheet -> showAudioSheet = false
            isFullscreen -> isFullscreen = false
            else -> {
                haptics?.play(HapticCue.SHEET_CLOSE)
                onMinimizedChange(true)
            }
        }
    }

    DisposableEffect(activity, view) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window?.colorMode = ActivityInfo.COLOR_MODE_DEFAULT
            }
            window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isFullscreen, activity, view) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isFullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            // Re-hide after rotation completes so Android never leaves the bottom gesture pill visible
            delay(180L)
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            controller.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(hdrSurfaceEnabled, activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity?.window?.colorMode = if (hdrSurfaceEnabled) ActivityInfo.COLOR_MODE_HDR else ActivityInfo.COLOR_MODE_DEFAULT
        }
    }

    // Helper that resolves an Anime provider (with strict ACDN mapping guard + FlixCloud direct fallback)
    val resolveAnimeProvider: suspend (VideoSourceOption) -> Boolean = { option ->
        val aniId = activeReq.id.toIntOrNull() ?: 0
        val audio = if (isDub) "dub" else "sub"
        val isAcdn = option.id.contains("animesalt") || option.id.contains("acdn")
        val isFlix = option.id.contains("flixcloud") || option.id.contains("reanime")

        if (aniId <= 0 || (isAcdn && !AnimeMappingRepository.isMapped(aniId))) {
            false
        } else {
            val res = runCatching {
                val primary = DirectStreamResolver.resolveDirectStream(
                    anilistId = aniId,
                    episode = activeReq.episode,
                    providerId = option.id,
                    isDub = isDub,
                    animeTitle = activeReq.title,
                )
                if (primary != null && primary.streamUrl.startsWith("http")) {
                    primary
                } else if (isFlix) {
                    ReAnimeResolver.resolveStream(aniId, activeReq.episode, audio, activeReq.title, preferredServer = "FlixCloud")
                        ?: if (isDub) ReAnimeResolver.resolveStream(aniId, activeReq.episode, "sub", activeReq.title, preferredServer = "FlixCloud") else null
                } else {
                    null
                }
            }.getOrNull()

            if (res != null && res.streamUrl.startsWith("http")) {
                activeStreamUrl = res.streamUrl
                activeStreamIsHls = res.isHls
                activeHeaders = res.headers
                if (res.subtitles.isNotEmpty()) {
                    subtitles = (res.subtitles + subtitles).distinctBy { "${it.language}:${it.url}" }
                    if (selectedSubtitle == null) {
                        selectedSubtitle = subtitles.firstOrNull { it.isDefault } ?: subtitles.firstOrNull()
                    }
                }
                true
            } else {
                false
            }
        }
    }

    // Resolve sources (real Zenkai workflow: FlixCloud, MegaPlay, Vidstream, ACDN ONLY if mapped; MovieBox for Movies/Series)
    LaunchedEffect(
        activeReq.id, activeReq.media, activeReq.season, activeReq.episode,
        activeReq.overrideSubjectId, activeReq.overrideDetailPath, isDub, selectedMovieDubId,
    ) {
        // If current stream is already playing AND either the user manually picked an audio track
        // OR the stream already has the requested audio track (multi-audio), NEVER reload it!
        if (activeStreamUrl.startsWith("http") && audioTracks.isNotEmpty()) {
            if (manualAudioSelected) {
                resolving = false
                errorMessage = null
                return@LaunchedEffect
            }
            if (activeReq.media == Media.ANIME) {
                val hasRequestedAudio = audioTracks.any { tr ->
                    val k = "${tr.label} ${tr.detail}".lowercase()
                    if (isDub) k.contains("eng") || k == "en" || k.contains("english") || k.contains("dub")
                    else k.contains("jpn") || k == "ja" || k.contains("japan") || k.contains("native")
                }
                if (hasRequestedAudio) {
                    resolving = false
                    errorMessage = null
                    return@LaunchedEffect
                }
            }
        }
        resolving = true
        errorMessage = null
        activeStreamUrl = ""
        activeHeaders = emptyMap()

        if (!activeReq.directStreamUrl.isNullOrBlank()) {
            val dUrl = activeReq.directStreamUrl!!
            val isSf = dUrl.contains("strmfree", ignoreCase = true) || activeReq.id.startsWith("livetv_")
            val directHeaders = if (isSf) com.nyyrox.aniverse.data.movie.StreamFreeRepository.STREAM_HEADERS else emptyMap()
            val direct = VideoSourceOption("direct", if (isSf) "Live Stream" else "Direct Stream", "HLS", dUrl, directHeaders)
            sources = listOf(direct)
            selectedSource = direct
            activeStreamUrl = direct.streamUrl
            activeStreamIsHls = dUrl.contains(".m3u8", ignoreCase = true) || isSf
            activeHeaders = directHeaders
            resolving = false
            return@LaunchedEffect
        }

        if (activeReq.media == Media.ANIME) {
            val aniId = activeReq.id.toIntOrNull() ?: 0
            val providers = runCatching {
                DirectStreamResolver.getAvailableDirectProviders(
                    anilistId = aniId,
                    audioMode = if (isDub) "dub" else "sub",
                    episode = activeReq.episode,
                )
            }.getOrDefault(DirectStreamResolver.getDefaultDirectProviders(if (isDub) "dub" else "sub", aniId))

            val opts = providers
                .filter { p ->
                    val isAcdn = p.id.contains("animesalt") || p.id.contains("acdn")
                    !isAcdn || (aniId > 0 && AnimeMappingRepository.isMapped(aniId))
                }
                .map { p ->
                    VideoSourceOption(
                        id = p.id,
                        name = p.name,
                        badge = if (p.isMultiAudio) "Multi-Audio" else p.serverBadge,
                    )
                }
                .sortedByDescending { serverFamily(it.id) == lockedServerFamily }
            sources = opts

            // Best-server priority: ACDN -> MovieBox -> MegaPlay -> Vidstream -> FlixCloud
            val ranked = opts.sortedBy { opt ->
                val n = opt.id.lowercase()
                when {
                    n.contains("animesalt") || n.contains("acdn") -> 0
                    n.contains("megaplay") -> 2
                    n.contains("vidstream") -> 3
                    n.contains("flixcloud") -> 4
                    else -> 5
                }
            }
            sources = ranked
            var resolvedOk = false

            // 1. Try ACDN first if present & mapped
            val acdnCand = ranked.firstOrNull { it.id.contains("animesalt") || it.id.contains("acdn") }
            if (acdnCand != null) {
                selectedSource = acdnCand
                if (resolveAnimeProvider(acdnCand)) resolvedOk = true
                else failedServerIds = failedServerIds + acdnCand.id
            }

            // 2. Search MovieBox for this anime (MP4 multi-quality + regional Hindi/dub fallback)
            val mbAnime = runCatching {
                MovieBoxResolver.resolveStream(
                    tmdbId = 0,
                    type = "tv",
                    season = activeReq.season,
                    episode = activeReq.episode,
                    title = activeReq.title,
                    dubId = selectedMovieDubId,
                    overrideSubjectId = activeReq.overrideSubjectId,
                    overrideDetailPath = activeReq.overrideDetailPath,
                )
            }.getOrNull()
            var singleMbServer: VideoSourceOption? = null
            if (mbAnime != null && mbAnime.success && (mbAnime.streamUrl.startsWith("http") || mbAnime.streams.isNotEmpty())) {
                if (mbAnime.dubs.isNotEmpty()) movieDubs = mbAnime.dubs
                val mbVariants = buildList {
                    mbAnime.streams.forEachIndexed { idx, s ->
                        if (s.streamUrl.startsWith("http")) {
                            add(
                                VideoSourceOption(
                                    id = "mb_anime_$idx",
                                    name = s.quality.ifBlank { "HD" },
                                    badge = s.format.uppercase(),
                                    streamUrl = s.streamUrl,
                                    headers = s.headers.ifEmpty { mbAnime.headers },
                                ),
                            )
                        }
                    }
                    if (isEmpty() && mbAnime.streamUrl.startsWith("http")) {
                        add(
                            VideoSourceOption(
                                id = "mb_anime_main",
                                name = mbAnime.quality.ifBlank { "HD" },
                                badge = mbAnime.format.uppercase(),
                                streamUrl = mbAnime.streamUrl,
                                headers = mbAnime.headers,
                            ),
                        )
                    }
                }
                if (mbVariants.isNotEmpty()) {
                    movieBoxQualities = mbVariants
                    val primaryMb = mbVariants.first()
                    singleMbServer = VideoSourceOption(
                        id = "moviebox_anime",
                        name = "MovieBox",
                        badge = if (mbVariants.size > 1) "${primaryMb.badge} · ${mbVariants.size} qualities" else primaryMb.badge,
                        streamUrl = primaryMb.streamUrl,
                        headers = primaryMb.headers,
                    )
                }
            }

            // Build FULL canonical Anime sources list — ALWAYS visible even if unavailable for this show!
            val canonicalAcdn = acdnCand ?: VideoSourceOption("animesalt-direct-dub", "ACDN", "Multi-Audio")
            val canonicalMb = singleMbServer ?: VideoSourceOption("moviebox_anime", "MovieBox", "MP4 · Anime Search")
            val canonicalMega = ranked.firstOrNull { it.id.contains("megaplay") }
                ?: VideoSourceOption("megaplay-direct-${if (isDub) "dub" else "sub"}", "MegaPlay", "Direct HLS")
            val canonicalVid = ranked.firstOrNull { it.id.contains("vidstream") }
                ?: VideoSourceOption("vidstream-direct-${if (isDub) "dub" else "sub"}", "Vidstream", "Direct HLS")
            val canonicalFlix = ranked.firstOrNull { it.id.contains("flixcloud") }
                ?: VideoSourceOption("flixcloud-${if (isDub) "dub" else "sub"}", "FlixCloud", "Direct HLS")
            val orderedWithMb = (listOf(canonicalAcdn, canonicalMb, canonicalMega, canonicalVid, canonicalFlix) +
                ranked.filter { it.id != acdnCand?.id }).distinctBy { it.id }
            sources = orderedWithMb

            if (!resolvedOk && singleMbServer != null) {
                selectedSource = singleMbServer
                activeStreamUrl = singleMbServer.streamUrl
                activeStreamIsHls = singleMbServer.streamUrl.contains(".m3u8", ignoreCase = true)
                activeHeaders = singleMbServer.headers
                resolvedOk = true
            }

            if (!resolvedOk) {
                for (cand in orderedWithMb) {
                    if (cand.id in failedServerIds || cand.id == singleMbServer?.id) continue
                    selectedSource = cand
                    if (resolveAnimeProvider(cand)) {
                        resolvedOk = true
                        break
                    } else {
                        failedServerIds = failedServerIds + cand.id
                    }
                }
            }

            if (!resolvedOk) {
                errorMessage = "No working server found. Tap Multi-Lang or Wrong show?"
            }
        } else {
            val tmdbId = activeReq.id.toIntOrNull() ?: 0
            val typeStr = if (activeReq.media == Media.MOVIES) "movie" else "tv"
            val mb = runCatching {
                MovieBoxResolver.resolveStream(
                    tmdbId = tmdbId,
                    type = typeStr,
                    season = activeReq.season,
                    episode = activeReq.episode,
                    title = activeReq.title,
                    dubId = selectedMovieDubId,
                    overrideSubjectId = activeReq.overrideSubjectId,
                    overrideDetailPath = activeReq.overrideDetailPath,
                )
            }.getOrNull()

            if (mb != null && mb.success && (mb.streamUrl.startsWith("http") || mb.streams.isNotEmpty())) {
                movieDubs = mb.dubs
                val mbVariants = buildList {
                    mb.streams.forEachIndexed { idx, s ->
                        if (s.streamUrl.startsWith("http")) {
                            add(
                                VideoSourceOption(
                                    id = "mb_$idx",
                                    name = s.quality.ifBlank { "HD" },
                                    badge = s.format.uppercase(),
                                    streamUrl = s.streamUrl,
                                    headers = s.headers.ifEmpty { mb.headers },
                                ),
                            )
                        }
                    }
                    if (isEmpty() && mb.streamUrl.startsWith("http")) {
                        add(
                            VideoSourceOption(
                                id = "mb_main",
                                name = mb.quality.ifBlank { "HD" },
                                badge = mb.format.uppercase(),
                                streamUrl = mb.streamUrl,
                                headers = mb.headers,
                            ),
                        )
                    }
                }
                movieBoxQualities = mbVariants
                val primaryMb = mbVariants.firstOrNull()
                if (primaryMb != null) {
                    val singleMbServer = VideoSourceOption(
                        id = "moviebox_main",
                        name = "MovieBox",
                        badge = if (mbVariants.size > 1) "${primaryMb.badge} · ${mbVariants.size} qualities" else primaryMb.badge,
                        streamUrl = primaryMb.streamUrl,
                        headers = primaryMb.headers,
                    )
                    sources = listOf(
                        singleMbServer,
                        VideoSourceOption("cs_hdhub4u", "HDHub4u", "Dual Audio · 4K"),
                        VideoSourceOption("cs_4khdhub", "4KHDHub", "4K / MKV"),
                        VideoSourceOption("cs_bollyflix", "Bollyflix", "Hindi / Dual"),
                        VideoSourceOption("cs_moviesdrive", "MoviesDrive", "4K / Dual"),
                        VideoSourceOption("cs_rogmovies", "RogMovies", "Hindi Dub"),
                    )
                    selectedSource = singleMbServer
                    activeStreamUrl = primaryMb.streamUrl
                    activeStreamIsHls = primaryMb.streamUrl.contains(".m3u8", ignoreCase = true)
                    activeHeaders = primaryMb.headers
                }

                if (mb.subtitles.isNotEmpty()) {
                    val mbSubs = mb.subtitles.mapIndexed { idx, sub ->
                        val lang = SubtitleRepository.normalizeLanguage(sub.language.ifBlank { sub.label })
                        SubtitleTrack(
                            id = "mb_sub_${idx}_${sub.url.hashCode()}",
                            label = sub.label,
                            language = lang,
                            url = sub.url,
                            isDefault = lang.equals("English", ignoreCase = true),
                            source = sub.source ?: "MovieBox",
                        )
                    }
                    subtitles = (mbSubs + subtitles).distinctBy { "${it.language}:${it.url}" }
                    if (selectedSubtitle == null) {
                        selectedSubtitle = subtitles.firstOrNull { it.isDefault } ?: subtitles.firstOrNull()
                    }
                }
            } else {
                sources = emptyList()
                errorMessage = mb?.error ?: "MovieBox stream unavailable. Try Wrong show?"
            }
        }
        resolving = false
    }

    // Fetch subtitles in parallel
    LaunchedEffect(activeReq.id, activeReq.media, activeReq.season, activeReq.episode) {
        subtitlesLoading = true
        val fetched = runCatching {
            val numericId = activeReq.id.toIntOrNull() ?: 0
            when (activeReq.media) {
                Media.ANIME -> SubtitleRepository.fetchSubtitlesForAnime(
                    anilistId = numericId,
                    title = activeReq.title,
                    isMovie = false,
                    season = activeReq.season,
                    episode = activeReq.episode,
                )
                Media.MOVIES -> SubtitleRepository.fetchSubtitlesForTmdb(tmdbId = numericId, isMovie = true)
                else -> SubtitleRepository.fetchSubtitlesForTmdb(
                    tmdbId = numericId,
                    isMovie = false,
                    season = activeReq.season,
                    episode = activeReq.episode,
                )
            }
        }.getOrDefault(emptyList())
        if (fetched.isNotEmpty()) {
            subtitles = (subtitles + fetched).distinctBy { "${it.language}:${it.url}" }
            if (selectedSubtitle == null) {
                selectedSubtitle = subtitles.firstOrNull { it.isDefault } ?: subtitles.firstOrNull()
            }
        }
        subtitlesLoading = false
    }

    val okDataSourceFactory = remember {
        val bootstrap = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val doh = runCatching {
            okhttp3.dnsoverhttps.DnsOverHttps.Builder()
                .client(bootstrap)
                .url(okhttp3.HttpUrl.Builder().scheme("https").host("cloudflare-dns.com").addPathSegment("dns-query").build())
                .bootstrapDnsHosts(
                    java.net.InetAddress.getByName("1.1.1.1"),
                    java.net.InetAddress.getByName("1.0.0.1"),
                )
                .build()
        }.getOrNull()
        val okClient = OkHttpClient.Builder()
            .apply { if (doh != null) dns(doh) }
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val orig = chain.request()
                val reqUrl = orig.url.toString().lowercase()
                val isFlixManifest = reqUrl.contains("parse-flixcloud")
                val isFlixCdn = reqUrl.contains("flixcloud") ||
                    reqUrl.contains("lostdreamland") ||
                    reqUrl.contains("rundowncdn") ||
                    reqUrl.contains("atomic4cdn") || reqUrl.contains("vividcdn") ||
                    reqUrl.contains("fallencdn")
                val builder = orig.newBuilder()
                    .header("Accept", "*/*")
                if (isFlixCdn && !reqUrl.contains("enc-dec.app")) {
                    builder.header("Referer", "https://flixcloud.cc/")
                    builder.header("Origin", "https://flixcloud.cc")
                } else if (reqUrl.contains("strmfree")) {
                    builder.header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    builder.header("Referer", "https://strmfree.pk/")
                    builder.header("Origin", "https://strmfree.pk")
                }
                val finalReq = builder.build()
                val resp = try {
                    chain.proceed(finalReq)
                } catch (e: java.io.IOException) {
                    // Single clean retry on transient FlixCloud / enc-dec stall
                    chain.proceed(finalReq)
                }
                // Rewrite spoofed Content-Type headers AND relative #EXT-X-KEY URI="key.bin" in parse-flixcloud
                // playlists so ExoPlayer fetches the real key from fetch*.flixcloud.cc instead of 404ing on enc-dec.app/api/key.bin!
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                when {
                    (reqUrl.contains(".m3u8") || ct.contains("mpegurl")) && !reqUrl.contains("parse-flixcloud") && resp.isSuccessful -> {
                        val rawBody = runCatching { resp.body?.string() }.getOrNull()
                        if (rawBody != null && rawBody.contains("#sf=")) {
                            val rewritten = rawBody.lines().joinToString("\n") { line ->
                                val t = line.trim()
                                if (t.startsWith("http") && t.contains("#sf=")) {
                                    val enc = t.substringAfter("#sf=").trim()
                                    val dec = runCatching { java.net.URLDecoder.decode(enc, "UTF-8") }.getOrDefault(enc)
                                    if (dec.startsWith("http")) dec else line
                                } else line
                            }
                            resp.newBuilder()
                                .header("Content-Type", "application/vnd.apple.mpegurl")
                                .body(rewritten.toResponseBody("application/vnd.apple.mpegurl".toMediaType()))
                                .removeHeader("Content-Length")
                                .build()
                        } else if (rawBody != null) {
                            resp.newBuilder()
                                .header("Content-Type", "application/vnd.apple.mpegurl")
                                .body(rawBody.toResponseBody("application/vnd.apple.mpegurl".toMediaType()))
                                .build()
                        } else resp
                    }
                    isFlixManifest && reqUrl.contains("parse-flixcloud") && resp.isSuccessful -> {
                        val origInnerUrl = orig.url.queryParameter("url")
                        val rawBody = runCatching { resp.body?.string() }.getOrNull()
                        if (rawBody != null && !origInnerUrl.isNullOrBlank() && rawBody.contains("URI=")) {
                            val rewritten = Regex("""(#EXT-X-KEY:[^\r\n]*?URI=")([^"]+)(")""")
                                .replace(rawBody) { m ->
                                    val prefix = m.groupValues[1]
                                    val uri = m.groupValues[2]
                                    val suffix = m.groupValues[3]
                                    if (uri.startsWith("http://") || uri.startsWith("https://")) {
                                        m.value
                                    } else {
                                        val abs = runCatching { java.net.URL(java.net.URL(origInnerUrl), uri).toString() }.getOrDefault(uri)
                                        "$prefix$abs$suffix"
                                    }
                                }
                            resp.newBuilder()
                                .header("Content-Type", "application/vnd.apple.mpegurl")
                                .body(rewritten.toResponseBody("application/vnd.apple.mpegurl".toMediaType()))
                                .build()
                        } else if (rawBody != null) {
                            resp.newBuilder()
                                .header("Content-Type", "application/vnd.apple.mpegurl")
                                .body(rawBody.toResponseBody("application/vnd.apple.mpegurl".toMediaType()))
                                .build()
                        } else {
                            resp.newBuilder()
                                .header("Content-Type", "application/vnd.apple.mpegurl")
                                .build()
                        }
                    }
                    isFlixManifest && !ct.contains("mpegurl") && !ct.contains("m3u") -> {
                        resp.newBuilder()
                            .header("Content-Type", "application/vnd.apple.mpegurl")
                            .build()
                    }
                    isFlixCdn && !isFlixManifest && !reqUrl.contains("key.bin") &&
                        (ct.startsWith("image/") || ct.contains("octet-stream") || ct.contains("text/")) -> {
                        resp.newBuilder()
                            .header("Content-Type", "video/MP2T")
                            .build()
                    }
                    else -> resp
                }
            }
            .build()
        OkHttpDataSource.Factory(okClient)
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
    }
    val exoPlayer = remember(context) {
        val extractorsFactory = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(okDataSourceFactory, extractorsFactory))
            .build()
            .apply { playWhenReady = true }
    }

    val saveProgressNow: () -> Unit = {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (pos > 2_000L || activeReq.episode >= 1) {
            scope.launch(Dispatchers.IO) {
                WatchHistoryStore.save(
                    context = context,
                    entry = WatchHistoryItem(
                        id = activeReq.id,
                        mediaName = activeReq.media.name,
                        title = activeReq.title,
                        imageUrl = activeReq.posterUrl,
                        season = activeReq.season,
                        episode = activeReq.episode,
                        episodeTitle = activeReq.episodeTitle,
                        positionMs = pos,
                        durationMs = dur,
                    ),
                )
            }
        }
    }

    LaunchedEffect(activeReq.title, activeReq.season, activeReq.episode, isPlaying, activeStreamUrl) {
        if (activeStreamUrl.startsWith("http")) {
            val sub = if (activeReq.media == Media.MOVIES) "Movie" else "S${activeReq.season} · E${activeReq.episode}"
            PlaybackNotificationHelper.show(context, activeReq.title, sub, isPlaying)
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    errorMessage = null
                    resolving = false
                    isBuffering = false
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                    resolving = false
                } else if (playbackState == Player.STATE_ENDED && autoPlayNext && hasNextEp) {
                    goToEpisode(activeReq.episode + 1)
                }
            }
            override fun onTracksChanged(tracks: Tracks) {
                val parsedAudio = extractAudioTracks(tracks)
                audioTracks = parsedAudio
                videoQualities = extractVideoQualities(tracks)
                if (activeReq.media == Media.ANIME && parsedAudio.isNotEmpty() && !manualAudioSelected) {
                    val target = if (isDub) {
                        parsedAudio.firstOrNull { tr ->
                            val k = "${tr.label} ${tr.detail}".lowercase()
                            k.contains("eng") || k == "en" || k.contains("english") || k.contains("dub")
                        }
                    } else {
                        parsedAudio.firstOrNull { tr ->
                            val k = "${tr.label} ${tr.detail}".lowercase()
                            k.contains("jpn") || k == "ja" || k.contains("japan") || k.contains("native")
                        }
                    }
                    if (target != null && !target.isSelected) {
                        val params = exoPlayer.trackSelectionParameters.buildUpon()
                            .setOverrideForType(
                                androidx.media3.common.TrackSelectionOverride(target.group.mediaTrackGroup, listOf(target.trackIndex)),
                            )
                            .build()
                        exoPlayer.trackSelectionParameters = params
                    } else if (isDub && target == null && parsedAudio.size >= 1) {
                        val srcIdLower = selectedSource?.id?.lowercase().orEmpty()
                        if (parsedAudio.size > 1 || srcIdLower.contains("megaplay") || srcIdLower.contains("vidstream")) {
                            errorMessage = "No dub found. Switch to another server."
                        }
                    }
                }
            }
            override fun onCues(cueGroup: CueGroup) {
                cueText = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
            }
            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val curId = selectedSource?.id
                if (curId != null) failedServerIds = failedServerIds + curId
                val nextFallback = sources.firstOrNull { it.id !in failedServerIds && it.id != curId }
                if (nextFallback != null && activeReq.media == Media.ANIME) {
                    selectedSource = nextFallback
                    if (nextFallback.streamUrl.startsWith("http")) {
                        errorMessage = null
                        activeStreamUrl = nextFallback.streamUrl
                        activeStreamIsHls = nextFallback.streamUrl.contains(".m3u8", ignoreCase = true)
                        activeHeaders = nextFallback.headers
                    } else {
                        resolving = true
                        errorMessage = null
                        val myToken = ++serverSwitchToken
                        scope.launch {
                            val ok = resolveAnimeProvider(nextFallback)
                            if (myToken == serverSwitchToken) {
                                if (!ok) errorMessage = error.localizedMessage ?: "Stream playback error"
                                resolving = false
                            }
                        }
                    }
                } else {
                    errorMessage = error.localizedMessage ?: "Stream playback error"
                }
            }
        }
        exoPlayer.addListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                saveProgressNow()
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            saveProgressNow()
            PlaybackNotificationHelper.dismiss(context)
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Track which episode is currently loaded in ExoPlayer so switching episodes NEVER carries over the previous timestamp
    var loadedEpisodeKey by remember { mutableStateOf("") }
    val currentEpisodeKey = "${activeReq.id}_${activeReq.media.name}_s${activeReq.season}_e${activeReq.episode}"

    // Load this specific episode's saved timestamp when changing episodes
    LaunchedEffect(currentEpisodeKey) {
        val saved = if (activeReq.initialPositionMs > 0L) {
            activeReq.initialPositionMs
        } else {
            WatchHistoryStore.getSavedPosition(
                context = context,
                id = activeReq.id,
                mediaName = activeReq.media.name,
                season = activeReq.season,
                episode = activeReq.episode,
            )
        }
        resumePendingMs = saved
        positionMs = saved
    }

    // NEVER include selectedSubtitle here — captions load live without reloading video!
    LaunchedEffect(activeStreamUrl, activeHeaders) {
        if (activeStreamUrl.startsWith("http")) {
            errorMessage = null
            if (exoPlayer.playbackState != Player.STATE_READY) {
                isBuffering = true
            }
            okDataSourceFactory.setDefaultRequestProperties(activeHeaders)
            val isSameEpisode = loadedEpisodeKey == currentEpisodeKey
            val startAt = when {
                !isSameEpisode -> resumePendingMs.coerceAtLeast(0L) // Fresh episode or its own saved time
                resumePendingMs > 0L -> resumePendingMs
                else -> exoPlayer.currentPosition.coerceAtLeast(0L) // Server/subtitle switch on same episode
            }
            loadedEpisodeKey = currentEpisodeKey
            resumePendingMs = 0L
            val builder = MediaItem.Builder().setUri(activeStreamUrl)
            val resolvedMime = detectMimeType(activeStreamUrl)
                ?: if (activeStreamIsHls || activeStreamUrl.contains("parse-flixcloud", true) || activeStreamUrl.contains("m3u8", true)) {
                    MimeTypes.APPLICATION_M3U8
                } else {
                    null
                }
            resolvedMime?.let(builder::setMimeType)
            exoPlayer.setMediaItem(builder.build(), startAt)
            exoPlayer.prepare()
            // Guard against stuck/fake loading spinner if ExoPlayer stays READY on same media
            delay(450L)
            if (exoPlayer.playbackState == Player.STATE_READY && isBuffering) {
                isBuffering = false
            }
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.stop()
        }
    }

    LaunchedEffect(speedIndex, tempBoost2x) {
        exoPlayer.setPlaybackSpeed(if (tempBoost2x) 2.0f else speeds[speedIndex])
    }

    // Progress polling + WatchHistoryStore autosave every 5s
    LaunchedEffect(activeStreamUrl, isPlaying) {
        var tick = 0
        while (activeStreamUrl.startsWith("http")) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            tick++
            if (isPlaying && tick % 14 == 0) {
                saveProgressNow()
            }
            delay(350L)
        }
    }

    LaunchedEffect(showControls, isPlaying, showSourceSheet, showSubtitleSheet, showAudioSheet, showSettingsSheet, showWrongShowSheet) {
        if (showControls && isPlaying && !showSourceSheet && !showSubtitleSheet && !showAudioSheet && !showSettingsSheet && !showWrongShowSheet) {
            delay(3500L)
            showControls = false
        }
    }

    val playerViewport: @Composable (Modifier) -> Unit = { vpModifier ->
        var vpWidth by remember { mutableIntStateOf(1) }
        var vpHeight by remember { mutableIntStateOf(1) }
        val vpWidthState by rememberUpdatedState(vpWidth)
        val vpHeightState by rememberUpdatedState(vpHeight)
        var dragMode by remember { mutableStateOf<String?>(null) } // "horiz", "bright", "vol"
        var dragStartPosMs by remember { mutableLongStateOf(0L) }
        var accumDragX by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = vpModifier
                .background(Color.Black)
                .onSizeChanged { vpWidth = it.width.coerceAtLeast(1); vpHeight = it.height.coerceAtLeast(1) }
                .pointerInput(exoPlayer, activeStreamUrl, isFullscreen, isMinimized) {
                    detectTapGestures(
                        onTap = {
                            if (isMinimized) {
                                haptics?.play(HapticCue.SHEET_OPEN)
                                onMinimizedChange(false)
                            } else {
                                showControls = !showControls
                            }
                        },
                        onDoubleTap = { offset ->
                            // Gestures disabled in portrait mode
                            if (isMinimized || !isFullscreen || !prefs.gestureDoubleTap || !activeStreamUrl.startsWith("http")) return@detectTapGestures
                            if (offset.x < vpWidth / 2f) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                flashHud("-10s", Icons.Rounded.SkipPrevious)
                            } else {
                                val tgt = (exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                                exoPlayer.seekTo(tgt)
                                flashHud("+10s", Icons.Rounded.SkipNext)
                            }
                            haptics?.play(HapticCue.TAP)
                        },
                        onLongPress = {
                            if (isFullscreen && prefs.gestureLongPress2x && activeStreamUrl.startsWith("http")) {
                                tempBoost2x = true
                                flashHud("2x", null)
                                haptics?.play(HapticCue.TAP)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (tempBoost2x) {
                                tempBoost2x = false
                                hudLabel = null
                            }
                        },
                    )
                }
                .pointerInput(exoPlayer, activeStreamUrl, prefs, isFullscreen, isMinimized) {
                    var startX = 0f
                    var totalX = 0f
                    var totalY = 0f
                    var volAccum = 0f
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            // Reset axis lock for each new gesture
                            dragMode = null
                            dragThresholdCrossed = false
                            startX = startOffset.x
                            totalX = 0f
                            totalY = 0f
                            accumDragX = 0f
                            volAccum = 0f
                            dragStartPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        },
                        onDragEnd = {
                            if (isMinimized) {
                                if (totalY < -55f) {
                                    haptics?.play(HapticCue.SHEET_OPEN)
                                    onMinimizedChange(false)
                                } else {
                                    scope.launch { collapseAnim.animateTo(1f, ZenkaiMotion.Morph) }
                                }
                            } else if (!isFullscreen) {
                                // Portrait swipe UP -> fullscreen, swipe DOWN -> seamless Mini Player (no reload!)
                                if (totalY < -85f && abs(totalY) > abs(totalX) * 1.2f) {
                                    haptics?.play(HapticCue.TAP)
                                    scope.launch { collapseAnim.animateTo(0f, ZenkaiMotion.Morph) }
                                    isFullscreen = true
                                } else if (totalY > 85f && abs(totalY) > abs(totalX) * 1.2f) {
                                    haptics?.play(HapticCue.SHEET_CLOSE)
                                    saveProgressNow()
                                    onMinimizedChange(true)
                                    scope.launch { collapseAnim.animateTo(1f, ZenkaiMotion.Morph) }
                                } else {
                                    scope.launch { collapseAnim.animateTo(0f, ZenkaiMotion.Morph) }
                                }
                            } else if (dragMode == "horiz" && prefs.gestureSeek && exoPlayer.duration > 0L) {
                                val deltaMs = (accumDragX / vpWidthState * 90_000f).toLong()
                                val target = (dragStartPosMs + deltaMs).coerceIn(0L, exoPlayer.duration)
                                exoPlayer.seekTo(target)
                            }
                            dragMode = null
                            dragThresholdCrossed = false
                        },
                        onDragCancel = {
                            dragMode = null
                            dragThresholdCrossed = false
                            scope.launch {
                                collapseAnim.animateTo(if (isMinimized) 1f else 0f, ZenkaiMotion.Morph)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            totalX += dragAmount.x
                            totalY += dragAmount.y
                            if (isMinimized) {
                                if (totalY < 0f && abs(totalY) > abs(totalX)) {
                                    val next = (1f + (totalY / 500f)).coerceIn(0f, 1f)
                                    scope.launch { collapseAnim.snapTo(next) }
                                    change.consume()
                                }
                                return@detectDragGestures
                            }
                            // Portrait mode handles finger-following swipe down (mini player) & swipe up (fullscreen)
                            if (!isFullscreen) {
                                if (totalY > 0f && abs(totalY) > abs(totalX)) {
                                    val nextFrac = (totalY / 520f).coerceIn(0f, 1f)
                                    scope.launch { collapseAnim.snapTo(nextFrac) }
                                    val crossed = totalY > 85f
                                    if (crossed != dragThresholdCrossed) {
                                        dragThresholdCrossed = crossed
                                        haptics?.play(HapticCue.TICK)
                                    }
                                    change.consume()
                                } else if (abs(totalY) > 20f && abs(totalY) > abs(totalX)) {
                                    change.consume()
                                }
                                return@detectDragGestures
                            }
                            if (!activeStreamUrl.startsWith("http")) return@detectDragGestures

                            // Lock axis ONCE after a 16px deadzone so vertical swipes never drift into Seek!
                            if (dragMode == null) {
                                if (abs(totalX) < 16f && abs(totalY) < 16f) return@detectDragGestures
                                dragMode = if (abs(totalX) > abs(totalY) * 1.25f) {
                                    if (prefs.gestureSeek) "horiz" else "none"
                                } else if (startX < vpWidthState * 0.44f) {
                                    if (prefs.gestureBrightness) "bright" else "none"
                                } else if (startX > vpWidthState * 0.56f) {
                                    if (prefs.gestureVolume) "vol" else "none"
                                } else {
                                    "none"
                                }
                            }
                            if (dragMode == "none") return@detectDragGestures
                            change.consume()

                            when (dragMode) {
                                "horiz" -> {
                                    accumDragX += dragAmount.x
                                    val deltaSec = ((accumDragX / vpWidth) * 90f).roundToInt()
                                    val sign = if (deltaSec >= 0) "+" else ""
                                    flashHud("${sign}${deltaSec}s", null)
                                }
                                "bright" -> {
                                    val delta = -dragAmount.y / (vpHeight * 0.75f)
                                    brightness = (brightness + delta).coerceIn(0.02f, 1f)
                                    activity?.window?.let { w ->
                                        val lp = w.attributes
                                        lp.screenBrightness = brightness
                                        w.attributes = lp
                                    }
                                    flashHud("${(brightness * 100).roundToInt()}%", Icons.Rounded.BrightnessMedium)
                                }
                                "vol" -> {
                                    volAccum += -dragAmount.y
                                    if (abs(volAccum) >= 22f) {
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val step = if (volAccum > 0f) 1 else -1
                                        val next = (curVol + step).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                        flashHud("${(next * 100 / maxVol)}%", Icons.AutoMirrored.Rounded.VolumeUp)
                                        volAccum = 0f
                                    }
                                }
                            }
                        },
                    )
                },
        ) {
            if (activeStreamUrl.startsWith("http")) {
                key(hdrSurfaceEnabled) {
                    val layoutRes = if (hdrSurfaceEnabled) R.layout.zenkai_player_surface else R.layout.zenkai_player_texture
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                                useController = false
                                keepScreenOn = true
                                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
                                subtitleView?.visibility = View.GONE
                                player = exoPlayer
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        update = { pv ->
                            pv.resizeMode = when (aspectMode) {
                                1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                val subSp = 13.5f * (prefs.subSizePercent / 100f)
                val baseBottomPad = if (showControls) 66.dp else (4f + prefs.subOffsetPercent * 0.56f).dp
                val subColor = if (subPresetIdx == 3) Color(0xFFF5F2E9) else Color.White
                val subBgAlpha = prefs.subBgOpacityPercent / 100f
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = baseBottomPad),
                ) {
                    val liveExternalCue = if (selectedSubtitle != null && externalCues.isNotEmpty()) {
                        externalCues.firstOrNull { positionMs in it.first..it.second }?.third.orEmpty()
                    } else ""
                    AnimatedContent(
                        targetState = if (selectedSubtitle != null) liveExternalCue.ifBlank { cueText } else "",
                        transitionSpec = {
                            (fadeIn(tween(150)) + slideInVertically(tween(150)) { it / 4 }) togetherWith
                                fadeOut(tween(110))
                        },
                        label = "subtitle_cue_anim",
                    ) { text ->
                        if (text.isNotBlank()) {
                            Text(
                                text = text,
                                color = subColor,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = if (prefs.subBold || subPresetIdx == 2) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = (if (isFullscreen) subSp + 1f else subSp - 1.5f).sp,
                                lineHeight = (subSp + 4f).sp,
                                style = TextStyle(
                                    shadow = if (prefs.subShadow) {
                                        androidx.compose.ui.graphics.Shadow(
                                            color = Color.Black,
                                            offset = androidx.compose.ui.geometry.Offset(0f, 2f),
                                            blurRadius = 6f,
                                        )
                                    } else null,
                                ),
                                modifier = Modifier
                                    .let { mod ->
                                        if (subBgAlpha > 0.01f) {
                                            mod.clip(RoundedCornerShape(5.dp))
                                                .background(Color.Black.copy(alpha = subBgAlpha))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        } else {
                                            mod.padding(horizontal = 3.dp, vertical = 1.dp)
                                        }
                                    },
                            )
                        }
                    }
                }
            }

            // Gesture HUD Pill
            hudLabel?.let { lbl ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    hudIcon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    Text(lbl, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // Netflix-style monochrome Opening Overlay (while resolving the stream)
            if (resolving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.90f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    ) {
                        Text(
                            text = activeReq.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isFullscreen) 30.sp else 20.sp,
                            letterSpacing = (-0.05).em,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        val openSub = if (activeReq.media == Media.MOVIES) {
                            selectedSource?.name ?: "Loading stream"
                        } else {
                            val epN = activeReq.episodeTitle?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                            "S${activeReq.season} · E${activeReq.episode}$epN"
                        }
                        Text(
                            text = openSub,
                            color = ZenkaiTokens.TextSubtitle,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
            } else if (errorMessage != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141414))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(errorMessage.orEmpty(), color = Color.White, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sources.isNotEmpty()) PlayerActionPill(icon = Icons.Rounded.Dns, label = "Switch Source", onClick = { showSourceSheet = true })
                        if (activeReq.media != Media.ANIME) PlayerActionPill(icon = Icons.Rounded.Search, label = "Wrong show?", onClick = { showWrongShowSheet = true })
                    }
                }
            }

            // Netflix-style monochrome Pause Overlay (Show info + Episode/Season switcher in fullscreen)
            if (isFullscreen && !isPlaying && !isBuffering && !resolving && errorMessage == null && activeStreamUrl.startsWith("http") && !showEpisodeSwitchSheet && !showSettingsSheet && !showSourceSheet && !showSubtitleSheet && !showAudioSheet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            showControls = !showControls
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 36.dp)
                            .fillMaxWidth(0.68f),
                    ) {
                        Text("You're watching", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeReq.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            letterSpacing = (-0.05).em,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (activeReq.media != Media.MOVIES) {
                            Spacer(Modifier.height(4.dp))
                            val epN = activeReq.episodeTitle?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                            Text("S${activeReq.season} · E${activeReq.episode}$epN", color = ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (activeReq.synopsis.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(activeReq.synopsis, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerActionPill(icon = Icons.Rounded.PlayArrow, label = "Resume", active = true, onClick = { exoPlayer.play() })
                            if (activeReq.units.isNotEmpty() || activeReq.seasons.size > 1) {
                                PlayerActionPill(label = "Episodes & Seasons", onClick = { showEpisodeSwitchSheet = true })
                            }
                        }
                    }
                }
            }

            // Overlay top bar
            AnimatedVisibility(
                visible = (showControls || resolving || isBuffering || errorMessage != null) && collapseProgress < 0.18f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.72f), 1f to Color.Transparent))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .clickable {
                            haptics?.play(HapticCue.TAP)
                            saveProgressNow()
                            if (isFullscreen) isFullscreen = false else onBack()
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(18.dp)) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                                .background(if (selectedSubtitle != null) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.48f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    showSubtitleSheet = true
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ClosedCaption,
                                contentDescription = "Captions",
                                tint = if (captionStatus == "error") Color(0xFFFF6B6B) else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (videoQualities.size > 1 || movieBoxQualities.size > 1) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        showQualitySheet = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.HighQuality, "Quality", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                        if (audioTracks.size > 1 || movieDubs.size > 1) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        showAudioSheet = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Audiotrack, "Audio", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable {
                                haptics?.play(HapticCue.TAP)
                                showSettingsSheet = true
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Tune, "Settings", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable {
                                haptics?.play(HapticCue.TAP)
                                isFullscreen = !isFullscreen
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Center transport controls: Prev Episode | Play/Pause | Next Episode
            if (activeStreamUrl.startsWith("http") && !resolving && errorMessage == null) {
                AnimatedVisibility(
                    visible = showControls && collapseProgress < 0.18f,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = if (hasPrevEp) 0.48f else 0.20f))
                                .clickable(enabled = hasPrevEp) {
                                    haptics?.play(HapticCue.TAP)
                                    saveProgressNow()
                                    goToEpisode(activeReq.episode - 1)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous Episode", tint = Color.White.copy(alpha = if (hasPrevEp) 1f else 0.35f), modifier = Modifier.size(26.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    if (exoPlayer.isPlaying) { saveProgressNow(); exoPlayer.pause() } else exoPlayer.play()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Pause" else "Play", tint = Color.Black, modifier = Modifier.size(32.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = if (hasNextEp) 0.48f else 0.20f))
                                .clickable(enabled = hasNextEp) {
                                    haptics?.play(HapticCue.TAP)
                                    saveProgressNow()
                                    goToEpisode(activeReq.episode + 1)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipNext, "Next Episode", tint = Color.White.copy(alpha = if (hasNextEp) 1f else 0.35f), modifier = Modifier.size(26.dp))
                        }
                    }
                }

                // Hair-thin 2dp monochrome progress line ONLY in portrait when controls are hidden
                if (!showControls && !isFullscreen && durationMs > 0L) {
                    val isLiveStream = activeReq.id.startsWith("livetv_") || activeReq.metaLine?.startsWith("Live TV", ignoreCase = true) == true
                    if (!isLiveStream) {
                        val idleFrac = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(idleFrac)
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.90f)),
                        )
                    }
                    }
                }

                // Seamless borderless bottom timeline bar (no box/outline covering the timeline)
                AnimatedVisibility(
                    visible = showControls && collapseProgress < 0.18f,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.72f),
                                ),
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        val isLiveStream = activeReq.id.startsWith("livetv_") || activeReq.metaLine?.startsWith("Live TV", ignoreCase = true) == true
                        if (isLiveStream) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF3B30)),
                                    )
                                    Text(
                                        text = "LIVE",
                                        color = Color.White,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.08.em,
                                    )
                                }
                                Text(aspectModes[aspectMode], color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                            }
                        } else {
                            val frac = if (isSeeking) seekFraction else if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                            SlimSeekBar(
                                fraction = frac,
                                onSeekChange = { f -> isSeeking = true; seekFraction = f },
                                onSeekEnd = { f ->
                                    if (durationMs > 0L) exoPlayer.seekTo((f * durationMs).toLong())
                                    isSeeking = false
                                },
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${formatDuration(if (isSeeking) (seekFraction * durationMs).toLong() else positionMs)} / ${formatDuration(durationMs)}", color = ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("${speeds[speedIndex]}x · ${aspectModes[aspectMode]}", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .clickable {
                                                haptics?.play(HapticCue.TAP)
                                                val target = (exoPlayer.currentPosition + 85_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                                exoPlayer.seekTo(target)
                                                hudLabel = "Super Skip +85s"
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("+85s", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val miniBarHeight = 76.dp
        val miniBarHorizontalMargin = ZenkaiTokens.NavBarMarginH
        val miniBarBottomGap = ZenkaiTokens.NavBarHeight + (ZenkaiTokens.NavBarMarginV * 2) + ZenkaiTokens.MiniPlayerBottomSpacing + navBarBottom
        val miniBarTopY = maxHeight - miniBarBottomGap - miniBarHeight

        val fullVideoHeight = maxWidth * (9f / 16f)
        val miniVideoWidth = 112.dp
        val miniVideoHeight = 63.dp

        val p = collapseProgress.coerceIn(0f, 1f)
        val currentBgAlpha = if (isFullscreen) 1f else (1f - p * 1.15f).coerceIn(0f, 1f)
        val detailsAlpha = (1f - p * 1.85f).coerceIn(0f, 1f)
        val miniChromeAlpha = ((p - 0.42f) / 0.48f).coerceIn(0f, 1f)

        val videoX = lerp(0.dp, miniBarHorizontalMargin + 7.dp, p)
        val videoY = lerp(statusBarTop, miniBarTopY + (miniBarHeight - miniVideoHeight) / 2f, p)
        val videoW = lerp(maxWidth, miniVideoWidth, p)
        val videoH = lerp(fullVideoHeight, miniVideoHeight, p)
        val videoCorner = lerp(0.dp, 10.dp, p)

        // Seamless fading black background (keeps underlying screen visible as you swipe down!)
        if (currentBgAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZenkaiTokens.Background.copy(alpha = currentBgAlpha)),
            )
        }

        if (isFullscreen) {
            playerViewport(Modifier.fillMaxSize())
        } else {
            // Portrait details list fades & slides down as the video shrinks into mini player
            if (detailsAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = statusBarTop + fullVideoHeight)
                        .graphicsLayer {
                            alpha = detailsAlpha
                            translationY = p * 140.dp.toPx()
                        },
                ) {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 36.dp)) {
                    item(key = "wp_info") {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp)) {
                            Text(activeReq.title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.04).em, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            val epSummary = if (activeReq.media == Media.MOVIES) {
                                activeReq.metaLine.ifBlank { "Movie · ${selectedSource?.name ?: "MovieBox"}" }
                            } else {
                                val epName = activeReq.episodeTitle?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                                "S${activeReq.season} · E${activeReq.episode}$epName"
                            }
                            Text(epSummary, color = ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (activeReq.metaLine.isNotBlank() && activeReq.media != Media.MOVIES) {
                                Spacer(Modifier.height(2.dp))
                                Text(activeReq.metaLine, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                            }
                        }
                    }

                    item(key = "wp_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayerActionPill(
                                icon = Icons.Rounded.Dns,
                                label = selectedSource?.name ?: "Sources",
                                onClick = { haptics?.play(HapticCue.TAP); showSourceSheet = true },
                            )
                            if (activeReq.media == Media.ANIME) {
                                PlayerActionPill(
                                    label = if (isDub) "DUB" else "SUB",
                                    active = isDub,
                                    onClick = {
                                        haptics?.play(HapticCue.TAP)
                                        val nextDub = !isDub
                                        val match = audioTracks.firstOrNull { tr ->
                                            val k = "${tr.label} ${tr.detail}".lowercase()
                                            if (nextDub) k.contains("eng") || k == "en" || k.contains("english") || k.contains("dub")
                                            else k.contains("jpn") || k == "ja" || k.contains("japan") || k.contains("native")
                                        }
                                        isDub = nextDub
                                        if (match != null) {
                                            // Instant in-stream language switch — NO reload, NO "unavailable" error!
                                            errorMessage = null
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(
                                                    androidx.media3.common.TrackSelectionOverride(match.group.mediaTrackGroup, listOf(match.trackIndex)),
                                                )
                                                .build()
                                        }
                                    },
                                )
                            }
                            PlayerActionPill(
                                icon = Icons.Rounded.ClosedCaption,
                                label = selectedSubtitle?.let { "CC: ${it.language}" } ?: "Subtitles",
                                onClick = { haptics?.play(HapticCue.TAP); showSubtitleSheet = true },
                            )
                            if (audioTracks.size > 1 || movieDubs.size > 1) {
                                PlayerActionPill(icon = Icons.Rounded.Audiotrack, label = "Audio", onClick = { haptics?.play(HapticCue.TAP); showAudioSheet = true })
                            }
                            PlayerActionPill(
                                icon = if (curWatchStatus != null) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                label = curWatchStatus?.label ?: "Add to List",
                                active = curWatchStatus != null,
                                onClick = { haptics?.play(HapticCue.TAP); showWatchlistSheet = true },
                            )
                            if (activeReq.media == Media.ANIME && sources.none { it.id.contains("animesalt") || it.id.contains("acdn") }) {
                                PlayerActionPill(
                                    icon = Icons.Rounded.Language,
                                    label = if (searchingMultiLang) "Searching..." else "Multi-Lang",
                                    onClick = {
                                        if (searchingMultiLang) return@PlayerActionPill
                                        haptics?.play(HapticCue.TAP)
                                        searchingMultiLang = true
                                        scope.launch {
                                            val aniId = activeReq.id.toIntOrNull() ?: 0
                                            val found = DirectStreamResolver.searchMultiLangServer(aniId, activeReq.episode, activeReq.title)
                                            searchingMultiLang = false
                                            if (found != null && found.streamUrl.startsWith("http")) {
                                                val opt = VideoSourceOption(
                                                    id = found.serverId,
                                                    name = "ACDN (Multi-Lang)",
                                                    badge = "Regional Dub",
                                                    streamUrl = found.streamUrl,
                                                    headers = found.headers,
                                                )
                                                sources = (listOf(opt) + sources).distinctBy { it.id }
                                                selectedSource = opt
                                                activeStreamUrl = opt.streamUrl
                                                activeStreamIsHls = found.isHls
                                                activeHeaders = opt.headers
                                                errorMessage = null
                                                android.widget.Toast.makeText(context, "Found multi-lang ACDN server!", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                android.widget.Toast.makeText(context, "No multi-lang server found for this anime", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                )
                            }
                            PlayerActionPill(icon = Icons.Rounded.Search, label = "Wrong show?", onClick = { haptics?.play(HapticCue.TAP); showWrongShowSheet = true })
                            PlayerActionPill(icon = Icons.Rounded.Tune, label = "Settings", onClick = { haptics?.play(HapticCue.TAP); showSettingsSheet = true })
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (activeReq.synopsis.isNotBlank()) {
                        item(key = "wp_synopsis") {
                            Text(
                                text = activeReq.synopsis,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding).clickable { synopsisExpanded = !synopsisExpanded },
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    if (watchOrderItems.isNotEmpty()) {
                        item(key = "wp_watch_order_hdr") {
                            Spacer(Modifier.height(14.dp))
                            SettingsGroupLabel("Watch Order")
                        }
                        item(key = "wp_watch_order_row") {
                            LazyRow(contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(watchOrderItems, key = { "${it.first}_${it.second.id}" }) { (badgeLabel, item) ->
                                    Column(
                                        modifier = Modifier.width(116.dp).clickable {
                                            haptics?.play(HapticCue.TAP)
                                            saveProgressNow()
                                            onSelectRelated(item)
                                        },
                                    ) {
                                        Box(modifier = Modifier.size(width = 116.dp, height = 154.dp).clip(RoundedCornerShape(16.dp)).background(ZenkaiTokens.SurfaceVariant)) {
                                            if (!item.imageUrl.isNullOrBlank()) {
                                                AsyncImage(model = item.imageUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            }
                                            Text(
                                                text = badgeLabel,
                                                color = Color.Black,
                                                fontFamily = ZenkaiInterFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.White.copy(alpha = 0.92f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(item.title, color = ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (item.subtitle.isNotBlank()) {
                                            Text(item.subtitle, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeReq.seasons.size > 1) {
                        item(key = "wp_seasons_hdr") { SettingsGroupLabel("Watch Order · Seasons") }
                        item(key = "wp_seasons") {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeReq.seasons.forEach { season ->
                                    val tag = when {
                                        season.seasonNumber < activeReq.season -> " · Before"
                                        season.seasonNumber > activeReq.season -> " · After"
                                        else -> ""
                                    }
                                    ZenkaiChip(
                                        label = "${season.name}$tag",
                                        selected = season.seasonNumber == activeReq.season,
                                        onClick = { haptics?.play(HapticCue.TAP); activeReq = activeReq.copy(season = season.seasonNumber, episode = 1, initialPositionMs = 0L); resumePendingMs = 0L },
                                    )
                                }
                            }
                        }
                    }

                    if (activeReq.units.isNotEmpty()) {
                        val chunkSize = 25
                        val totalChunks = ((activeReq.units.size - 1) / chunkSize) + 1
                        val safeChunk = selectedChunk.coerceIn(0, (totalChunks - 1).coerceAtLeast(0))
                        val visibleUnits = if (activeReq.units.size > chunkSize) {
                            val s = safeChunk * chunkSize
                            activeReq.units.subList(s, minOf(s + chunkSize, activeReq.units.size))
                        } else activeReq.units

                        item(key = "wp_ep_hdr") {
                            Spacer(Modifier.height(8.dp))
                            SettingsGroupLabel("Episodes (${activeReq.units.size})")
                        }
                        if (activeReq.units.size > chunkSize) {
                            item(key = "wp_ep_chunks") {
                                var chunkMenuOpen by remember { mutableStateOf(false) }
                                val curStart = safeChunk * chunkSize + 1
                                val curEnd = minOf((safeChunk + 1) * chunkSize, activeReq.units.size)
                                Box(modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .clickable { haptics?.play(HapticCue.TAP); chunkMenuOpen = !chunkMenuOpen }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text("Episodes $curStart–$curEnd", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        Text(if (chunkMenuOpen) "▴" else "▾", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                    }
                                    androidx.compose.material3.DropdownMenu(
                                        expanded = chunkMenuOpen,
                                        onDismissRequest = { chunkMenuOpen = false },
                                        containerColor = Color(0xFF080808),
                                    ) {
                                        repeat(totalChunks) { idx ->
                                            val s = idx * chunkSize + 1
                                            val e = minOf((idx + 1) * chunkSize, activeReq.units.size)
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Episodes $s–$e",
                                                        color = if (idx == safeChunk) Color.White else ZenkaiTokens.TextSubtitle,
                                                        fontFamily = ZenkaiInterFontFamily,
                                                        fontWeight = if (idx == safeChunk) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 13.sp,
                                                    )
                                                },
                                                onClick = {
                                                    selectedChunk = idx
                                                    chunkMenuOpen = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(visibleUnits, key = { it.id }) { unit ->
                            val epNum = parseEpisodeNum(unit.id)
                            val isCurrent = epNum == activeReq.episode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 5.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isCurrent) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable { haptics?.play(HapticCue.TAP); saveProgressNow(); goToEpisode(epNum) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(width = 112.dp, height = 64.dp).clip(RoundedCornerShape(10.dp)).background(ZenkaiTokens.SurfaceVariant)) {
                                    if (!unit.thumbnailUrl.isNullOrBlank()) AsyncImage(model = unit.thumbnailUrl, contentDescription = unit.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(unit.title, color = if (isCurrent) Color.White else ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!unit.subtitle.isNullOrBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(unit.subtitle, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (isCurrent) Icon(Icons.Rounded.PlayArrow, "Playing", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (activeReq.related.isNotEmpty()) {
                        item(key = "wp_rel_hdr") {
                            Spacer(Modifier.height(14.dp))
                            SettingsGroupLabel("More Like This")
                        }
                        item(key = "wp_rel_row") {
                            LazyRow(contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(activeReq.related, key = { "${it.media.name}_${it.id}" }) { rel ->
                                    Column(modifier = Modifier.width(110.dp).clickable { haptics?.play(HapticCue.TAP); saveProgressNow(); onSelectRelated(rel) }) {
                                        Box(modifier = Modifier.size(width = 110.dp, height = 148.dp).clip(RoundedCornerShape(16.dp)).background(ZenkaiTokens.SurfaceVariant)) {
                                            if (!rel.imageUrl.isNullOrBlank()) AsyncImage(model = rel.imageUrl, contentDescription = rel.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(rel.title, color = ZenkaiTokens.TextPrimaryCard, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }

            // Floating frosted glass mini player chrome card (sits behind the live shrinking video thumbnail)
            if (miniChromeAlpha > 0.01f) {
                FrostedChromeGlass(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(18.dp),
                    outlineCornerRadius = 18.dp,
                    modifier = Modifier
                        .offset(x = miniBarHorizontalMargin, y = miniBarTopY)
                        .width(maxWidth - miniBarHorizontalMargin * 2)
                        .height(miniBarHeight)
                        .graphicsLayer { alpha = miniChromeAlpha }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptics?.play(HapticCue.SHEET_OPEN)
                            onMinimizedChange(false)
                        }
                        .pointerInput(Unit) {
                            var dyAccum = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dyAccum = 0f },
                                onDragEnd = {
                                    if (dyAccum < -60f) {
                                        haptics?.play(HapticCue.SHEET_OPEN)
                                        onMinimizedChange(false)
                                    } else if (dyAccum > 70f) {
                                        haptics?.play(HapticCue.SHEET_CLOSE)
                                        saveProgressNow()
                                        onBack()
                                    }
                                    dyAccum = 0f
                                },
                                onDragCancel = { dyAccum = 0f },
                            ) { _, dy -> dyAccum += dy }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = miniVideoWidth + 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeReq.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (activeReq.media == Media.MOVIES) {
                                    if (isPlaying) "Playing · Movie" else "Paused · Movie"
                                } else {
                                    "S${activeReq.season} · E${activeReq.episode}" + if (isPlaying) " · Playing" else " · Paused"
                                },
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics?.play(if (isPlaying) HapticCue.PAUSE else HapticCue.PLAY)
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics?.play(HapticCue.SHEET_CLOSE)
                                    saveProgressNow()
                                    onBack()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close mini player",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            // LIVE video surface — NEVER unmounts, smoothly shrinks & shifts into mini player!
            playerViewport(
                Modifier
                    .offset(x = videoX, y = videoY)
                    .width(videoW)
                    .height(videoH)
                    .clip(RoundedCornerShape(videoCorner)),
            )
        }

        // Source Picker
        if (showSourceSheet) {
            MonochromePickerOverlay(title = "Sources (${sources.size})", onDismiss = { showSourceSheet = false }) {
                items(sources, key = { it.id }) { src ->
                    val active = src.id == selectedSource?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                selectedSource = src
                                showSourceSheet = false
                                if (activeReq.media == Media.ANIME) {
                                    val fam = serverFamily(src.id)
                                    lockedServerFamily = fam
                                    updatePrefs { copy(lastAnimeServerFamily = fam) }
                                }
                                if (src.streamUrl.startsWith("http")) {
                                    serverSwitchToken++
                                    resolving = false
                                    errorMessage = null
                                    activeStreamUrl = src.streamUrl
                                    activeHeaders = src.headers
                                } else {
                                    val myToken = ++serverSwitchToken
                                    resolving = true
                                    errorMessage = null
                                    scope.launch {
                                        val ok = resolveAnimeProvider(src)
                                        if (myToken == serverSwitchToken) {
                                            if (!ok) errorMessage = "${src.name} unavailable for this episode."
                                            resolving = false
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(src.name, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(src.badge, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                        }
                        if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Grouped Settings Sheet: Playback | Audio | Captions & Subtitles | Gestures
        if (showSettingsSheet) {
            MonochromePickerOverlay(title = "Player Settings", onDismiss = { showSettingsSheet = false }) {
                item(key = "hdr_section") { SettingsGroupLabel("Playback") }
                item(key = "set_hdr") {
                    SettingToggleItem("Surface Native HDR", prefs.hdrSurfaceEnabled) { on -> updatePrefs { copy(hdrSurfaceEnabled = on) } }
                }
                item(key = "set_autoplay") {
                    SettingToggleItem("Auto-Play Next Episode", prefs.autoPlayNext) { on -> updatePrefs { copy(autoPlayNext = on) } }
                }
                item(key = "set_speed") {
                    SettingRowItem("Playback Speed", "${speeds[speedIndex]}x") { speedIndex = (speedIndex + 1) % speeds.size }
                }
                item(key = "set_aspect") {
                    SettingRowItem("Aspect Ratio", aspectModes[aspectMode]) { aspectMode = (aspectMode + 1) % aspectModes.size }
                }

                item(key = "audio_section") { Spacer(Modifier.height(6.dp)); SettingsGroupLabel("Audio") }
                if (activeReq.media == Media.ANIME) {
                    item(key = "set_audio_mode") {
                        SettingRowItem("Anime Audio Mode", if (isDub) "DUB" else "SUB") { isDub = !isDub }
                    }
                }
                item(key = "set_audio_picker") {
                    SettingRowItem("Audio Track", audioTracks.firstOrNull { it.isSelected }?.label ?: "Default") {
                        showSettingsSheet = false
                        showAudioSheet = true
                    }
                }

                item(key = "cap_section") { Spacer(Modifier.height(6.dp)); SettingsGroupLabel("Captions & Subtitles") }
                item(key = "cap_preview") {
                    val prevSp = (13f * (prefs.subSizePercent / 100f)).coerceIn(9f, 20f)
                    val prevColor = if (prefs.subPresetIdx == 3) Color(0xFFF5F2E9) else Color.White
                    val prevBg = prefs.subBgOpacityPercent / 100f
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp)).background(Color(0xFF000000)).padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sample subtitle preview",
                            color = prevColor,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = if (prefs.subBold || prefs.subPresetIdx == 2) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = prevSp.sp,
                            style = TextStyle(
                                shadow = if (prefs.subShadow) androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(0f, 2f), 6f) else null,
                            ),
                            modifier = Modifier.let { m ->
                                if (prevBg > 0.01f) m.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = prevBg)).padding(horizontal = 10.dp, vertical = 3.dp)
                                else m
                            },
                        )
                    }
                }
                item(key = "set_subpreset") {
                    SettingRowItem("Caption Preset", subPresets[prefs.subPresetIdx]) {
                        val nextIdx = (prefs.subPresetIdx + 1) % subPresets.size
                        val nextBg = when (nextIdx) { 1 -> 0; 2 -> 90; 3 -> 0; else -> 62 }
                        val nextBold = nextIdx == 2
                        val nextShadow = nextIdx != 2
                        updatePrefs { copy(subPresetIdx = nextIdx, subBgOpacityPercent = nextBg, subBold = nextBold, subShadow = nextShadow) }
                    }
                }
                item(key = "set_subsize_pct") {
                    SettingPercentSliderItem("Font Size", prefs.subSizePercent, 60..180) { pct -> updatePrefs { copy(subSizePercent = pct) } }
                }
                item(key = "set_subbg_pct") {
                    SettingPercentSliderItem("Background Opacity", prefs.subBgOpacityPercent, 0..100) { pct -> updatePrefs { copy(subBgOpacityPercent = pct) } }
                }
                item(key = "set_suboff_pct") {
                    SettingPercentSliderItem("Bottom Position", prefs.subOffsetPercent, 0..100) { pct -> updatePrefs { copy(subOffsetPercent = pct) } }
                }
                item(key = "set_subbold") {
                    SettingToggleItem("Bold Captions", prefs.subBold) { on -> updatePrefs { copy(subBold = on) } }
                }
                item(key = "set_subshadow") {
                    SettingToggleItem("Caption Drop Shadow", prefs.subShadow) { on -> updatePrefs { copy(subShadow = on) } }
                }

                item(key = "gest_section") { Spacer(Modifier.height(6.dp)); SettingsGroupLabel("Gestures") }
                item(key = "g_dtap") {
                    SettingToggleItem("Double-Tap Seek (±10s)", prefs.gestureDoubleTap) { on -> updatePrefs { copy(gestureDoubleTap = on) } }
                }
                item(key = "g_bright") {
                    SettingToggleItem("Vertical Swipe · Brightness", prefs.gestureBrightness) { on -> updatePrefs { copy(gestureBrightness = on) } }
                }
                item(key = "g_vol") {
                    SettingToggleItem("Vertical Swipe · Volume", prefs.gestureVolume) { on -> updatePrefs { copy(gestureVolume = on) } }
                }
                item(key = "g_seek") {
                    SettingToggleItem("Horizontal Swipe · Seek", prefs.gestureSeek) { on -> updatePrefs { copy(gestureSeek = on) } }
                }
                item(key = "g_2x") {
                    SettingToggleItem("Long-Press · 2x Speed", prefs.gestureLongPress2x) { on -> updatePrefs { copy(gestureLongPress2x = on) } }
                }
            }
        }

        // Video Quality Picker (shows MovieBox MP4 variants when MovieBox is active, else ExoPlayer HLS tracks)
        if (showQualitySheet) {
            val isMbActive = selectedSource?.id?.startsWith("moviebox") == true && movieBoxQualities.size > 1
            MonochromePickerOverlay(title = "Quality", onDismiss = { showQualitySheet = false }) {
                if (isMbActive) {
                    items(movieBoxQualities, key = { it.id }) { q ->
                        val active = activeStreamUrl == q.streamUrl
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    resumePendingMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    activeStreamUrl = q.streamUrl
                                    activeStreamIsHls = q.streamUrl.contains(".m3u8", ignoreCase = true)
                                    activeHeaders = q.headers
                                    showQualitySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(q.name, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (q.badge.isNotBlank()) Text(q.badge, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                            }
                            if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    item(key = "q_auto") {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .build()
                                    showQualitySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Auto", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                    items(videoQualities, key = { it.id }) { q ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (q.isSelected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    val override = TrackSelectionOverride(q.group.mediaTrackGroup, listOf(q.trackIndex))
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(override)
                                        .build()
                                    showQualitySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(q.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (q.detail.isNotBlank()) Text(q.detail, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp)
                            }
                            if (q.isSelected) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Audio Picker
        if (showAudioSheet) {
            MonochromePickerOverlay(title = "Audio", onDismiss = { showAudioSheet = false }) {
                if (movieDubs.size > 1) {
                    items(movieDubs, key = { "dub_${it.id}" }) { dub ->
                        val active = selectedMovieDubId == dub.id
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { haptics?.play(HapticCue.TAP); selectedMovieDubId = dub.id; showAudioSheet = false }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(dub.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                items(audioTracks, key = { it.id }) { tr ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (tr.isSelected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                manualAudioSelected = true
                                val override = TrackSelectionOverride(tr.group.mediaTrackGroup, listOf(tr.trackIndex))
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                    .setOverrideForType(override)
                                    .build()
                                showAudioSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (tr.detail.isNotBlank()) Text(tr.detail, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp)
                        }
                        if (tr.isSelected) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Subtitles Picker grouped cleanly by Language
        if (showSubtitleSheet) {
            val groupedSubs = remember(subtitles) {
                subtitles.groupBy { it.language }.entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, List<SubtitleTrack>>> { it.key.equals("English", ignoreCase = true) }
                            .thenBy { it.key },
                    )
            }
            var expandedLang by remember(showSubtitleSheet) {
                mutableStateOf(selectedSubtitle?.language ?: "English")
            }
            MonochromePickerOverlay(title = "Subtitles (${groupedSubs.size})", onDismiss = { showSubtitleSheet = false }) {
                item(key = "sub_off") {
                    val active = selectedSubtitle == null
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (active) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                            .clickable { haptics?.play(HapticCue.TAP); selectedSubtitle = null; showSubtitleSheet = false }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Off", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                if (captionStatus == "loading" && selectedSubtitle != null) {
                    item(key = "cap_dl_status") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
                            Text("Downloading ${selectedSubtitle?.language} captions...", color = ZenkaiTokens.TextSubtitle, fontSize = 11.sp)
                        }
                    }
                } else if (captionStatus == "error" && captionError != null) {
                    item(key = "cap_dl_error") {
                        Text(
                            text = "Caption error: $captionError",
                            color = Color(0xFFFF8A80),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else if (captionStatus == "loaded" && externalCues.isNotEmpty() && selectedSubtitle != null) {
                    item(key = "cap_dl_ok") {
                        Text(
                            text = "Loaded ${selectedSubtitle?.language} · ${externalCues.size} cues",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                if (subtitlesLoading) {
                    item(key = "sub_loading") { Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) } }
                } else if (groupedSubs.isEmpty()) {
                    item(key = "sub_empty") { Text("No external subtitles found.", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 12.sp, modifier = Modifier.padding(10.dp)) }
                } else {
                    groupedSubs.forEach { (langName, tracks) ->
                        val isExpanded = expandedLang == langName
                        val langSelected = selectedSubtitle?.language == langName
                        item(key = "sub_lang_$langName") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (langSelected) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        if (tracks.size == 1) {
                                            selectedSubtitle = tracks.first()
                                            showSubtitleSheet = false
                                        } else {
                                            expandedLang = if (isExpanded) "" else langName
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(langName, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(
                                    text = if (tracks.size == 1) tracks.first().source else "${tracks.size} · ${if (isExpanded) "▴" else "▾"}",
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontSize = 11.sp,
                                )
                                if (langSelected) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        if (isExpanded && tracks.size > 1) {
                            items(tracks, key = { it.id }) { track ->
                                val active = selectedSubtitle?.id == track.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable { haptics?.play(HapticCue.TAP); selectedSubtitle = track; showSubtitleSheet = false }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${track.source} · ${track.label.ifBlank { track.language }}",
                                        color = if (active) Color.White else ZenkaiTokens.TextSubtitle,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-player Episodes & Seasons Switcher (Netflix-style monochrome)
        if (showEpisodeSwitchSheet) {
            MonochromePickerOverlay(title = "Episodes & Seasons", onDismiss = { showEpisodeSwitchSheet = false }) {
                if (activeReq.seasons.size > 1) {
                    item(key = "ep_sw_seasons") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            activeReq.seasons.forEach { season ->
                                ZenkaiChip(
                                    label = season.name,
                                    selected = season.seasonNumber == activeReq.season,
                                    onClick = {
                                        haptics?.play(HapticCue.TAP)
                                        saveProgressNow()
                                        activeReq = activeReq.copy(season = season.seasonNumber, episode = 1, initialPositionMs = 0L)
                                        resumePendingMs = 0L
                                    },
                                )
                            }
                        }
                    }
                }
                items(activeReq.units, key = { "sw_${it.id}" }) { unit ->
                    val epNum = parseEpisodeNum(unit.id)
                    val active = epNum == activeReq.episode
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                saveProgressNow()
                                goToEpisode(epNum)
                                showEpisodeSwitchSheet = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(unit.title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!unit.subtitle.isNullOrBlank()) Text(unit.subtitle, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (active) Icon(Icons.Rounded.PlayArrow, "Current", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (showWatchlistSheet) {
            MonochromePickerOverlay(title = "Add to Library", onDismiss = { showWatchlistSheet = false }) {
                items(WatchStatus.entries, key = { it.name }) { st ->
                    val active = curWatchStatus == st
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptics?.play(HapticCue.TAP)
                                scope.launch {
                                    WatchlistStore.setStatus(
                                        context = context,
                                        id = activeReq.id,
                                        media = activeReq.media,
                                        title = activeReq.title,
                                        subtitle = activeReq.metaLine,
                                        imageUrl = activeReq.posterUrl,
                                        status = st,
                                    )
                                }
                                showWatchlistSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(st.label, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (active) Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                if (curWatchStatus != null) {
                    item(key = "wl_remove") {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    scope.launch { WatchlistStore.remove(context, activeReq.id, activeReq.media) }
                                    showWatchlistSheet = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text("Remove from Library", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Extension-based Wrong Show? Search (MovieBox for Movies/Series, title override for Anime)
        if (showWrongShowSheet) {
            WrongShowExtensionOverlay(
                initialQuery = activeReq.title,
                media = activeReq.media,
                scope = scope,
                onDismiss = { showWrongShowSheet = false },
                onPickMovieBox = { subjectId, detailPath, newTitle ->
                    activeReq = activeReq.copy(
                        title = newTitle,
                        overrideSubjectId = subjectId,
                        overrideDetailPath = detailPath,
                        initialPositionMs = 0L,
                    )
                    resumePendingMs = 0L
                    showWrongShowSheet = false
                },
                onPickAnimeTitle = { newTitle ->
                    activeReq = activeReq.copy(title = newTitle, initialPositionMs = 0L)
                    resumePendingMs = 0L
                    showWrongShowSheet = false
                },
            )
        }
    }
}

@Composable
private fun SlimSeekBar(
    fraction: Float,
    onSeekChange: (Float) -> Unit,
    onSeekEnd: (Float) -> Unit,
) {
    val density = LocalDensity.current
    var latestFrac by remember { mutableFloatStateOf(fraction) }
    latestFrac = fraction

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekChange(f)
                    onSeekEnd(f)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onSeekEnd(latestFrac) },
                    onDragCancel = { onSeekEnd(latestFrac) },
                    onDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestFrac = f
                        onSeekChange(f)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbSizePx = with(density) { 10.dp.toPx() }
        val clamped = fraction.coerceIn(0f, 1f)
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f)))
        Box(modifier = Modifier.fillMaxWidth(clamped).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
        Box(
            modifier = Modifier
                .offset { IntOffset(((widthPx - thumbSizePx) * clamped).roundToInt(), 0) }
                .size(10.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun SettingToggleItem(
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onToggle(!checked) }.padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 24.dp)
                .clip(RoundedCornerShape(50))
                .background(if (checked) Color.White else Color.White.copy(alpha = 0.20f))
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color.Black else Color.White.copy(alpha = 0.72f)),
            )
        }
    }
}

@Composable
private fun SettingPercentSliderItem(
    title: String,
    valuePercent: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("${valuePercent}%", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        val frac = ((valuePercent - range.first).toFloat() / (range.last - range.first).coerceAtLeast(1)).coerceIn(0f, 1f)
        SlimSeekBar(
            fraction = frac,
            onSeekChange = { f -> onChange((range.first + f * (range.last - range.first)).roundToInt()) },
            onSeekEnd = { f -> onChange((range.first + f * (range.last - range.first)).roundToInt()) },
        )
    }
}

@Composable
private fun SettingRowItem(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(value, color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun WrongShowExtensionOverlay(
    initialQuery: String,
    media: Media,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit,
    onPickMovieBox: (subjectId: String, detailPath: String, title: String) -> Unit,
    onPickAnimeTitle: (title: String) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) } // id, detailPath, title

    val runExtensionSearch: () -> Unit = {
        val q = query.trim()
        if (q.length >= 2) {
            searching = true
            scope.launch {
                results = withContext(Dispatchers.IO) {
                    runCatching {
                        val type = if (media == Media.MOVIES) "movie" else "tv"
                        MovieBoxResolver.searchManualCandidates(q, type)
                            .map { cand -> Triple(cand.id, cand.url, "${cand.title}${cand.year?.let { " ($it)" }.orEmpty()}") }
                    }.getOrDefault(emptyList())
                }
                searching = false
            }
        }
    }

    LaunchedEffect(Unit) { runExtensionSearch() }

    MonochromePickerOverlay(title = if (media == Media.ANIME) "Wrong show? Extension Search" else "MovieBox Extension Search", onDismiss = onDismiss) {
        item(key = "ws_input") {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF1F1F1F)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontFamily = ZenkaiInterFontFamily, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runExtensionSearch() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text("Go", color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = runExtensionSearch))
            }
            Spacer(Modifier.height(10.dp))
        }
        if (searching) {
            item(key = "ws_loading") { Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp)) } }
        } else if (results.isEmpty()) {
            item(key = "ws_empty") {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("No extension matches found.", color = ZenkaiTokens.TextSubtitle, fontFamily = ZenkaiInterFontFamily, fontSize = 13.sp)
                    if (media == Media.ANIME && query.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        PlayerActionPill(label = "Retry with \"${query.trim()}\"", onClick = { onPickAnimeTitle(query.trim()) })
                    }
                }
            }
        } else {
            items(results, key = { it.first }) { (id, detailPath, title) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (media == Media.ANIME) onPickAnimeTitle(title.substringBefore(" ("))
                            else onPickMovieBox(id, detailPath, title)
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun extractVideoQualities(tracks: Tracks): List<PlayerVideoQuality> {
    val result = mutableListOf<PlayerVideoQuality>()
    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == C.TRACK_TYPE_VIDEO) {
            for (t in 0 until group.length) {
                val fmt = group.getTrackFormat(t)
                val h = fmt.height
                if (h <= 0) continue
                val br = if (fmt.bitrate > 0) "${fmt.bitrate / 1000} kbps" else ""
                result.add(
                    PlayerVideoQuality(
                        id = "vid_${groupIdx}_${t}_$h",
                        trackIndex = t,
                        label = "${h}p",
                        detail = listOfNotNull(
                            if (fmt.width > 0) "${fmt.width}×$h" else null,
                            br.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        height = h,
                        isSelected = group.isTrackSelected(t),
                        group = group,
                    ),
                )
            }
        }
    }
    return result.distinctBy { it.height }.sortedByDescending { it.height }
}

private fun extractAudioTracks(tracks: Tracks): List<PlayerAudioTrack> {
    val result = mutableListOf<PlayerAudioTrack>()
    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == C.TRACK_TYPE_AUDIO) {
            for (t in 0 until group.length) {
                val fmt = group.getTrackFormat(t)
                val rawLang = fmt.language?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                val rawLabel = fmt.label?.takeIf { it.isNotBlank() }
                // Skip completely unlabeled/placeholder single tracks so fake "Track 1" never appears
                if (rawLang == null && rawLabel == null) continue
                val langName = rawLang?.let(SubtitleRepository::normalizeLanguage).orEmpty()
                val channels = when (fmt.channelCount) {
                    1 -> "Mono"; 2 -> "Stereo"; 6 -> "5.1"; 8 -> "7.1"
                    else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                }
                val codec = fmt.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()
                val label = rawLabel ?: langName
                result.add(
                    PlayerAudioTrack(
                        id = "audio_${groupIdx}_$t",
                        trackIndex = t,
                        label = label,
                        detail = listOf(langName, channels, codec).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                        isSelected = group.isTrackSelected(t),
                        group = group,
                    ),
                )
            }
        }
    }
    return result.distinctBy { "${it.label.lowercase()}|${it.detail.lowercase()}" }
}

@Composable
private fun PlayerActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val fg = if (active) Color.Black else Color.White
        if (icon != null) Icon(icon, label, tint = fg, modifier = Modifier.size(15.dp))
        Text(label, color = fg, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun MonochromePickerOverlay(
    title: String,
    onDismiss: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF080808))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontFamily = ZenkaiInterFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.03).em)
                Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs) else String.format("%02d:%02d", mins, secs)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun parseSubtitleCues(raw: String): List<Triple<Long, Long, String>> {
    if (raw.isBlank()) return emptyList()
    val timeRegex = Regex("""(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})""")
    val cues = mutableListOf<Triple<Long, Long, String>>()
    val blocks = raw.replace("\r\n", "\n").replace("\r", "\n").split(Regex("\n\n+"))
    for (block in blocks) {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val timeIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
        if (timeIdx == -1 || timeIdx + 1 >= lines.size) continue
        val m = timeRegex.find(lines[timeIdx]) ?: continue
        fun toMs(h: String, min: String, s: String, ms: String): Long {
            val hv = h.removeSuffix(":").toLongOrNull() ?: 0L
            return ((hv * 3600L) + (min.toLong() * 60L) + s.toLong()) * 1000L + ms.toLong()
        }
        val startMs = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
        val endMs = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
        val text = lines.drop(timeIdx + 1).joinToString("\n").replace(Regex("<[^>]*>"), "").trim()
        if (text.isNotEmpty() && endMs > startMs) {
            cues.add(Triple(startMs, endMs, text))
        }
    }
    return cues
}
