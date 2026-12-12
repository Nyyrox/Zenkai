package com.nyyrox.aniverse.ui.screens

import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.community.HubMoment
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import com.nyyrox.aniverse.util.UserPreferences
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

private data class ResolvedMomentMedia(
    val streamUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val isHls: Boolean = true,
    val missingExtension: Boolean = false,
    val error: String? = null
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

    var moments by remember { mutableStateOf<List<HubMoment>>(emptyList()) }
    val myVotes = remember { mutableStateMapOf<Long, Int>() }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    val audioOverrides = remember { mutableStateMapOf<Long, String>() }
    val resolvedCache = remember { ConcurrentHashMap<String, ResolvedMomentMedia>() }
    var resolveTick by remember { mutableStateOf(0) }
    val viewedIds = remember { mutableSetOf<Long>() }
    var reportMomentId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteMomentId by remember { mutableStateOf<Long?>(null) }
    var commentsMoment by remember { mutableStateOf<HubMoment?>(null) }
    var cachedToken by remember { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableStateOf(0) }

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

    suspend fun loadMoments(silent: Boolean = false) {
        if (!silent) isLoading = true
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
        val res = HubRepository.fetchMoments(
            sort = "hot",
            limit = 25,
            nsfw = UserPreferences.canViewNsfwCached(context),
            token = token
        )
        moments = res.moments
        myVotes.clear()
        myVotes.putAll(res.myVotes)
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) {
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
                isHls = direct.isHls || direct.streamUrl.contains(".m3u8", ignoreCase = true)
            )
        } else {
            ResolvedMomentMedia(error = "Stream unavailable")
        }
        resolveTick++
    }

    if (isLoading) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = Color.White)
                Text("Loading Moments...", color = Color(0xFFA1A1AA), fontSize = 12.sp)
            }
        }
        return
    }

    if (moments.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF6B6B73), modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("No anime moments yet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Share anime clips directly from the player!",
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
        return
    }

    val pagerState = rememberPagerState(pageCount = { moments.size })

    LaunchedEffect(pagerState.currentPage, moments, resolveTick) {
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

        val keepIds = setOfNotNull(
            moments.getOrNull(idx - 1)?.id,
            cur.id,
            moments.getOrNull(idx + 1)?.id
        )
        val toRemove = playerPool.keys.filter { it !in keepIds }
        toRemove.forEach { k ->
            runCatching { playerPool.remove(k)?.release() }
        }

        playerPool.forEach { (id, p) ->
            if (id == cur.id) {
                p.volume = if (muted) 0f else 1f
                p.playWhenReady = true
            } else {
                p.playWhenReady = false
            }
        }
    }

    LaunchedEffect(muted) {
        playerPool.values.forEach { it.volume = if (muted) 0f else 1f }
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
        modifier = modifier.fillMaxSize().background(Color.Black)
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
            var fitMode by remember(moment.id) { mutableStateOf(false) }
            var zoomScale by remember(moment.id) { mutableFloatStateOf(1.06f) }
            var seekPosMs by remember(moment.id) { mutableLongStateOf(0L) }
            var playerBuffering by remember(moment.id, resolved?.streamUrl) { mutableStateOf(true) }
            var playerError by remember(moment.id, resolved?.streamUrl) { mutableStateOf<String?>(null) }
            val clipDurationMs = (moment.endMs - moment.startMs).coerceAtLeast(1000L)
            val tapInteraction = remember { MutableInteractionSource() }

            val player = remember(moment.id, resolved?.streamUrl) {
                val url = resolved?.streamUrl
                if (url.isNullOrBlank()) null
                else {
                    playerBuffering = true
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
                        val mediaItem = MediaItem.Builder()
                            .setUri(url)
                            .apply {
                                if (resolved.isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
                            }
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(moment.startMs)
                                    .setEndPositionMs(moment.endMs)
                                    .build()
                            )
                            .build()
                        setMediaSource(DefaultMediaSourceFactory(dsFactory).createMediaSource(mediaItem))
                        repeatMode = Player.REPEAT_MODE_ONE
                        volume = if (muted) 0f else 1f
                        prepare()
                        playWhenReady = isCurrentPage
                    }
                }
            }

            DisposableEffect(player) {
                if (player == null) return@DisposableEffect onDispose {}
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        playerBuffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        playerBuffering = false
                        playerError = error.localizedMessage ?: "Playback failed"
                    }
                }
                player.addListener(listener)
                playerBuffering = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE
                onDispose { player.removeListener(listener) }
            }

            LaunchedEffect(isCurrentPage, player) {
                while (isCurrentPage && player != null) {
                    seekPosMs = player.currentPosition.coerceIn(0L, clipDurationMs)
                    delay(200L)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    // Only intercept 2-finger pinch zoom; leave 1-finger vertical swipes to VerticalPager
                    .pointerInput(moment.id) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.size >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (zoom < 0.92f) {
                                        fitMode = true
                                        zoomScale = 1f
                                    } else if (zoom > 1.08f) {
                                        fitMode = false
                                        zoomScale = (zoomScale * zoom).coerceIn(1f, 2f)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                                if (event.changes.all { !it.pressed }) break
                            }
                        }
                    }
            ) {
                // Blurred cover while resolving or buffering
                if (!moment.animeCover.isNullOrBlank() && (resolved == null || playerBuffering) && resolved?.missingExtension != true) {
                    AsyncImage(
                        model = moment.animeCover,
                        contentDescription = moment.animeTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        alpha = 0.28f
                    )
                }

                when {
                    resolved?.missingExtension == true -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (!moment.animeCover.isNullOrBlank()) {
                                AsyncImage(
                                    model = moment.animeCover,
                                    contentDescription = moment.animeTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    alpha = 0.25f
                                )
                            }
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
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    this.player = player
                                    resizeMode = if (fitMode) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                }
                            },
                            update = { pv ->
                                if (pv.player !== player) pv.player = player
                                pv.resizeMode = if (fitMode) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = if (fitMode) 1f else zoomScale
                                    scaleY = if (fitMode) 1f else zoomScale
                                }
                                .clickable(
                                    interactionSource = tapInteraction,
                                    indication = null
                                ) {
                                    if (!controlsVisible) {
                                        interactionTick++
                                    } else {
                                        player.playWhenReady = !player.playWhenReady
                                        interactionTick++
                                    }
                                }
                        )
                        if (playerBuffering) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = Color.White)
                                    Text("Buffering...", color = Color(0xFFE4E4E7), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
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
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(color = Color.White)
                                Text("Loading stream...", color = Color(0xFFE4E4E7), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Top bar: "Moments" + Sub/Dub switcher + NSFW badge + Mute toggle (auto-hide 3s)
                if (controlsVisible) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Moments",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x99000000))
                                    .clickable {
                                        val next = if (activeAudio == "sub") "dub" else "sub"
                                        audioOverrides[moment.id] = next
                                        interactionTick++
                                        scope.launch { ensureResolved(moment, next) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = activeAudio.uppercase(),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (moment.isNsfw) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xCCF43F5E))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("18+ NSFW", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                muted = !muted
                                interactionTick++
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000))
                        ) {
                            Icon(
                                imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (muted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom overlay: author, caption, MediaCard, right-side actions, and seek bar above navbar (auto-hide 3s)
                if (controlsVisible) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000), Color(0xF2000000))))
                            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 84.dp)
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
                                    modifier = Modifier.clickable {
                                        onOpenUserProfile?.invoke(moment.uname ?: moment.uid)
                                    }
                                ) {
                                    if (!moment.avatar.isNullOrBlank()) {
                                        AsyncImage(
                                            model = moment.avatar,
                                            contentDescription = moment.authorName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(30.dp).clip(CircleShape)
                                        )
                                    }
                                    Text(moment.authorName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                if (moment.caption.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        moment.caption,
                                        color = Color(0xFFE4E4E7),
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                // MediaCard
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xAA121216))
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
                                            modifier = Modifier.size(width = 34.dp, height = 46.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            moment.animeTitle,
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Episode ${moment.episode} · ${activeAudio.uppercase()} · ${moment.serverId}",
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val liked = (myVotes[moment.id] ?: 0) == 1
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        interactionTick++
                                        scope.launch {
                                            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                                            if (token.isNullOrBlank()) {
                                                Toast.makeText(context, "Sign in to like moments", Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            val nextVal = if (liked) 0 else 1
                                            myVotes[moment.id] = nextVal
                                            val score = HubRepository.voteMoment(token, moment.id, nextVal)
                                            if (score != null) {
                                                moments = moments.map { if (it.id == moment.id) it.copy(score = score) else it }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (liked) Color(0xFFF43F5E) else Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text("${moment.score}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        interactionTick++
                                        commentsMoment = moment
                                    }
                                ) {
                                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Comments", tint = Color.White, modifier = Modifier.size(24.dp))
                                    Text("Chat", color = Color(0xFFD4D4D8), fontSize = 11.sp)
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = Color(0xFFD4D4D8), modifier = Modifier.size(22.dp))
                                    Text("${moment.views}", color = Color(0xFFD4D4D8), fontSize = 11.sp)
                                }

                                if (currentUserId == moment.uid) {
                                    IconButton(onClick = { pendingDeleteMomentId = moment.id }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                                    }
                                } else {
                                    IconButton(onClick = { reportMomentId = moment.id }) {
                                        Icon(Icons.Default.Flag, contentDescription = "Report", tint = Color(0xFFD4D4D8))
                                    }
                                }
                            }
                        }

                        if (player != null) {
                            Spacer(Modifier.height(6.dp))
                            Slider(
                                value = (seekPosMs.toFloat() / clipDurationMs.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    interactionTick++
                                    val target = (frac * clipDurationMs).toLong()
                                    seekPosMs = target
                                    player.seekTo(target)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color(0x55FFFFFF)
                                ),
                                modifier = Modifier.fillMaxWidth().height(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    commentsMoment?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { commentsMoment = null },
            sheetState = sheetState,
            containerColor = Color(0xFF0E0E12)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                com.nyyrox.aniverse.ui.components.ZenkaiCommentsSection(
                    targetId = "moment:${target.id}",
                    targetType = "hub",
                    targetTitle = target.animeTitle,
                    targetPoster = target.animeCover,
                    currentUserId = currentUserId,
                    tokenProvider = { cachedToken },
                    onOpenUserProfile = onOpenUserProfile,
                    openTrigger = 1,
                    hidePreviewCard = true
                )
            }
        }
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
