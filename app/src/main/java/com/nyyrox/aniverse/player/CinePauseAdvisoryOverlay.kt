package com.nyyrox.aniverse.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Single advisory line matching the vertical-rule cinematic style.
 */
data class ContentAdvisoryItem(
    val category: String,
    val severity: String
)

private val DefaultAnimeAdvisory = listOf(
    ContentAdvisoryItem("Violence", "Moderate"),
    ContentAdvisoryItem("Frightening", "Mild"),
    ContentAdvisoryItem("Profanity", "Mild")
)

/**
 * Cinematic Content Advisory + Pause Overlay inspired by Netflix / Apple TV:
 *
 * - **Content Advisory** appears briefly on playback start (thin animated left vertical rule +
 *   staggered category/severity lines over a subtle dark left vignette).
 * - **Pause Overlay** fades in after the video remains paused for ~1.4s with controls hidden
 *   ("You're watching" -> bold title -> season/episode -> episode title -> soft left-to-right scrim).
 */
@Composable
fun CinePauseAdvisoryOverlay(
    title: String,
    season: Int,
    episode: Int,
    episodeTitle: String?,
    isPlaying: Boolean,
    showControls: Boolean,
    isInitialLoading: Boolean,
    hasStartedPlayback: Boolean,
    isScreenLocked: Boolean,
    isInPip: Boolean,
    anilistId: Int? = null,
    isMovie: Boolean = false,
    logoUrl: String? = null,
    episodeDescription: String? = null,
    year: String? = null,
    rating: String? = null,
    genres: List<String> = emptyList(),
    cast: List<String> = emptyList(),
    advisoryItems: List<ContentAdvisoryItem> = DefaultAnimeAdvisory,
    modifier: Modifier = Modifier
) {
    // ── Auto-fetch TMDB show/movie logo PNG + episode name/overview (cached in TmdbRepository) ──
    val treatAsMovie = isMovie || (anilistId == null && season <= 0 && episode <= 0)
    var resolvedLogoUrl by remember(title, anilistId, logoUrl, treatAsMovie) { mutableStateOf(logoUrl) }
    var resolvedEpTitle by remember(title, season, episode, episodeTitle, treatAsMovie) {
        mutableStateOf(if (treatAsMovie) episodeTitle else episodeTitle)
    }
    var resolvedOverview by remember(title, season, episode, episodeDescription, treatAsMovie) { mutableStateOf(episodeDescription) }
    LaunchedEffect(title, anilistId, season, episode, logoUrl, episodeDescription, treatAsMovie) {
        if (title.isBlank()) return@LaunchedEffect
        if (resolvedLogoUrl.isNullOrBlank()) {
            val art = runCatching {
                com.nyyrox.aniverse.data.tmdb.TmdbRepository.getArtwork(
                    anilistId = anilistId ?: 0,
                    title = title,
                    format = if (treatAsMovie) "MOVIE" else null
                )
            }.getOrNull()
            if (!art?.logoUrl.isNullOrBlank()) {
                resolvedLogoUrl = art?.logoUrl
            }
        }
        if (!treatAsMovie && (resolvedOverview.isNullOrBlank() || resolvedEpTitle.isNullOrBlank())) {
            val mapped = runCatching {
                com.nyyrox.aniverse.data.tmdb.TmdbRepository.fetchEpisodesMapped(
                    anilistId = anilistId ?: 0,
                    title = title,
                    romajiTitle = null,
                    season = maxOf(season, 1),
                    totalEpisodes = maxOf(episode, 24),
                    format = null
                )
            }.getOrNull()
            val ep = mapped?.get(episode)
            if (resolvedEpTitle.isNullOrBlank() && !ep?.name.isNullOrBlank()) {
                resolvedEpTitle = ep?.name
            }
            if (resolvedOverview.isNullOrBlank() && !ep?.overview.isNullOrBlank()) {
                resolvedOverview = ep?.overview
            }
        }
    }
    // ── Content Advisory state (shows once per stream start for ~5.2s) ──
    var advisoryVisible by remember(title, season, episode) { mutableStateOf(false) }
    var advisoryShownForEpisode by remember(title, season, episode) { mutableStateOf(false) }
    LaunchedEffect(hasStartedPlayback, isPlaying, title, season, episode) {
        if (hasStartedPlayback && isPlaying && !advisoryShownForEpisode && !isInPip && advisoryItems.isNotEmpty()) {
            advisoryShownForEpisode = true
            delay(650L)
            advisoryVisible = true
            delay(5000L)
            advisoryVisible = false
        } else if (!isPlaying && advisoryVisible) {
            advisoryVisible = false
        }
    }

    // ── Pause Overlay state (appears quickly after paused ~0.55s with controls hidden) ──
    var pauseOverlayVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying, showControls, isInitialLoading, hasStartedPlayback, isScreenLocked, isInPip) {
        if (hasStartedPlayback && !isPlaying && !showControls && !isInitialLoading && !isScreenLocked && !isInPip) {
            delay(550L)
            pauseOverlayVisible = true
        } else {
            pauseOverlayVisible = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Content Advisory Overlay (hidden whenever controls, lock, PiP, or pause overlay are active)
        AnimatedVisibility(
            visible = advisoryVisible && !showControls && !isScreenLocked && !isInPip && !pauseOverlayVisible,
            enter = fadeIn(tween(380, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(420, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.68f),
                            0.36f to Color.Black.copy(alpha = 0.28f),
                            0.62f to Color.Transparent
                        )
                    )
            ) {
                val barScale by animateFloatAsState(
                    targetValue = if (advisoryVisible) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "advisoryBarScale"
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 28.dp, top = 40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height((advisoryItems.size * 22).dp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                scaleY = barScale
                            }
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        advisoryItems.forEachIndexed { index, item ->
                            val rowAlpha by animateFloatAsState(
                                targetValue = if (advisoryVisible) 1f else 0f,
                                animationSpec = tween(
                                    durationMillis = 360,
                                    delayMillis = 80 + index * 70,
                                    easing = FastOutSlowInEasing
                                ),
                                label = "advRowAlpha$index"
                            )
                            val rowShift by animateFloatAsState(
                                targetValue = if (advisoryVisible) 0f else -10f,
                                animationSpec = tween(
                                    durationMillis = 380,
                                    delayMillis = 80 + index * 70,
                                    easing = FastOutSlowInEasing
                                ),
                                label = "advRowShift$index"
                            )
                            Row(
                                modifier = Modifier.graphicsLayer {
                                    alpha = rowAlpha
                                    translationX = rowShift
                                },
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.category,
                                    color = Color.White.copy(alpha = 0.95f),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp
                                )
                                Text(
                                    text = item.severity,
                                    color = Color.White.copy(alpha = 0.62f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Cinematic Pause Overlay
        AnimatedVisibility(
            visible = pauseOverlayVisible && !isScreenLocked && !isInPip,
            enter = fadeIn(tween(460, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(240, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.84f),
                            0.45f to Color.Black.copy(alpha = 0.50f),
                            0.78f to Color.Black.copy(alpha = 0.14f),
                            1.0f to Color.Transparent
                        )
                    )
            ) {
                val lift by animateFloatAsState(
                    targetValue = if (pauseOverlayVisible) 0f else 18f,
                    animationSpec = tween(520, easing = FastOutSlowInEasing),
                    label = "pauseLift"
                )
                val cleanEpTitle = if (treatAsMovie) {
                    resolvedEpTitle?.takeIf { it.isNotBlank() }
                } else {
                    resolvedEpTitle?.takeIf { it.isNotBlank() } ?: "Episode $episode"
                }
                val seasonEpLabel = if (treatAsMovie) {
                    null
                } else if (season > 0) {
                    "S$season E$episode"
                } else {
                    "Episode $episode"
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .widthIn(max = 420.dp)
                        .padding(start = 34.dp, end = 24.dp)
                        .graphicsLayer { translationY = lift },
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "You're watching",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    if (!resolvedLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedLogoUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .heightIn(max = 84.dp)
                                .widthIn(max = 280.dp)
                        )
                    } else {
                        Text(
                            text = title.ifBlank { "Now Playing" },
                            color = Color.White,
                            fontSize = 30.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.1).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!seasonEpLabel.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = seasonEpLabel,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )
                    }
                    if (!cleanEpTitle.isNullOrBlank()) {
                        Spacer(Modifier.height(if (seasonEpLabel.isNullOrBlank()) 10.dp else 4.dp))
                        Text(
                            text = cleanEpTitle,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = if (treatAsMovie) 15.sp else 20.sp,
                            lineHeight = if (treatAsMovie) 20.sp else 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!resolvedOverview.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = resolvedOverview.orEmpty(),
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val metaText = buildList {
                        year?.takeIf { it.isNotBlank() }?.let { add(it) }
                        rating?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (genres.isNotEmpty()) add(genres.take(3).joinToString(", "))
                    }.joinToString("  ·  ")
                    if (metaText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = metaText,
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (cast.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cast: ${cast.take(4).joinToString(", ")}",
                            color = Color.White.copy(alpha = 0.50f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "Paused",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 34.dp, bottom = 28.dp)
                )
            }
        }
    }
}
