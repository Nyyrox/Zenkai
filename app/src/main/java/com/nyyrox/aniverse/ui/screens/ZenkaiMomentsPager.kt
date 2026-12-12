package com.nyyrox.aniverse.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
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
    val error: String? = null
)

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
    val a = if (audio == "dub") "dub" else "sub"
    return when {
        norm == "megaplay" || norm == "hd-2" -> "megaplay-$a"
        norm == "vidstream" || norm == "hd-3" -> "vidstream-$a"
        norm == "flixcloud" || norm == "hd-1" -> "flixcloud-$a"
        norm == "acdn" -> "animesalt-direct-$a"
        else -> serverId
    }
}

@Composable
private fun ZenkaiFloatingLoader(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "zkMomentLoader")
    val floatY by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(1400, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "floatY"
    )
    val tiltDeg by inf.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1800, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "tiltDeg"
    )
    val textOscillateY by inf.animateFloat(
        initialValue = 2f,
        targetValue = -2f,
        animationSpec = infiniteRepeatable(tween(1400, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "textOscillateY"
    )
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "starPhase"
    )
    var dotCount by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(400L)
            dotCount = (dotCount % 3) + 1
        }
    }

    fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointStar(
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        color: Color
    ) {
        val star = Path().apply {
            moveTo(cx, cy - outerR)
            lineTo(cx + innerR, cy - innerR)
            lineTo(cx + outerR, cy)
            lineTo(cx + innerR, cy + innerR)
            lineTo(cx, cy + outerR)
            lineTo(cx - innerR, cy + innerR)
            lineTo(cx - outerR, cy)
            lineTo(cx - innerR, cy - innerR)
            close()
        }
        drawPath(path = star, color = color)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xD9000000)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(190.dp)
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            // Twinkling 4-point stars around the Z and Loading text (no circle)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val starSpecs = listOf(
                    Triple(0.22f, 0.24f, 5.5f),
                    Triple(0.78f, 0.22f, 4.5f),
                    Triple(0.15f, 0.56f, 3.8f),
                    Triple(0.84f, 0.52f, 5.2f),
                    Triple(0.24f, 0.80f, 4.2f),
                    Triple(0.76f, 0.81f, 4.8f),
                    Triple(0.50f, 0.12f, 3.4f)
                )
                starSpecs.forEachIndexed { idx, (fx, fy, rDp) ->
                    val twinkle = 0.28f + 0.72f * ((sin(phase + idx * 1.15f) + 1f) / 2f)
                    val scale = 0.7f + 0.45f * twinkle
                    val outer = rDp.dp.toPx() * scale
                    val inner = outer * 0.30f
                    drawFourPointStar(
                        cx = size.width * fx,
                        cy = size.height * fy,
                        outerR = outer,
                        innerR = inner,
                        color = Color.White.copy(alpha = twinkle)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Clean Zenkai Z with gentle oscillation, no circle around it
                Canvas(
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            translationY = floatY
                            rotationZ = tiltDeg
                        }
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val half = 15.dp.toPx()
                    val path = Path().apply {
                        moveTo(cx - half, cy - half)
                        lineTo(cx + half, cy - half)
                        lineTo(cx - half, cy + half)
                        lineTo(cx + half, cy + half)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                Text(
                    text = "Loading" + ".".repeat(dotCount),
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.graphicsLayer { translationY = textOscillateY }
                )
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sort by remember { mutableStateOf("hot") }
    var moments by remember { mutableStateOf<List<HubMoment>>(emptyList()) }
    val myVotes = remember { mutableStateMapOf<Long, Int>() }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var ccEnabled by remember { mutableStateOf(true) }
    var autoplayLoop by remember { mutableStateOf(true) }
    var aspectMode by remember { mutableStateOf(MomentAspectMode.SLIGHT_ZOOM) }
    var showPlaybackSettings by remember { mutableStateOf(false) }
    var audioMenuOpen by remember { mutableStateOf(false) }

    val audioOverrides = remember { mutableStateMapOf<Long, String>() }
    val resolvedCache = remember { ConcurrentHashMap<String, ResolvedMomentMedia>() }
    val hlsAudioTracksMap = remember { mutableStateMapOf<Long, List<HlsAudioOption>>() }
    var resolveTick by remember { mutableIntStateOf(0) }
    val viewedIds = remember { mutableSetOf<Long>() }
    var reportMomentId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteMomentId by remember { mutableStateOf<Long?>(null) }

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

    DisposableEffect(Unit) {
        onDispose {
            playerPool.values.forEach { runCatching { it.release() } }
            playerPool.clear()
        }
    }

    suspend fun loadMoments(silent: Boolean = false, append: Boolean = false) {
        if (!silent && !append) isLoading = true
        if (append) isLoadingMore = true
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
        cachedToken = token
        val offset = if (append) moments.size else 0
        val res = HubRepository.fetchMoments(
            sort = sort,
            limit = 15,
            offset = offset,
            nsfw = UserPreferences.canViewNsfwCached(context),
            token = token
        )
        if (append) {
            val existing = moments.map { it.id }.toSet()
            val fresh = res.moments.filterNot { it.id in existing }
            moments = moments + fresh
            myVotes.putAll(res.myVotes)
            hasMore = res.moments.size >= 15
        } else {
            moments = res.moments
            myVotes.clear()
            myVotes.putAll(res.myVotes)
            hasMore = res.moments.size >= 15
        }
        isLoading = false
        isRefreshing = false
        isLoadingMore = false
    }

    LaunchedEffect(sort) {
        loadMoments()
    }

    suspend fun ensureResolved(m: HubMoment, audio: String) {
        val key = "${m.id}:$audio"
        if (resolvedCache.containsKey(key)) return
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
        val normId = normalizeProviderId(m.serverId, audio)
        val direct = runCatching {
            DirectStreamResolver.resolveDirectStream(
                anilistId = aid,
                episode = m.episode,
                providerId = normId,
                isDub = audio == "dub",
                animeTitle = m.animeTitle
            )
        }.getOrNull() ?: runCatching {
            if (normId != m.serverId) {
                DirectStreamResolver.resolveDirectStream(
                    anilistId = aid,
                    episode = m.episode,
                    providerId = m.serverId,
                    isDub = audio == "dub",
                    animeTitle = m.animeTitle
                )
            } else null
        }.getOrNull() ?: runCatching {
            DirectStreamResolver.resolvePriorityStream(
                anilistId = aid,
                episode = m.episode,
                isDub = audio == "dub",
                animeTitle = m.animeTitle
            )?.result
        }.getOrNull()

        resolvedCache[key] = if (direct != null && direct.streamUrl.isNotBlank()) {
            ResolvedMomentMedia(
                streamUrl = direct.streamUrl,
                headers = direct.headers,
                subtitles = direct.subtitles,
                isHls = direct.isHls || direct.streamUrl.contains(".m3u8", ignoreCase = true)
            )
        } else {
            ResolvedMomentMedia(error = "Stream unavailable")
        }
        resolveTick++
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
        if (isLoading) {
            ZenkaiFloatingLoader()
        } else if (moments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF6B6B73), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("No anime moments yet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (sort == "following") "Follow people to see their moments here." else "Share anime clips directly from the player!",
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
            val pagerState = rememberPagerState(pageCount = { moments.size })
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
                    val resolved = resolvedCache["${moment.id}:$activeAudio"]
                    val isCurrentPage = pagerState.currentPage == page
                    var pinchZoomScale by remember(moment.id) { mutableFloatStateOf(1f) }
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
                            (playerPool[moment.id] ?: ExoPlayer.Builder(context).build().also {
                                playerPool[moment.id] = it
                            }).apply {
                                val dsFactory = ZenkaiPlayerEngine.createDataSourceFactory(
                                    context = context,
                                    headers = resolved.headers,
                                    userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
                                    useCache = false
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

                    DisposableEffect(player) {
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

                    LaunchedEffect(isCurrentPage, player) {
                        while (isCurrentPage && player != null) {
                            seekPosMs = player.currentPosition.coerceIn(0L, clipDurationMs)
                            if (player.isPlaying || player.playbackState == Player.STATE_READY) {
                                playerBuffering = false
                            }
                            delay(150L)
                        }
                    }

                    val targetBaseScale = when {
                        playerEnded -> 0.85f
                        pinchZoomScale != 1f -> pinchZoomScale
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
                            // 2-finger pinch zoom only
                            .pointerInput(moment.id) {
                                awaitEachGesture {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.size >= 2) {
                                            val zoom = event.calculateZoom()
                                            if (zoom != 1f) {
                                                pinchZoomScale = (pinchZoomScale * zoom).coerceIn(0.85f, 2.5f)
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                        if (event.changes.all { !it.pressed }) break
                                    }
                                }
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
                                        // Tap (pause/play), Double-Tap (like), and Hold (2x speed)
                                        .pointerInput(moment.id, player) {
                                            detectTapGestures(
                                                onTap = {
                                                    if (!controlsVisible) {
                                                        interactionTick++
                                                    } else {
                                                        val nextPlay = !player.playWhenReady
                                                        player.playWhenReady = nextPlay
                                                        userPaused = !nextPlay
                                                        interactionTick++
                                                    }
                                                },
                                                onDoubleTap = {
                                                    AppHaptics.tick(context)
                                                    if ((myVotes[moment.id] ?: 0) != 1) {
                                                        toggleLike(moment)
                                                    }
                                                    showHeartBurst = true
                                                    scope.launch {
                                                        delay(650L)
                                                        showHeartBurst = false
                                                    }
                                                },
                                                onLongPress = {
                                                    AppHaptics.tick(context)
                                                    speed2x = true
                                                    player.setPlaybackSpeed(2.0f)
                                                },
                                                onPress = {
                                                    tryAwaitRelease()
                                                    if (speed2x) {
                                                        speed2x = false
                                                        player.setPlaybackSpeed(1.0f)
                                                    }
                                                }
                                            )
                                        }
                                )

                                if (playerBuffering && !playerEnded && !userPaused) {
                                    ZenkaiFloatingLoader()
                                }
                            }
                            resolved?.error != null || playerError != null -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                        Text(playerError ?: resolved?.error ?: "Stream unavailable", color = Color(0xFFA1A1AA), fontSize = 14.sp)
                                        Spacer(Modifier.height(10.dp))
                                        Button(
                                            onClick = { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                        ) {
                                            Text("Watch Now", fontWeight = FontWeight.Bold)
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
                                    imageVector = Icons.Default.Pause,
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
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xE6101014))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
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
                                            .clip(RoundedCornerShape(12.dp))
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
                                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 78.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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
                                                    modifier = Modifier.size(28.dp).clip(CircleShape)
                                                )
                                            }
                                            Text(moment.authorName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            if (moment.isVerified) {
                                                VerifiedTickWithBubble(size = 14.dp, tint = Color(0xFF38BDF8))
                                            }
                                        }
                                        if (moment.caption.isNotBlank()) {
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                moment.caption,
                                                color = Color(0xFFE4E4E7),
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        // Clean transparent-glass MediaCard
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x55000000))
                                                .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                                                .clickable { moment.animeId.toIntOrNull()?.let { onAnimeClick?.invoke(it) } }
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (!moment.animeCover.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = moment.animeCover,
                                                    contentDescription = moment.animeTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(width = 32.dp, height = 44.dp).clip(RoundedCornerShape(7.dp))
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    moment.animeTitle,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "Ep ${moment.episode} · ${activeAudio.uppercase()} · ${moment.serverId}",
                                                    color = Color(0xFFD4D4D8),
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Watch Now",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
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
                                    Spacer(Modifier.height(10.dp))
                                    val latestPlayer by rememberUpdatedState(player)
                                    val latestDur by rememberUpdatedState(clipDurationMs)
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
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
                            Text(
                                text = "Moments",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            currentMoment?.let { cur ->
                                val hlsTracks = hlsAudioTracksMap[cur.id].orEmpty()
                                val activeAudio = audioOverrides[cur.id] ?: cur.audio
                                if (hlsTracks.size > 2) {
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

                    // Transparent Sort Pills: Hot · Top · Latest · Following
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MOMENT_SORTS.forEach { (id, label) ->
                            val selected = sort == id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (sort != id) {
                                        sort = id
                                        interactionTick++
                                    }
                                }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                                if (selected) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(2.dp)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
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
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) Color.White else Color(0xFF1E1E24))
                                        .clickable { aspectMode = mode }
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
                                .clip(RoundedCornerShape(12.dp))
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
