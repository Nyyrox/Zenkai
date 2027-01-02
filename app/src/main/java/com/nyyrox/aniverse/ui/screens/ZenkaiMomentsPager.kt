package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.foundation.layout.fillMaxHeight
import com.nyyrox.aniverse.ui.components.winter.WinterSnowfall
import kotlin.math.abs
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import android.graphics.Typeface
import android.net.Uri
import android.view.View
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nyyrox.aniverse.R
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.community.HubMoment
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import com.nyyrox.aniverse.ui.components.VerifiedTickWithBubble
import com.nyyrox.aniverse.ui.theme.OutfitFontFamily
import com.nyyrox.aniverse.util.AppHaptics
import com.nyyrox.aniverse.util.UserPreferences
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin

private data class ResolvedMomentMedia(
    val streamUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val isHls: Boolean = true,
    val missingExtension: Boolean = false,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Persistent in-memory cache for resolved Moment streams and feeds so switching tabs or revisiting never reloads. */
private object MomentMediaCache {
    val resolved = ConcurrentHashMap<String, ResolvedMomentMedia>()
    val momentsBySort = ConcurrentHashMap<String, List<HubMoment>>()
    val votesBySort = ConcurrentHashMap<String, Map<Long, Int>>()
    val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()
}

/** Outlives the pager, so a lookup is not thrown away when the person switches tabs. */
private val momentResolveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

private const val STREAM_TTL_MS = 20 * 60 * 1000L
private const val ERROR_TTL_MS = 3 * 60 * 1000L
private const val RESOLVE_TIMEOUT_MS = 15_000L
private const val STALL_TIMEOUT_MS = 25_000L

/** Returns null on failure or timeout, even if the resolver ignores cancellation. */
private suspend fun <T> attemptStream(block: suspend () -> T?): T? {
    val job = momentResolveScope.async {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }
    val result = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { job.await() }
    job.cancel()
    return result
}

private data class HlsAudioOption(
    val label: String,
    val group: TrackGroup,
    val trackIndex: Int,
    val selected: Boolean
)

private enum class MomentAspectMode(val label: String) {
    FIT("Fit"),
    SLIGHT_ZOOM("Zoom"),
    FILL("Fill"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

private val MOMENT_SORTS = listOf(
    "hot" to "Hot",
    "top" to "Top",
    "latest" to "Latest",
    "following" to "Following"
)

private fun isExtensionServerId(serverId: String): Boolean {
    return serverId.startsWith("stremio_") ||
        serverId.startsWith("js_") ||
        serverId.startsWith("cs3_") ||
        serverId.startsWith("aniyomi_")
}

private fun normalizeProviderId(serverId: String, audio: String): String {
    val norm = serverId.lowercase().trim()
    val base = norm.removeSuffix("-sub").removeSuffix("-dub")
    val a = if (audio == "dub") "dub" else "sub"
    return when (base) {
        "megaplay", "hd-2" -> "megaplay-$a"
        "vidstream", "hd-3" -> "vidstream-$a"
        "flixcloud-2", "flixcloud2" -> "flixcloud-2-$a"
        "flixcloud", "hd-1" -> "flixcloud-$a"
        "acdn", "animesalt-direct", "animesalt" -> "animesalt-direct-$a"
        else -> if (norm.endsWith("-sub") || norm.endsWith("-dub")) "$base-$a" else serverId
    }
}

@Composable
private fun ZenkaiFloatingLoader(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "zkMomentLoader")
    val floatY by inf.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "floatY"
    )
    var activeDot by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(360L)
            activeDot = (activeDot + 1) % 3
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xEB000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_zenkai_notification),
                contentDescription = "Zenkai",
                tint = Color.White,
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer { translationY = floatY }
            )

            Text(
                text = "Loading...",
                color = Color(0xFFE4E4E7),
                fontFamily = OutfitFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 3) {
                    val isActive = i == activeDot
                    Box(
                        modifier = Modifier
                            .size(if (isActive) 6.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Color.White else Color(0xFF52525B))
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenkaiMomentsPager(
    vm: MainViewModel,
    currentUserId: String?,
    onAnimeClick: ((Int) -> Unit)? = null,
    onOpenUserProfile: ((String) -> Unit)? = null,
    initialMoments: List<HubMoment>? = null,
    initialMomentId: Long? = null,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isProfileFeed = initialMoments != null

    var sort by remember { mutableStateOf("hot") }
    var moments by remember(initialMoments) {
        mutableStateOf(initialMoments ?: MomentMediaCache.momentsBySort["hot"].orEmpty())
    }
    val myVotes = remember {
        mutableStateMapOf<Long, Int>().apply {
            if (!isProfileFeed) MomentMediaCache.votesBySort["hot"]?.let { putAll(it) }
        }
    }
    var isLoading by remember { mutableStateOf(moments.isEmpty()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(!isProfileFeed) }
    var muted by remember { mutableStateOf(false) }
    var ccEnabled by remember { mutableStateOf(true) }
    var autoplayLoop by remember { mutableStateOf(true) }
    var aspectMode by remember { mutableStateOf(MomentAspectMode.SLIGHT_ZOOM) }
    var showPlaybackSettings by remember { mutableStateOf(false) }
    var audioMenuOpen by remember { mutableStateOf(false) }

    val audioOverrides = remember { mutableStateMapOf<Long, String>() }
    val resolvedCache = MomentMediaCache.resolved
    val hlsAudioTracksMap = remember { mutableStateMapOf<Long, List<HlsAudioOption>>() }
    var resolveTick by remember { mutableIntStateOf(0) }
    val viewedIds = remember { mutableSetOf<Long>() }
    var reportMomentId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteMomentId by remember { mutableStateOf<Long?>(null) }
    var editingMoment by remember { mutableStateOf<HubMoment?>(null) }
    var isSavingMomentEdit by remember { mutableStateOf(false) }

    var commentTargetMoment by remember { mutableStateOf<HubMoment?>(null) }
    var commentOpenTrigger by remember { mutableIntStateOf(0) }

    var cachedToken by remember { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        cachedToken = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
    }

    LaunchedEffect(interactionTick) {
        controlsVisible = true
        delay(3000L)
        controlsVisible = false
    }

    val playerPool = remember { mutableMapOf<Long, ExoPlayer>() }
    val autoRetried = remember { mutableSetOf<String>() }

    // Stop sound when the app is in the background; resume only what was playing.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val resume = mutableListOf<ExoPlayer>()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                resume.clear()
                playerPool.values.filter { it.playWhenReady }.forEach {
                    resume.add(it)
                    it.playWhenReady = false
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                resume.filter { p -> playerPool.values.any { it === p } }.forEach { it.playWhenReady = true }
                resume.clear()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            playerPool.values.forEach { runCatching { it.release() } }
            playerPool.clear()
        }
    }

    suspend fun loadMoments(silent: Boolean = false, append: Boolean = false) {
        val cached = if (!append) MomentMediaCache.momentsBySort[sort].orEmpty() else emptyList()
        if (!append && cached.isNotEmpty() && moments.isEmpty()) {
            moments = cached
            MomentMediaCache.votesBySort[sort]?.let { myVotes.putAll(it) }
            isLoading = false
        }
        if (!silent && !append && moments.isEmpty()) isLoading = true
        if (append) isLoadingMore = true
        loadError = null
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
        cachedToken = token
        val offset = if (append) moments.size else 0
        val requestedSort = sort
        val res = HubRepository.fetchMoments(
            sort = sort,
            limit = 15,
            offset = offset,
            nsfw = UserPreferences.canViewNsfwCached(context),
            token = token
        )
        if (requestedSort != sort) {
            // The tab changed while this was in flight.
            isRefreshing = false
            if (append) isLoadingMore = false
            return
        }
        if (res.error != null) {
            if (!append && moments.isEmpty()) loadError = res.error
        } else if (append) {
            val existing = moments.map { it.id }.toSet()
            val fresh = res.moments.filterNot { it.id in existing }
            moments = moments + fresh
            myVotes.putAll(res.myVotes)
            hasMore = res.moments.size >= 15
            MomentMediaCache.momentsBySort[sort] = moments
            MomentMediaCache.votesBySort[sort] = myVotes.toMap()
        } else {
            moments = res.moments
            myVotes.clear()
            myVotes.putAll(res.myVotes)
            hasMore = res.moments.size >= 15
            MomentMediaCache.momentsBySort[sort] = moments
            MomentMediaCache.votesBySort[sort] = myVotes.toMap()
        }
        isLoading = false
        isRefreshing = false
        isLoadingMore = false
    }

    LaunchedEffect(sort, isProfileFeed) {
        if (isProfileFeed) {
            isLoading = false
            return@LaunchedEffect
        }
        val cached = MomentMediaCache.momentsBySort[sort].orEmpty()
        if (cached.isNotEmpty()) {
            moments = cached
            myVotes.clear()
            MomentMediaCache.votesBySort[sort]?.let { myVotes.putAll(it) }
            isLoading = false
            loadMoments(silent = true)
        } else {
            moments = emptyList()
            loadMoments()
        }
    }

    suspend fun ensureResolved(m: HubMoment, audio: String, preferFallback: Boolean = false) {
        val key = "${m.id}:$audio"
        resolvedCache[key]?.let { old ->
            val age = System.currentTimeMillis() - old.createdAt
            val usable = if (old.streamUrl != null) {
                // Never swap the URL under a live player.
                age < STREAM_TTL_MS || playerPool.containsKey(m.id)
            } else {
                age < ERROR_TTL_MS
            }
            if (usable) return
        }
        if (isExtensionServerId(m.serverId) && ZenkaiPluginManager.findInstalledByServerId(m.serverId) == null) {
            resolvedCache[key] = ResolvedMomentMedia(missingExtension = true)
            resolveTick++
            return
        }
        val aid = m.animeId.toIntOrNull() ?: 0
        if (aid <= 0) {
            resolvedCache[key] = ResolvedMomentMedia(error = "Invalid anime ID")
            resolveTick++
            return
        }
        if (!MomentMediaCache.inFlight.add(key)) {
            // Another lookup is running for this clip: wait for it, then refresh this screen.
            while (key in MomentMediaCache.inFlight) delay(200L)
            resolveTick++
            return
        }
        try {
            val isDub = audio == "dub"
            val normId = normalizeProviderId(m.serverId, audio)
            suspend fun from(provider: String) = attemptStream {
                DirectStreamResolver.resolveDirectStream(
                    anilistId = aid,
                    episode = m.episode,
                    providerId = provider,
                    isDub = isDub,
                    animeTitle = m.animeTitle
                )
            }?.takeIf { it.streamUrl.isNotBlank() }
            suspend fun fromPriority() = attemptStream {
                DirectStreamResolver.resolvePriorityStream(
                    anilistId = aid,
                    episode = m.episode,
                    isDub = isDub,
                    animeTitle = m.animeTitle
                )?.result
            }?.takeIf { it.streamUrl.isNotBlank() }

            val direct = (if (preferFallback) fromPriority() else null)
                ?: from(normId)
                ?: (if (normId != m.serverId) from(m.serverId) else null)
                ?: (if (preferFallback) null else fromPriority())

            resolvedCache[key] = if (direct != null) {
                ResolvedMomentMedia(
                    streamUrl = direct.streamUrl,
                    headers = direct.headers,
                    subtitles = direct.subtitles,
                    isHls = direct.isHls || direct.streamUrl.contains(".m3u8", ignoreCase = true)
                )
            } else {
                ResolvedMomentMedia(error = "Stream unavailable")
            }
        } finally {
            MomentMediaCache.inFlight.remove(key)
            resolveTick++
        }
    }

    fun toggleLike(moment: HubMoment) {
        scope.launch {
            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
            if (token.isNullOrBlank()) {
                Toast.makeText(context, "Sign in to like moments", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val liked = (myVotes[moment.id] ?: 0) == 1
            val nextVal = if (liked) 0 else 1
            myVotes[moment.id] = nextVal
            val score = HubRepository.voteMoment(token, moment.id, nextVal)
            if (score != null) {
                moments = moments.map { if (it.id == moment.id) it.copy(score = score) else it }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // Back from an empty tab returns to Hot instead of leaving Moments.
        BackHandler(enabled = !isProfileFeed && sort != "hot" && moments.isEmpty()) { sort = "hot" }

        if (isLoading) {
            ZenkaiFloatingLoader()
        } else if (moments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF6B6B73), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (loadError != null) "Could not load moments" else "No anime moments yet",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        loadError ?: if (sort == "following") "Follow people to see their moments here." else "Share anime clips directly from the player!",
                        color = Color(0xFFA1A1AA),
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { scope.launch { loadMoments() } },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Refresh")
                    }
                }
            }
        } else {
            val startIdx = remember(initialMomentId, moments) {
                if (initialMomentId == null) 0
                else moments.indexOfFirst { it.id == initialMomentId }.coerceAtLeast(0)
            }
            // A new tab starts at its first clip.
            val pagerState = key(sort) {
                rememberPagerState(initialPage = startIdx, pageCount = { moments.size })
            }
            val currentMoment = moments.getOrNull(pagerState.currentPage)

            LaunchedEffect(pagerState.currentPage, moments, resolveTick, audioOverrides.toMap()) {
                val idx = pagerState.currentPage
                val cur = moments.getOrNull(idx) ?: return@LaunchedEffect
                if (viewedIds.add(cur.id)) {
                    scope.launch { HubRepository.recordMomentViews(listOf(cur.id)) }
                }
                val curAudio = audioOverrides[cur.id] ?: cur.audio
                scope.launch { ensureResolved(cur, curAudio) }
                moments.getOrNull(idx + 1)?.let { nxt ->
                    val nxtAudio = audioOverrides[nxt.id] ?: nxt.audio
                    scope.launch { ensureResolved(nxt, nxtAudio) }
                }
                moments.getOrNull(idx + 2)?.let { nxt2 ->
                    val nxt2Audio = audioOverrides[nxt2.id] ?: nxt2.audio
                    scope.launch { ensureResolved(nxt2, nxt2Audio) }
                }

                if (hasMore && !isLoadingMore && idx >= moments.size - 3) {
                    scope.launch { loadMoments(silent = true, append = true) }
                }

                val keepIds = setOfNotNull(
                    moments.getOrNull(idx - 1)?.id,
                    cur.id,
                    moments.getOrNull(idx + 1)?.id,
                    moments.getOrNull(idx + 2)?.id
                )
                val toRemove = playerPool.keys.filter { it !in keepIds }
                toRemove.forEach { k ->
                    runCatching { playerPool.remove(k)?.release() }
                }

                playerPool.forEach { (id, p) ->
                    if (id == cur.id) {
                        p.volume = if (muted) 0f else 1f
                        p.repeatMode = if (autoplayLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        if (p.playbackState != Player.STATE_ENDED) p.playWhenReady = true
                    } else {
                        p.playWhenReady = false
                    }
                }
            }

            LaunchedEffect(muted, autoplayLoop, ccEnabled) {
                playerPool.values.forEach { p ->
                    p.volume = if (muted) 0f else 1f
                    p.repeatMode = if (autoplayLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    p.trackSelectionParameters = p.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !ccEnabled)
                        .build()
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (pagerState.currentPage == 0 && !isRefreshing) {
                        isRefreshing = true
                        scope.launch { loadMoments(silent = true) }
                    } else {
                        isRefreshing = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val moment = moments[page]
                    val activeAudio = audioOverrides[moment.id] ?: moment.audio
                    val resolved = remember(moment.id, activeAudio, resolveTick) {
                        resolvedCache["${moment.id}:$activeAudio"]
                    }
                    val isCurrentPage = pagerState.currentPage == page
                    var pinchZoomScale by remember(moment.id) { mutableFloatStateOf(0f) } // 0 = not pinched
                    var seekPosMs by remember(moment.id) { mutableLongStateOf(0L) }
                    var playerBuffering by remember(moment.id, activeAudio, resolved?.streamUrl) { mutableStateOf(true) }
                    var userPaused by remember(moment.id) { mutableStateOf(false) }
                    var playerEnded by remember(moment.id, activeAudio, resolved?.streamUrl) { mutableStateOf(false) }
                    var playerError by remember(moment.id, activeAudio, resolved?.streamUrl) { mutableStateOf<String?>(null) }
                    var showHeartBurst by remember(moment.id) { mutableStateOf(false) }
                    var speed2x by remember(moment.id) { mutableStateOf(false) }
                    var currentCues by remember(moment.id, activeAudio, resolved?.streamUrl) { mutableStateOf<List<Cue>>(emptyList()) }
                    val clipDurationMs = (moment.endMs - moment.startMs).coerceAtLeast(1000L)

                    val player = remember(moment.id, activeAudio, resolved?.streamUrl) {
                        val url = resolved?.streamUrl
                        if (url.isNullOrBlank()) null
                        else {
                            playerBuffering = true
                            playerEnded = false
                            userPaused = false
                            playerError = null
                            (playerPool[moment.id] ?: ExoPlayer.Builder(context)
                                .setLoadControl(
                                    DefaultLoadControl.Builder()
                                        .setBufferDurationsMs(15_000, 45_000, 1_200, 2_500)
                                        .setPrioritizeTimeOverSizeThresholds(true)
                                        .setBackBuffer(15_000, true)
                                        .build()
                                )
                                .setBandwidthMeter(
                                    DefaultBandwidthMeter.Builder(context)
                                        .setInitialBitrateEstimate(8_000_000L)
                                        .build()
                                )
                                .build()
                                .also {
                                    playerPool[moment.id] = it
                                }).apply {
                                val dsFactory = ZenkaiPlayerEngine.createDataSourceFactory(
                                    context = context,
                                    headers = resolved.headers,
                                    userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
                                    useCache = true
                                )
                                val subConfigs = resolved.subtitles.mapNotNull { sub ->
                                    if (sub.url.isBlank()) null
                                    else MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                                        .setMimeType(
                                            when {
                                                sub.url.contains(".srt", true) -> MimeTypes.APPLICATION_SUBRIP
                                                sub.url.contains(".ass", true) || sub.url.contains(".ssa", true) -> MimeTypes.TEXT_SSA
                                                else -> MimeTypes.TEXT_VTT
                                            }
                                        )
                                        .setLanguage(sub.language)
                                        .setLabel(sub.label)
                                        .setSelectionFlags(if (sub.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                                        .build()
                                }
                                val mediaItem = MediaItem.Builder()
                                    .setUri(url)
                                    .apply {
                                        if (resolved.isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
                                        if (subConfigs.isNotEmpty()) setSubtitleConfigurations(subConfigs)
                                    }
                                    .setClippingConfiguration(
                                        MediaItem.ClippingConfiguration.Builder()
                                            .setStartPositionMs(moment.startMs)
                                            .setEndPositionMs(moment.endMs)
                                            .build()
                                    )
                                    .build()
                                setMediaSource(DefaultMediaSourceFactory(dsFactory).createMediaSource(mediaItem))
                                repeatMode = if (autoplayLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                volume = if (muted) 0f else 1f
                                trackSelectionParameters = trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !ccEnabled)
                                    .build()
                                prepare()
                                playWhenReady = isCurrentPage
                            }
                        }
                    }

                    DisposableEffect(player, activeAudio, resolved?.streamUrl) {
                        if (player == null) return@DisposableEffect onDispose {}
                        val listener = object : Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                playerBuffering = !player.isPlaying && playbackState == Player.STATE_BUFFERING
                                playerEnded = playbackState == Player.STATE_ENDED && !autoplayLoop
                            }

                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                if (isPlaying) {
                                    playerBuffering = false
                                    playerEnded = false
                                    userPaused = false
                                }
                            }

                            override fun onRenderedFirstFrame() {
                                playerBuffering = false
                            }

                            override fun onCues(cueGroup: CueGroup) {
                                currentCues = cueGroup.cues
                            }

                            override fun onTracksChanged(tracks: Tracks) {
                                val list = buildList {
                                    for (group in tracks.groups) {
                                        if (group.type == C.TRACK_TYPE_AUDIO && group.isSupported) {
                                            for (i in 0 until group.length) {
                                                val fmt = group.getTrackFormat(i)
                                                val lang = fmt.language?.let {
                                                    Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH)
                                                }?.takeIf { it.isNotBlank() }
                                                val lbl = fmt.label?.takeIf { it.isNotBlank() } ?: lang ?: "Track ${size + 1}"
                                                add(HlsAudioOption(lbl, group.mediaTrackGroup, i, group.isTrackSelected(i)))
                                            }
                                        }
                                    }
                                }
                                hlsAudioTracksMap[moment.id] = list
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                playerBuffering = false
                                playerError = error.localizedMessage ?: "Playback failed"
                            }
                        }
                        player.addListener(listener)
                        playerBuffering = !player.isPlaying && player.playbackState != Player.STATE_READY
                        onDispose { player.removeListener(listener) }
                    }

                    // One silent retry with a fresh URL, preferring another server.
                    LaunchedEffect(playerError, isCurrentPage) {
                        val retryKey = "${moment.id}:$activeAudio"
                        if (isCurrentPage && playerError != null && autoRetried.add(retryKey)) {
                            resolvedCache.remove(retryKey)
                            playerPool.remove(moment.id)?.release()
                            resolveTick++
                            // Pager scope: this effect restarts as soon as the error state resets.
                            scope.launch { ensureResolved(moment, activeAudio, preferFallback = true) }
                        }
                    }

                    // A spinner must always end in video or a Retry button.
                    LaunchedEffect(isCurrentPage, player, playerBuffering) {
                        if (isCurrentPage && player != null && playerBuffering) {
                            delay(STALL_TIMEOUT_MS)
                            if (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE) {
                                playerError = "This clip is taking too long to load"
                            }
                        }
                    }

                    LaunchedEffect(isCurrentPage, player, activeAudio, resolved?.streamUrl) {
                        if (player != null && (player.isPlaying || player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED)) {
                            playerBuffering = false
                        }
                        while (isCurrentPage && player != null) {
                            seekPosMs = player.currentPosition.coerceIn(0L, clipDurationMs)
                            if (player.isPlaying || player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED) {
                                playerBuffering = false
                            }
                            delay(150L)
                        }
                    }

                    val targetBaseScale = when {
                        playerEnded -> 0.85f
                        pinchZoomScale != 0f -> pinchZoomScale
                        aspectMode == MomentAspectMode.SLIGHT_ZOOM -> 1.22f
                        else -> 1f
                    }
                    val videoScaleAnim by animateFloatAsState(
                        targetValue = targetBaseScale,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "momentVideoScale"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            // 2-finger pinch zoom
                            .pointerInput(moment.id, aspectMode) {
                                val base = if (aspectMode == MomentAspectMode.SLIGHT_ZOOM) 1.22f else 1f
                                awaitEachGesture {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.size >= 2) {
                                            val zoom = event.calculateZoom()
                                            if (zoom != 1f) {
                                                // Start from what is on screen, so the picture does not jump.
                                                val from = if (pinchZoomScale == 0f) base else pinchZoomScale
                                                pinchZoomScale = (from * zoom).coerceIn(0.85f, 2.5f)
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                        if (event.changes.all { !it.pressed }) break
                                    }
                                    // Close to the default snaps back to it.
                                    if (pinchZoomScale != 0f && abs(pinchZoomScale - base) < 0.08f) pinchZoomScale = 0f
                                }
                            }
                            // Tap: pause/play. Double tap: like. Hold: 2x. Works on the whole page.
                            .pointerInput(moment.id, player) {
                                val current = player ?: return@pointerInput
                                detectTapGestures(
                                    onTap = {
                                        if (current.playbackState == Player.STATE_ENDED) {
                                            current.seekTo(0L)
                                            current.playWhenReady = true
                                            userPaused = false
                                        } else {
                                            val play = !current.playWhenReady
                                            current.playWhenReady = play
                                            userPaused = !play
                                        }
                                        interactionTick++
                                    },
                                    onDoubleTap = {
                                        AppHaptics.tick(context)
                                        if ((myVotes[moment.id] ?: 0) != 1) toggleLike(moment)
                                        showHeartBurst = true
                                        scope.launch {
                                            delay(650L)
                                            showHeartBurst = false
                                        }
                                    },
                                    onLongPress = {
                                        AppHaptics.tick(context)
                                        speed2x = true
                                        current.setPlaybackSpeed(2.0f)
                                    },
                                    onPress = {
                                        // finally: also reset if a swipe cancels the hold.
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            if (speed2x) {
                                                speed2x = false
                                                current.setPlaybackSpeed(1.0f)
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        when {
                            resolved?.missingExtension == true -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .padding(24.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color(0xCC121216))
                                            .padding(20.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text("Download extension to play", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Install ${moment.serverId} in Extensions or watch on another server.",
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 12.sp
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        Button(
                                            onClick = { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Watch Now", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            player != null && playerError == null -> {
                                val aspectModifier = when (aspectMode) {
                                    MomentAspectMode.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f).align(Alignment.Center)
                                    MomentAspectMode.RATIO_4_3 -> Modifier.fillMaxWidth().aspectRatio(4f / 3f).align(Alignment.Center)
                                    else -> Modifier.fillMaxSize()
                                }
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            useController = false
                                            this.player = player
                                            resizeMode = if (aspectMode == MomentAspectMode.FILL) {
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            } else {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            }
                                            // Hide PlayerView's built-in subtitleView so video zoom/fill never scales or crops captions
                                            subtitleView?.visibility = View.GONE
                                        }
                                    },
                                    update = { pv ->
                                        if (pv.player !== player) pv.player = player
                                        pv.resizeMode = if (aspectMode == MomentAspectMode.FILL) {
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        } else {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                    },
                                    modifier = aspectModifier
                                        .graphicsLayer {
                                            scaleX = videoScaleAnim
                                            scaleY = videoScaleAnim
                                        }
                                )

                                if (playerBuffering && !playerEnded && !userPaused && !player.isPlaying && player.playbackState != Player.STATE_READY && player.playbackState != Player.STATE_ENDED) {
                                    ZenkaiFloatingLoader()
                                }
                            }
                            resolved?.error != null || playerError != null -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                        Text(playerError ?: resolved?.error ?: "Stream unavailable", color = Color(0xFFA1A1AA), fontSize = 14.sp)
                                        Spacer(Modifier.height(12.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = {
                                                    resolvedCache.remove("${moment.id}:$activeAudio")
                                                    autoRetried.remove("${moment.id}:$activeAudio")
                                                    playerPool.remove(moment.id)?.release()
                                                    playerError = null
                                                    resolveTick++
                                                    scope.launch { ensureResolved(moment, activeAudio) }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F28), contentColor = Color.White)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text("Retry", fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                            ) {
                                                Text("Watch Now", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                ZenkaiFloatingLoader()
                            }
                        }

                        // Unscaled, screen-fitted captions positioned cleanly near the lower area
                        if (ccEnabled && currentCues.isNotEmpty() && !playerEnded) {
                            AndroidView(
                                factory = { ctx ->
                                    SubtitleView(ctx).apply {
                                        setApplyEmbeddedStyles(false)
                                        setApplyEmbeddedFontSizes(false)
                                        setStyle(
                                            CaptionStyleCompat(
                                                android.graphics.Color.WHITE,
                                                android.graphics.Color.TRANSPARENT,
                                                android.graphics.Color.TRANSPARENT,
                                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                                android.graphics.Color.BLACK,
                                                Typeface.DEFAULT_BOLD
                                            )
                                        )
                                        setFractionalTextSize(0.032f)
                                        setBottomPaddingFraction(0.02f)
                                    }
                                },
                                update = { sv ->
                                    sv.setCues(currentCues)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 148.dp)
                            )
                        }

                        // Paused indicator on center when user paused by tap
                        AnimatedVisibility(
                            visible = userPaused && !playerEnded && !playerBuffering,
                            enter = scaleIn(initialScale = 0.7f) + fadeIn(),
                            exit = scaleOut(targetScale = 0.7f) + fadeOut(),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x66000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Paused",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        // Double-tap heart burst
                        AnimatedVisibility(
                            visible = showHeartBurst,
                            enter = scaleIn(initialScale = 0.4f) + fadeIn(),
                            exit = scaleOut(targetScale = 1.4f) + fadeOut(),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.size(88.dp)
                            )
                        }

                        // 2x Speed indicator while held
                        AnimatedVisibility(
                            visible = speed2x,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 54.dp)
                        ) {
                            Text(
                                text = "2x >>",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x88000000))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        // Center Zoom-In MediaCard when Autoplay is OFF & clip ends (~56% width)
                        AnimatedVisibility(
                            visible = playerEnded && !autoplayLoop,
                            enter = scaleIn(
                                initialScale = 0.55f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                            ) + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth(0.56f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xE6101014))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!moment.animeCover.isNullOrBlank()) {
                                    AsyncImage(
                                        model = moment.animeCover,
                                        contentDescription = moment.animeTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.72f)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }
                                Text(
                                    text = moment.animeTitle,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Episode ${moment.episode} · ${activeAudio.uppercase()}",
                                    color = Color(0xFFA1A1AA),
                                    fontSize = 11.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Watch Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(
                                        onClick = {
                                            playerEnded = false
                                            player?.seekTo(0L)
                                            player?.playWhenReady = true
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Replay", tint = Color.White)
                                    }
                                }
                            }
                        }

                        // Bottom overlay: author, caption, MediaCard, right-side transparent icons, and slim Insta-style seek bar
                        if (controlsVisible) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000), Color(0xE6000000))))
                                    .navigationBarsPadding()
                                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 96.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        // 1. Clean borderless MediaCard on top (bigger poster, title above, server & episode below)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            if (!moment.animeCover.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = moment.animeCover,
                                                    contentDescription = moment.animeTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(width = 46.dp, height = 64.dp).clip(RoundedCornerShape(9.dp))
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    moment.animeTitle,
                                                    color = Color.White,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "Ep ${moment.episode} · ${activeAudio.uppercase()} · ${moment.serverId}",
                                                    color = Color(0xFFD4D4D8),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        // 2. Author Avatar + Name above Caption
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                onOpenUserProfile?.invoke(moment.uname ?: moment.uid)
                                            }
                                        ) {
                                            if (!moment.avatar.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = moment.avatar,
                                                    contentDescription = moment.authorName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(26.dp).clip(CircleShape)
                                                )
                                            }
                                            Text(moment.authorName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            if (moment.isVerified) {
                                                VerifiedTickWithBubble(size = 14.dp, tint = Color(0xFF38BDF8))
                                            }
                                        }
                                        // 3. Caption at the bottom
                                        if (moment.caption.isNotBlank()) {
                                            val parsed = com.nyyrox.aniverse.ui.components.MomentCaption.parse(moment.caption)
                                            var revealed by remember(moment.id) { mutableStateOf(!parsed.isSpoiler) }
                                            var expanded by remember(moment.id) { mutableStateOf(false) }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                if (revealed) parsed.text else "Spoiler · tap to reveal",
                                                color = if (revealed) Color(0xFFE4E4E7) else Color(0xFFFBBF24),
                                                fontSize = 13.sp,
                                                maxLines = if (expanded) 8 else 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable {
                                                    if (!revealed) revealed = true else expanded = !expanded
                                                }
                                            )
                                        }
                                    }

                                    // Transparent right-side action icons (no backgrounds)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        val liked = (myVotes[moment.id] ?: 0) == 1
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                interactionTick++
                                                toggleLike(moment)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                contentDescription = "Like",
                                                tint = if (liked) Color(0xFFF43F5E) else Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Text("${moment.score}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                interactionTick++
                                                commentTargetMoment = moment
                                                commentOpenTrigger++
                                            }
                                        ) {
                                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Comments", tint = Color.White, modifier = Modifier.size(24.dp))
                                            Text("Chat", color = Color.White, fontSize = 11.sp)
                                        }

                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                            Text("${moment.views}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                                        }

                                        if (currentUserId == moment.uid) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .size(21.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        interactionTick++
                                                        editingMoment = moment
                                                    }
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = Color(0xFFF87171),
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) { pendingDeleteMomentId = moment.id }
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Flag,
                                                contentDescription = "Report",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .size(21.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) { reportMomentId = moment.id }
                                            )
                                        }
                                    }
                                }

                                // Slim Instagram Reels-style seek bar (2.5dp)
                                if (player != null) {
                                    Spacer(Modifier.height(2.dp))
                                    val latestPlayer by rememberUpdatedState(player)
                                    val latestDur by rememberUpdatedState(clipDurationMs)
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                            .pointerInput(moment.id) {
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                detectTapGestures { offset ->
                                                    interactionTick++
                                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                                    val target = (frac * latestDur).toLong()
                                                    seekPosMs = target
                                                    latestPlayer.seekTo(target)
                                                }
                                            }
                                            .pointerInput(moment.id) {
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                detectHorizontalDragGestures { change, _ ->
                                                    change.consume()
                                                    interactionTick++
                                                    val frac = (change.position.x / w).coerceIn(0f, 1f)
                                                    val target = (frac * latestDur).toLong()
                                                    seekPosMs = target
                                                    latestPlayer.seekTo(target)
                                                }
                                            },
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        val frac = (seekPosMs.toFloat() / clipDurationMs.toFloat()).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x44FFFFFF))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .height(2.5.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Transparent Top Overlay: Moments + Multi-Audio Dropdown / Sub-Dub + Mute + Three-dots Playback Settings
            if (controlsVisible) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onClose != null) {
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White
                                    )
                                }
                            }
                            Text(
                                text = "Moments",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            currentMoment?.let { cur ->
                                val hlsTracks = hlsAudioTracksMap[cur.id].orEmpty()
                                val activeAudio = audioOverrides[cur.id] ?: cur.audio
                                if (hlsTracks.size >= 2) {
                                    val selectedLabel = hlsTracks.firstOrNull { it.selected }?.label ?: hlsTracks.first().label
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    interactionTick++
                                                    audioMenuOpen = true
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = selectedLabel,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Audio language", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        DropdownMenu(
                                            expanded = audioMenuOpen,
                                            onDismissRequest = { audioMenuOpen = false },
                                            containerColor = Color(0xFF16161B)
                                        ) {
                                            hlsTracks.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            opt.label,
                                                            color = if (opt.selected) Color.White else Color(0xFFA1A1AA),
                                                            fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    },
                                                    onClick = {
                                                        audioMenuOpen = false
                                                        playerPool[cur.id]?.let { p ->
                                                            p.trackSelectionParameters = p.trackSelectionParameters
                                                                .buildUpon()
                                                                .setOverrideForType(TrackSelectionOverride(opt.group, opt.trackIndex))
                                                                .build()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                val next = if (activeAudio == "sub") "dub" else "sub"
                                                audioOverrides[cur.id] = next
                                                interactionTick++
                                                scope.launch { ensureResolved(cur, next) }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = "Switch Sub/Dub", tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = activeAudio.uppercase(),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (cur.isNsfw) {
                                    Text(
                                        text = "18+",
                                        color = Color(0xFFF43F5E),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (muted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        muted = !muted
                                        interactionTick++
                                    }
                            )
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Playback settings",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        interactionTick++
                                        showPlaybackSettings = true
                                    }
                            )
                        }
                    }

                    MomentSortTabs(sort) {
                        sort = it
                        interactionTick++
                    }
                }
            }
        }
        // Over video, snow stays in the top band, away from faces and captions.
        WinterSnowfall(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(if (isLoading || moments.isEmpty()) 1f else 0.28f),
            flakes = 10,
            strength = 0.35f
        )

        // Keep the tabs reachable while loading or when a tab is empty.
        if (isLoading || moments.isEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
                if (!isProfileFeed) MomentSortTabs(sort) { sort = it }
            }
        }
    }

    commentTargetMoment?.let { target ->
        com.nyyrox.aniverse.ui.components.ZenkaiCommentsSection(
            targetId = "moment:${target.id}",
            targetType = "hub",
            targetTitle = target.animeTitle,
            targetPoster = target.animeCover,
            currentUserId = currentUserId,
            tokenProvider = { cachedToken },
            onOpenUserProfile = onOpenUserProfile,
            openTrigger = commentOpenTrigger,
            hidePreviewCard = true
        )
    }

    if (showPlaybackSettings) {
        AlertDialog(
            onDismissRequest = { showPlaybackSettings = false },
            containerColor = Color(0xFF141418),
            title = { Text("Playback Settings", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Captions (CC)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Netflix-style clean subtitles", color = Color(0xFF9CA3AF), fontSize = 11.5.sp)
                        }
                        Switch(checked = ccEnabled, onCheckedChange = { ccEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Autoplay / Loop", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Loop clip automatically when finished", color = Color(0xFF9CA3AF), fontSize = 11.5.sp)
                        }
                        Switch(checked = autoplayLoop, onCheckedChange = { autoplayLoop = it })
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Aspect Ratio", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MomentAspectMode.entries.forEach { mode ->
                                val sel = aspectMode == mode
                                Box(
                                    modifier = Modifier
                                        .mochyPress { aspectMode = mode }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (sel) Color.White else Color(0xFF1E1E24))
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (sel) Color.Black else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaybackSettings = false }) {
                    Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    editingMoment?.let { target ->
        com.nyyrox.aniverse.ui.components.MomentStudioEditDialog(
            moment = target,
            isSaving = isSavingMomentEdit,
            onDismiss = { editingMoment = null },
            onSave = { newCaption, newNsfw, newAudio ->
                isSavingMomentEdit = true
                scope.launch {
                    val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                    if (token.isNullOrBlank()) {
                        isSavingMomentEdit = false
                        Toast.makeText(context, "Sign in to edit moments", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val res = HubRepository.updateMoment(token, target.id, newCaption, newNsfw, audio = newAudio)
                    isSavingMomentEdit = false
                    res.onSuccess { updated ->
                        moments = moments.map { if (it.id == updated.id) updated else it }
                        MomentMediaCache.momentsBySort[sort] = moments
                        if (newAudio != target.audio) {
                            audioOverrides[target.id] = newAudio
                            ensureResolved(updated, newAudio)
                        }
                        editingMoment = null
                        Toast.makeText(context, "Moment updated", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Failed to update moment", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    pendingDeleteMomentId?.let { delId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMomentId = null },
            containerColor = Color(0xFF141418),
            title = { Text("Delete moment?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("This removes your anime moment from Zenkai Hub permanently.", color = Color(0xFFA1A1AA), fontSize = 13.sp) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteMomentId = null
                        scope.launch {
                            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken() ?: return@launch
                            if (HubRepository.deleteMoment(token, delId)) {
                                moments = moments.filterNot { it.id == delId }
                                Toast.makeText(context, "Moment deleted", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Delete", color = Color(0xFFF43F5E), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMomentId = null }) {
                    Text("Cancel", color = Color(0xFF9CA3AF))
                }
            }
        )
    }

    reportMomentId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { reportMomentId = null },
            containerColor = Color(0xFF141418),
            title = { Text("Report moment", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Unmarked NSFW", "Spam", "Broken Stream").forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E1E24))
                                .clickable {
                                    reportMomentId = null
                                    scope.launch {
                                        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                                        if (token.isNullOrBlank()) {
                                            Toast.makeText(context, "Sign in to report", Toast.LENGTH_SHORT).show()
                                            return@launch
                                        }
                                        if (HubRepository.reportTarget(token, "moment", targetId, reason)) {
                                            moments = moments.filterNot { it.id == targetId }
                                            Toast.makeText(context, "Report submitted", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(reason, color = Color.White, fontSize = 14.sp)
                            Icon(Icons.Default.Flag, contentDescription = null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reportMomentId = null }) {
                    Text("Cancel", color = Color(0xFF9CA3AF))
                }
            }
        )
    }
}

@Composable
private fun MomentSortTabs(selectedSort: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MOMENT_SORTS.forEach { (id, label) ->
            val selected = selectedSort == id
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { if (!selected) onSelect(id) }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .width(16.dp)
                        .height(2.dp)
                        .background(if (selected) Color.White else Color.Transparent, CircleShape)
                )
            }
        }
    }
}
