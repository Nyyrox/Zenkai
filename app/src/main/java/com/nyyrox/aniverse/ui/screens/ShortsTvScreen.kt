package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxCatalogItem
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxFilterGroup
import com.nyyrox.aniverse.data.movie.MovieBoxResolver.MovieBoxShortEpisode
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.absoluteValue

// ───────────────────────────── Design tokens ─────────────────────────────

/** Monochrome palette. Crimson is the only chromatic colour and is reserved for
 *  "live" signals: progress, current episode, unread/active dots, spinners, links. */
private object ShortsTokens {
    val Bg = Color(0xFF0A0A0A)
    val Surface = Color(0xFF131313)
    val ChipBg = Color(0xFF1C1C1C)
    val Border = Color(0x1FFFFFFF)
    val Text = Color(0xFFF5F5F5)
    val Muted = Color(0xA6FFFFFF)
    val Glass = Color(0x66000000)
    val GlassLight = Color(0x24FFFFFF)
    val Crimson = Color(0xFFE11D48)
}

/** One place for typography. To use a brand font, change [Family] to
 *  FontFamily(Font(R.font.your_font_regular), Font(R.font.your_font_bold, FontWeight.Bold)). */
private object ShortsType {
    val Family: FontFamily = FontFamily.Default

    val Title = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp
    )
    val Heading = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.1).sp
    )
    val Body = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp
    )
    val CardTitle = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp, lineHeight = 16.sp, letterSpacing = 0.sp
    )
    val Label = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp
    )
    val Chip = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.1.sp
    )
    val Button = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Bold,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp
    )
    val Caption = TextStyle(
        fontFamily = Family, fontWeight = FontWeight.Medium,
        fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.4.sp
    )
}

// ───────────────────────────── Shared building blocks ─────────────────────────────

/** Springy press-scale + click, no ripple. Keeps the UI tactile without noise. */
private fun Modifier.pressClickable(
    pressedScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    container: Color = ShortsTokens.Glass,
    contentColor: Color = Color.White,
    showBadge: Boolean = false,
    showBackground: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val bg by animateColorAsState(container, tween(200), label = "btnBg")
    val fg by animateColorAsState(contentColor, tween(200), label = "btnFg")
    Box(
        modifier = modifier
            .size(size)
            .pressClickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .then(
                if (showBackground) {
                    Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .border(1.dp, ShortsTokens.Border, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = fg, modifier = Modifier.size(20.dp))
        if (showBadge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(ShortsTokens.Crimson)
            )
        }
    }
}

/** Pill segmented control with a spring-animated sliding indicator. */
@Composable
private fun SegmentedControl(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    segmentWidth: Dp = 84.dp,
    container: Color = Color(0x99000000)
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(999.dp)
    val indicatorX by animateDpAsState(
        targetValue = segmentWidth * selected,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "segX"
    )
    Box(
        modifier
            .clip(shape)
            .background(container)
            .border(1.dp, ShortsTokens.Border, shape)
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .offset(x = indicatorX)
                .width(segmentWidth)
                .height(32.dp)
                .clip(shape)
                .background(Color.White)
        )
        Row {
            labels.forEachIndexed { i, label ->
                val textColor by animateColorAsState(
                    if (i == selected) Color.Black else Color.White.copy(alpha = 0.7f),
                    tween(200),
                    label = "segText"
                )
                Box(
                    Modifier
                        .width(segmentWidth)
                        .height(32.dp)
                        .clip(shape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (i != selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = textColor, style = ShortsType.Button)
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String, showDot: Boolean = false) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(ShortsTokens.GlassLight)
            .border(1.dp, ShortsTokens.Border, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showDot) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(ShortsTokens.Crimson)
            )
        }
        Crossfade(targetState = text, animationSpec = tween(180), label = "chipText") {
            Text(it, color = Color.White, style = ShortsType.Label)
        }
    }
}

@Composable
private fun ShortsRailButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(52.dp)
            .pressClickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = icon, animationSpec = tween(180), label = "railIcon") {
                Icon(it, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = Color.White.copy(alpha = 0.85f),
            style = ShortsType.Caption,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = ShortsTokens.Text, style = ShortsType.Heading, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = ShortsTokens.Muted, style = ShortsType.Body, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(20.dp))
            val shape = RoundedCornerShape(999.dp)
            Box(
                Modifier
                    .pressClickable { onRetry() }
                    .clip(shape)
                    .border(1.dp, Color(0x4DFFFFFF), shape)
                    .padding(horizontal = 20.dp, vertical = 9.dp)
            ) {
                Text("Try again", color = Color.White, style = ShortsType.Button)
            }
        }
    }
}

// ───────────────────────────── Poster grid ─────────────────────────────

@Composable
private fun OnNearEnd(
    state: LazyGridState,
    itemCount: Int,
    buffer: Int = 6,
    onLoadMore: () -> Unit
) {
    val latest by rememberUpdatedState(onLoadMore)
    LaunchedEffect(state, itemCount) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (itemCount > 0 && last >= itemCount - buffer) latest()
            }
    }
}

@Composable
private fun PosterSkeleton(pulse: () -> Float) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = pulse() }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(ShortsTokens.ChipBg)
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth(0.8f)
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ShortsTokens.ChipBg)
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth(0.4f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ShortsTokens.ChipBg)
        )
    }
}

@Composable
private fun PosterGrid(
    items: List<MovieBoxCatalogItem>,
    columns: Int,
    state: LazyGridState,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onItemClick: (MovieBoxCatalogItem) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    val spacing = if (columns >= 3) 8.dp else 12.dp
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val padding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = bottomInset + 24.dp)

    if (isLoading && items.isEmpty()) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val pulse by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse"
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing + 2.dp),
            userScrollEnabled = false,
            modifier = modifier.fillMaxSize()
        ) {
            items(columns * 4) { PosterSkeleton(pulse = { pulse }) }
        }
    } else if (items.isEmpty()) {
        EmptyState(
            title = "Nothing here yet",
            subtitle = "Try different filters or check your connection.",
            modifier = modifier,
            onRetry = onRetry
        )
    } else {
        OnNearEnd(state = state, itemCount = items.size, onLoadMore = onLoadMore)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing + 2.dp),
            modifier = modifier.fillMaxSize()
        ) {
            itemsIndexed(items, key = { _, it -> it.subjectId }) { index, item ->
                ShortsPosterCard(item = item, index = index, onClick = { onItemClick(item) })
            }
            if (isLoadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = ShortsTokens.Crimson,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsPosterCard(
    item: MovieBoxCatalogItem,
    index: Int,
    onClick: () -> Unit
) {
    // Staggered entrance: fade + gentle rise.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index % 8) * 35L)
        shown = true
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(380), label = "cardAlpha")
    val rise by animateFloatAsState(
        if (shown) 0f else 24f,
        tween(420, easing = FastOutSlowInEasing),
        label = "cardRise"
    )

    val badge = when {
        item.totalEpisode > 0 -> "${item.totalEpisode} EP"
        item.releaseDate.length >= 4 -> item.releaseDate.take(4)
        else -> null
    }
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = rise
            }
            .pressClickable(pressedScale = 0.96f) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(ShortsTokens.ChipBg)
                .border(1.dp, ShortsTokens.Border, shape)
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badge, color = Color.White, style = ShortsType.Caption)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.title,
            color = ShortsTokens.Text,
            style = ShortsType.CardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (item.genre.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                item.genre.substringBefore(","),
                color = ShortsTokens.Muted,
                style = ShortsType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ───────────────────────────── Shorts TV screen ─────────────────────────────

@Composable
fun ShortsTvScreen(
    onBack: () -> Unit,
    initialItems: List<MovieBoxCatalogItem>? = null,
    initialIndex: Int = 0,
    initialBrowseMode: Boolean = false,
    initialShow: MovieBoxCatalogItem? = null,
    initialEpisodeIndex: Int = 0,
    initialPositionMs: Long = 0L
) {
    val context = LocalContext.current
    // First appearance is the MediaCard Grid unless launched directly with a show/items
    var mode by remember {
        mutableIntStateOf(if (initialShow != null || initialItems != null) 0 else 1)
    }
    var selectedShowForEpisodes by remember { mutableStateOf<MovieBoxCatalogItem?>(initialShow) }
    var resumeEpisodeIndex by remember { mutableIntStateOf(initialEpisodeIndex) }
    var resumePositionMs by remember { mutableLongStateOf(initialPositionMs) }
    LaunchedEffect(Unit) {
        MovieBoxResolver.loadShortsHistory(context)
    }
    val shortsHistory = MovieBoxResolver.shortsHistory
    var searchQuery by remember { mutableStateOf("") }
    var submittedSearch by remember { mutableStateOf("") }
    var filterGroups by remember { mutableStateOf<List<MovieBoxFilterGroup>>(emptyList()) }
    var selectedSort by remember { mutableStateOf("ForYou") }
    var selectedLang by remember { mutableStateOf("All") }
    var selectedGenre by remember { mutableStateOf("All") }
    var selectedCountry by remember { mutableStateOf("All") }
    var showFilters by remember { mutableStateOf(initialBrowseMode) }

    var reelItems by remember { mutableStateOf(initialShow?.let { listOf(it) } ?: initialItems ?: emptyList()) }
    var isLoadingReel by remember { mutableStateOf(initialShow == null && initialItems == null) }
    var isLoadingMoreReel by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var browseItems by remember { mutableStateOf<List<MovieBoxCatalogItem>>(emptyList()) }
    var browsePage by remember { mutableIntStateOf(1) }
    var browseEnd by remember { mutableStateOf(false) }
    var browseGen by remember { mutableIntStateOf(0) }
    var browseReload by remember { mutableIntStateOf(0) }
    var loadedBrowseKey by remember { mutableStateOf("") }
    var isLoadingBrowse by remember { mutableStateOf(false) }
    var isLoadingMoreBrowse by remember { mutableStateOf(false) }
    val browseGridState = rememberLazyGridState()

    var activePlayerItems by remember { mutableStateOf(initialItems) }
    var activePlayerStartIndex by remember { mutableIntStateOf(initialIndex) }
    var showPlayerOverlay by remember { mutableStateOf(true) }

    val scope = rememberCoroutineScope()

    val hasFilters = selectedSort != "ForYou" || selectedLang != "All" ||
        selectedCountry != "All"
    val browseKey = "$submittedSearch|$selectedSort|$selectedLang|$selectedCountry"

    LaunchedEffect(reloadKey) {
        if (filterGroups.isEmpty()) {
            launch { filterGroups = MovieBoxResolver.fetchFilterItems() }
        }
        if (initialShow == null && initialItems == null) {
            isLoadingReel = true
            try {
                reelItems = MovieBoxResolver.fetchShortsReel(page = 1, perPage = 10)
            } finally {
                isLoadingReel = false
            }
        }
    }

    LaunchedEffect(mode, browseKey, browseReload) {
        if (mode == 1 && loadedBrowseKey != browseKey) {
            browseGen++
            browseEnd = false
            browsePage = 1
            browseItems = emptyList()
            isLoadingBrowse = true
            try {
                val list = if (submittedSearch.isNotBlank()) {
                    MovieBoxResolver.searchShorts(query = submittedSearch, page = 1, perPage = 20)
                } else {
                    MovieBoxResolver.fetchCatalogList(
                        subjectType = 7,
                        page = 1,
                        perPage = 20,
                        genre = null,
                        country = selectedCountry,
                        classify = selectedLang,
                        sort = selectedSort
                    )
                }
                browseItems = list
                loadedBrowseKey = browseKey
                browseGridState.scrollToItem(0)
            } finally {
                isLoadingBrowse = false
            }
        }
    }

    fun loadMoreBrowse() {
        if (isLoadingBrowse || isLoadingMoreBrowse || browseEnd || browseItems.isEmpty()) return
        val gen = browseGen
        scope.launch {
            isLoadingMoreBrowse = true
            try {
                val next = browsePage + 1
                val more = if (submittedSearch.isNotBlank()) {
                    MovieBoxResolver.searchShorts(query = submittedSearch, page = next, perPage = 20)
                } else {
                    MovieBoxResolver.fetchCatalogList(
                        subjectType = 7,
                        page = next,
                        perPage = 20,
                        genre = null,
                        country = selectedCountry,
                        classify = selectedLang,
                        sort = selectedSort
                    )
                }
                if (gen == browseGen) {
                    val merged = (browseItems + more).distinctBy { it.subjectId }
                    if (more.isEmpty() || merged.size == browseItems.size) {
                        browseEnd = true
                    } else {
                        browsePage = next
                        browseItems = merged
                    }
                }
            } finally {
                isLoadingMoreBrowse = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShortsTokens.Bg)
    ) {
        Crossfade(targetState = mode, animationSpec = tween(260), label = "mode") { m ->
            if (m == 0) {
                val itemsToPlay = activePlayerItems ?: reelItems
                when {
                    isLoadingReel && itemsToPlay.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = ShortsTokens.Crimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    itemsToPlay.isEmpty() -> {
                        EmptyState(
                            title = "No shorts right now",
                            subtitle = "Check your connection and try again.",
                            onRetry = { reloadKey++ }
                        )
                    }
                    else -> {
                        ShortsVerticalPlayer(
                            items = itemsToPlay,
                            startIndex = activePlayerStartIndex,
                            selectedShow = selectedShowForEpisodes,
                            initialEpIndex = resumeEpisodeIndex,
                            initialPosMs = resumePositionMs,
                            showOverlay = showPlayerOverlay,
                            onShowOverlayChange = { showPlayerOverlay = it },
                            onLoadMore = {
                                if (activePlayerItems == null && selectedShowForEpisodes == null && !isLoadingMoreReel) {
                                    scope.launch {
                                        isLoadingMoreReel = true
                                        try {
                                            val nextPage = (reelItems.size / 10) + 1
                                            val more = MovieBoxResolver.fetchShortsReel(page = nextPage, perPage = 10)
                                            if (more.isNotEmpty()) {
                                                reelItems = (reelItems + more).distinctBy { it.subjectId }
                                            }
                                        } finally {
                                            isLoadingMoreReel = false
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 56.dp)
                ) {
                    // Search bar for Shorts
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ShortsTokens.ChipBg)
                            .border(1.dp, ShortsTokens.Border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = ShortsTokens.Muted, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search Shorts dramas...", color = ShortsTokens.Muted, fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                cursorBrush = SolidColor(ShortsTokens.Crimson),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    loadedBrowseKey = ""
                                    submittedSearch = searchQuery.trim()
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = ShortsTokens.Muted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        searchQuery = ""
                                        if (submittedSearch.isNotEmpty()) {
                                            loadedBrowseKey = ""
                                            submittedSearch = ""
                                        }
                                    }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showFilters && submittedSearch.isBlank(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(220))
                    ) {
                        MovieBoxFilterPanel(
                            filterGroups = filterGroups,
                            selectedSort = selectedSort,
                            selectedLang = selectedLang,
                            selectedGenre = selectedGenre,
                            selectedCountry = selectedCountry,
                            selectedYear = "All",
                            showGenre = false,
                            showYear = false,
                            onSortChange = { selectedSort = it },
                            onLangChange = { selectedLang = it },
                            onGenreChange = { selectedGenre = it },
                            onCountryChange = { selectedCountry = it },
                            onYearChange = {},
                            onReset = {
                                selectedSort = "ForYou"
                                selectedLang = "All"
                                selectedCountry = "All"
                            }
                        )
                    }
                    if (submittedSearch.isBlank() && shortsHistory.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = "Continue Watching",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            androidx.compose.foundation.lazy.LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(shortsHistory.size, key = { shortsHistory[it].subjectId }) { idx ->
                                    val h = shortsHistory[idx]
                                    val frac = if (h.durationMs > 0L) (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                    Column(
                                        modifier = Modifier
                                            .width(104.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedShowForEpisodes = h.toCatalogItem()
                                                resumeEpisodeIndex = h.episodeIndex
                                                resumePositionMs = h.positionMs
                                                activePlayerItems = listOf(h.toCatalogItem())
                                                activePlayerStartIndex = 0
                                                showPlayerOverlay = true
                                                mode = 0
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(144.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(ShortsTokens.ChipBg)
                                        ) {
                                            AsyncImage(
                                                model = h.posterUrl,
                                                contentDescription = h.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Text(
                                                text = "EP ${h.episodeNumber}",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(5.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(Color(0xAA000000))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(18.dp)
                                                    .mochyPress { MovieBoxResolver.removeShortsHistory(context, h.subjectId) }
                                                    .clip(CircleShape)
                                                    .background(Color(0xAA000000))
                                                    .padding(2.dp)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .background(Color(0x55FFFFFF))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .fillMaxWidth(frac)
                                                        .background(ShortsTokens.Crimson)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = h.title,
                                            color = ShortsTokens.Text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    PosterGrid(
                        items = browseItems,
                        columns = 2,
                        state = browseGridState,
                        isLoading = isLoadingBrowse,
                        isLoadingMore = isLoadingMoreBrowse,
                        onLoadMore = { loadMoreBrowse() },
                        onRetry = {
                            loadedBrowseKey = ""
                            browseReload++
                        },
                        onItemClick = { item ->
                            selectedShowForEpisodes = item
                            resumeEpisodeIndex = 0
                            resumePositionMs = 0L
                            activePlayerItems = listOf(item)
                            activePlayerStartIndex = 0
                            showPlayerOverlay = true
                            mode = 0
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Top scrim so the floating header stays legible over video
        AnimatedVisibility(
            visible = mode == 0 && showPlayerOverlay,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0x8C000000), Color.Transparent))
                    )
            )
        }

        // Header
        AnimatedVisibility(
            visible = mode != 0 || showPlayerOverlay,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    showBackground = mode != 0,
                    onClick = {
                        if (mode == 0 && initialShow == null && selectedShowForEpisodes != null) {
                            selectedShowForEpisodes = null
                            mode = 1
                        } else {
                            onBack()
                        }
                    }
                )

                Text(
                    text = if (mode == 1) "Shorts Browse" else (selectedShowForEpisodes?.title ?: "Shorts TV"),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mode == 1) {
                        val filtersOpen = showFilters
                        GlassIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Filters",
                            onClick = { showFilters = !showFilters },
                            container = if (filtersOpen) Color.White else ShortsTokens.Glass,
                            contentColor = if (filtersOpen) Color.Black else Color.White,
                            showBadge = hasFilters && !filtersOpen
                        )
                        GlassIconButton(
                            icon = Icons.Default.PlayArrow,
                            contentDescription = "Shorts Player",
                            onClick = {
                                selectedShowForEpisodes = null
                                activePlayerItems = null
                                showPlayerOverlay = true
                                mode = 0
                            }
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Reel player ─────────────────────────────

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortsVerticalPlayer(
    items: List<MovieBoxCatalogItem>,
    startIndex: Int,
    selectedShow: MovieBoxCatalogItem? = null,
    initialEpIndex: Int = 0,
    initialPosMs: Long = 0L,
    showOverlay: Boolean = true,
    onShowOverlayChange: (Boolean) -> Unit = {},
    onLoadMore: () -> Unit
) {
    var isMuted by remember { mutableStateOf(false) }
    var useZoom by remember { mutableStateOf(true) }
    var showEpisodes by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var selectedQualityRes by remember { mutableStateOf<String?>(null) }
    var activeEpisodes by remember(selectedShow?.subjectId) { mutableStateOf<List<MovieBoxShortEpisode>>(emptyList()) }
    var activeEpIndex by remember(selectedShow?.subjectId, initialEpIndex) { mutableIntStateOf(initialEpIndex) }
    val scope = rememberCoroutineScope()

    if (selectedShow != null) {
        val epCount = activeEpisodes.size.coerceAtLeast(1)
        val epPagerState = rememberPagerState(initialPage = 0) { epCount }
        var didScrollInitialEp by remember(selectedShow.subjectId, initialEpIndex) { mutableStateOf(false) }
        LaunchedEffect(selectedShow.subjectId) {
            activeEpisodes = MovieBoxResolver.fetchShortEpisodes(selectedShow.subjectId, season = 1)
        }
        LaunchedEffect(activeEpisodes.size, initialEpIndex) {
            if (activeEpisodes.isNotEmpty() && !didScrollInitialEp) {
                didScrollInitialEp = true
                if (initialEpIndex > 0) {
                    epPagerState.scrollToPage(initialEpIndex.coerceIn(0, activeEpisodes.lastIndex))
                }
            }
        }

        LaunchedEffect(epPagerState.currentPage, activeEpisodes.size) {
            if (activeEpisodes.isNotEmpty()) {
                activeEpIndex = epPagerState.currentPage.coerceIn(0, activeEpisodes.lastIndex)
            }
        }

        if (activeEpisodes.isEmpty() && selectedShow.firstEpUrl.isNullOrBlank()) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ShortsTokens.Crimson)
            }
        } else {
            VerticalPager(
                state = epPagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { epPage ->
                val ep = activeEpisodes.getOrNull(epPage)
                val isActivePage = epPagerState.currentPage == epPage
                ShortsReelPage(
                    item = selectedShow,
                    isActive = isActivePage,
                    activeEp = ep,
                    episodeIndex = epPage,
                    episodeCount = activeEpisodes.size,
                    initialPosMs = if (epPage == initialEpIndex) initialPosMs else 0L,
                    selectedQualityRes = selectedQualityRes,
                    isMuted = isMuted,
                    useZoom = useZoom,
                    showOverlay = showOverlay,
                    onShowOverlayChange = onShowOverlayChange,
                    onToggleMute = { isMuted = !isMuted },
                    onToggleZoom = { useZoom = !useZoom },
                    onOpenQuality = { showQualitySheet = true },
                    onOpenEpisodes = { showEpisodes = true },
                    onEnded = {
                        if (epPage + 1 < activeEpisodes.size) {
                            scope.launch { epPagerState.animateScrollToPage(epPage + 1) }
                        }
                    },
                    modifier = Modifier.graphicsLayer {
                        val o = ((epPagerState.currentPage - epPage) + epPagerState.currentPageOffsetFraction)
                            .absoluteValue.coerceIn(0f, 1f)
                        val s = 1f - 0.07f * o
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.5f * o
                    }
                )
            }
        }

        if (showEpisodes) {
            EpisodeSheet(
                title = selectedShow.title,
                episodes = activeEpisodes,
                activeIndex = epPagerState.currentPage,
                onSelect = { idx ->
                    showEpisodes = false
                    scope.launch { epPagerState.scrollToPage(idx) }
                },
                onDismiss = { showEpisodes = false }
            )
        }
        if (showQualitySheet) {
            val curEp = activeEpisodes.getOrNull(epPagerState.currentPage)
            QualitySheet(
                qualities = curEp?.qualities.orEmpty(),
                selectedRes = selectedQualityRes,
                onSelect = { res ->
                    selectedQualityRes = res
                    showQualitySheet = false
                },
                onDismiss = { showQualitySheet = false }
            )
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    ) { items.size }

    LaunchedEffect(pagerState.currentPage, items.size) {
        if (pagerState.currentPage >= items.size - 3) onLoadMore()
    }
    LaunchedEffect(pagerState.currentPage) {
        activeEpisodes = emptyList()
        activeEpIndex = 0
        val current = items.getOrNull(pagerState.currentPage)
        if (current != null) {
            activeEpisodes = MovieBoxResolver.fetchShortEpisodes(current.subjectId, season = 1)
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1
    ) { page ->
        val item = items[page]
        val isActivePage = pagerState.currentPage == page

        ShortsReelPage(
            item = item,
            isActive = isActivePage,
            activeEp = if (isActivePage) activeEpisodes.getOrNull(activeEpIndex) else null,
            episodeIndex = if (isActivePage) activeEpIndex else 0,
            episodeCount = if (isActivePage) activeEpisodes.size else 0,
            initialPosMs = 0L,
            selectedQualityRes = selectedQualityRes,
            isMuted = isMuted,
            useZoom = useZoom,
            showOverlay = showOverlay,
            onShowOverlayChange = onShowOverlayChange,
            onToggleMute = { isMuted = !isMuted },
            onToggleZoom = { useZoom = !useZoom },
            onOpenQuality = { showQualitySheet = true },
            onOpenEpisodes = { showEpisodes = true },
            onEnded = {
                if (activeEpIndex + 1 < activeEpisodes.size) {
                    activeEpIndex++
                } else if (pagerState.currentPage + 1 < items.size) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            modifier = Modifier.graphicsLayer {
                val o = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)
                val s = 1f - 0.07f * o
                scaleX = s
                scaleY = s
                alpha = 1f - 0.5f * o
            }
        )
    }

    if (showEpisodes) {
        EpisodeSheet(
            title = items.getOrNull(pagerState.currentPage)?.title.orEmpty(),
            episodes = activeEpisodes,
            activeIndex = activeEpIndex,
            onSelect = {
                activeEpIndex = it
                showEpisodes = false
            },
            onDismiss = { showEpisodes = false }
        )
    }
    if (showQualitySheet) {
        val curEp = activeEpisodes.getOrNull(activeEpIndex)
        QualitySheet(
            qualities = curEp?.qualities.orEmpty(),
            selectedRes = selectedQualityRes,
            onSelect = { res ->
                selectedQualityRes = res
                showQualitySheet = false
            },
            onDismiss = { showQualitySheet = false }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ShortsReelPage(
    item: MovieBoxCatalogItem,
    isActive: Boolean,
    activeEp: MovieBoxShortEpisode?,
    episodeIndex: Int = 0,
    episodeCount: Int,
    initialPosMs: Long = 0L,
    selectedQualityRes: String?,
    isMuted: Boolean,
    useZoom: Boolean,
    showOverlay: Boolean,
    onShowOverlayChange: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onToggleZoom: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onEnded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    // The player listener lives longer than one composition: always read fresh values.
    val isActiveState by rememberUpdatedState(isActive)
    val onEndedState by rememberUpdatedState(onEnded)
    val pickedQuality = remember(activeEp, selectedQualityRes) {
        val quals = activeEp?.qualities.orEmpty()
        if (selectedQualityRes != null) quals.firstOrNull { it.resolution == selectedQualityRes }
        else quals.firstOrNull()
    }
    val streamUrl = pickedQuality?.url ?: activeEp?.videoUrl ?: item.firstEpUrl
    val activeResLabel = pickedQuality?.resolution?.let { "${it}p" }
        ?: activeEp?.qualities?.firstOrNull()?.resolution?.let { "${it}p" }
        ?: "Auto"
    var isPaused by remember { mutableStateOf(false) }
    var is2xSpeed by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var durationMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var positionMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var firstFrame by remember(streamUrl) { mutableStateOf(false) }
    var isBuffering by remember(streamUrl) { mutableStateOf(false) }
    var progress by remember(streamUrl) { mutableFloatStateOf(0f) }
    var descExpanded by remember { mutableStateOf(false) }

    // One PlayerView per page; the ExoPlayer is swapped underneath it per episode.
    val playerView = remember {
        (LayoutInflater.from(context).inflate(R.layout.cine_player_texture, null, false) as PlayerView).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
            subtitleView?.visibility = View.GONE
        }
    }

    val playerScope = rememberCoroutineScope()
    var resumePosMs by remember(activeEp?.miniId, item.subjectId) { mutableLongStateOf(initialPosMs) }
    val player = remember(streamUrl) {
        if (streamUrl.isNullOrBlank()) null
        else {
            val mediaSourceFactory = DefaultMediaSourceFactory(
                OkHttpDataSource.Factory(ZenkaiPlayerEngine.sharedOkHttpClient)
            )
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(mediaSourceFactory)
                .build().apply {
                    setAudioAttributes(AudioAttributes.DEFAULT, true)
                    volume = if (isMuted) 0f else 1f
                    repeatMode = Player.REPEAT_MODE_OFF
                    setMediaItem(MediaItem.fromUri(streamUrl))
                    if (resumePosMs > 0L) seekTo(resumePosMs)
                    prepare()
                    playWhenReady = isActive && !isPaused
                }
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive) isPaused = false
    }

    LaunchedEffect(player, isActive, isPaused, isMuted, is2xSpeed) {
        val p = player ?: return@LaunchedEffect
        p.volume = if (isMuted) 0f else 1f
        p.setPlaybackSpeed(if (is2xSpeed) 2.0f else 1.0f)
        p.playWhenReady = isActive && !isPaused
        if (!isActive) p.seekTo(0)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED && isActiveState) onEndedState()
            }

            override fun onRenderedFirstFrame() {
                firstFrame = true
            }
        }
        playerView.player = player
        player?.addListener(listener)
        isBuffering = player?.playbackState == Player.STATE_BUFFERING
        onDispose {
            val pos = player?.currentPosition ?: positionMs
            val dur = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs
            if (isActiveState && pos > 1000L) {
                MovieBoxResolver.saveShortsProgress(
                    context = context,
                    item = item,
                    episodeIndex = episodeIndex,
                    episodeNumber = activeEp?.episode ?: (episodeIndex + 1),
                    positionMs = pos,
                    durationMs = dur
                )
            }
            player?.removeListener(listener)
            if (playerView.player === player) playerView.player = null
            player?.release()
        }
    }

    LaunchedEffect(player, isActive) {
        val p = player ?: return@LaunchedEffect
        if (!isActive) return@LaunchedEffect
        var tick = 0
        while (true) {
            val d = p.duration
            val pos = p.currentPosition
            if (d != C.TIME_UNSET && d > 0) {
                durationMs = d
                if (!isScrubbing) {
                    positionMs = pos
                    resumePosMs = pos
                    progress = (pos.toFloat() / d.toFloat()).coerceIn(0f, 1f)
                }
                if (tick % 12 == 0 && pos > 1500L) {
                    MovieBoxResolver.saveShortsProgress(
                        context = context,
                        item = item,
                        episodeIndex = episodeIndex,
                        episodeNumber = activeEp?.episode ?: (episodeIndex + 1),
                        positionMs = pos,
                        durationMs = d
                    )
                }
                tick++
            }
            delay(150)
        }
    }

    val posterAlpha by animateFloatAsState(if (firstFrame) 0f else 1f, tween(320), label = "poster")
    val animatedProgress by animateFloatAsState(progress, tween(200, easing = LinearEasing), label = "progress")
    val showSpinner = isActive && (player == null || !firstFrame || isBuffering)

    LaunchedEffect(isActive, showOverlay, isPaused, isScrubbing, activeEp?.miniId) {
        if (isActive && showOverlay && !isPaused && !isScrubbing) {
            delay(3000L)
            onShowOverlayChange(false)
        }
    }

    val epLabel = when {
        episodeCount > 0 -> "EP ${activeEp?.episode ?: 1} / $episodeCount"
        item.totalEpisode > 0 -> "${item.totalEpisode} EPISODES"
        else -> "SHORT DRAMA"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(player, showOverlay) {
                detectTapGestures(
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!showOverlay) {
                            onShowOverlayChange(true)
                        } else {
                            isPaused = !isPaused
                            onShowOverlayChange(true)
                        }
                    },
                    onPress = {
                        val holdJob = playerScope.launch {
                            kotlinx.coroutines.delay(280L)
                            is2xSpeed = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            holdJob.cancel()
                            is2xSpeed = false
                        }
                    }
                )
            }
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = posterAlpha }
        )

        AndroidView(
            factory = { playerView },
            update = {
                it.resizeMode = if (useZoom) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showSpinner,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            CircularProgressIndicator(
                color = ShortsTokens.Crimson,
                strokeWidth = 2.dp,
                modifier = Modifier.size(30.dp)
            )
        }

        AnimatedVisibility(
            visible = is2xSpeed,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120))
        ) {
            Text(
                "2x",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color(0xAA000000),
                        offset = androidx.compose.ui.geometry.Offset(0f, 2f),
                        blurRadius = 6f
                    )
                )
            )
        }

        AnimatedVisibility(
            visible = isPaused,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.7f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 1.2f)
        ) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }

        // Bottom gradient + info + rail (auto-hides after 3s)
        AnimatedVisibility(
            visible = showOverlay || isPaused || isScrubbing,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x99000000), Color(0xF2000000))
                    )
                )
                .padding(top = 56.dp)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetaChip(text = epLabel, showDot = true)
                        if (item.genre.isNotBlank()) {
                            MetaChip(text = item.genre.substringBefore(",").uppercase())
                        }
                    }
                    Text(
                        item.title,
                        color = Color.White,
                        style = ShortsType.Title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.description.isNotBlank()) {
                        Text(
                            item.description,
                            color = ShortsTokens.Muted,
                            style = ShortsType.Body,
                            maxLines = if (descExpanded) 8 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { descExpanded = !descExpanded }
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ShortsRailButton(
                        icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        label = if (isMuted) "Muted" else "Sound",
                        onClick = onToggleMute
                    )
                    ShortsRailButton(
                        icon = Icons.Default.HighQuality,
                        label = activeResLabel,
                        onClick = onOpenQuality
                    )
                    ShortsRailButton(
                        icon = Icons.Default.AspectRatio,
                        label = if (useZoom) "Fill" else "Fit",
                        onClick = onToggleZoom
                    )
                    ShortsRailButton(
                        icon = Icons.Default.FormatListNumbered,
                        label = if (episodeCount > 0) "$episodeCount Eps" else "Episodes",
                        onClick = onOpenEpisodes
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (isScrubbing && durationMs > 0L) {
                val curSec = ((scrubFraction * durationMs).toLong() / 1000L).coerceAtLeast(0L)
                val totSec = (durationMs / 1000L).coerceAtLeast(0L)
                Text(
                    text = "${"%02d:%02d".format(curSec / 60, curSec % 60)} / ${"%02d:%02d".format(totSec / 60, totSec % 60)}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Swipable / scrubbable bottom seek bar
            var barWidthPx by remember { mutableIntStateOf(1) }
            val shownFraction = if (isScrubbing) scrubFraction else animatedProgress
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(player, durationMs) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            if (durationMs > 0L) {
                                player?.seekTo((frac * durationMs).toLong())
                                progress = frac
                            }
                        }
                    }
                    .pointerInput(player, durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                scrubFraction = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                if (durationMs > 0L) {
                                    player?.seekTo((scrubFraction * durationMs).toLong())
                                    progress = scrubFraction
                                }
                                isScrubbing = false
                            },
                            onDragCancel = { isScrubbing = false }
                        )
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (isScrubbing) 5.dp else 3.dp)
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(shownFraction)
                            .background(ShortsTokens.Crimson)
                    )
                }
            }
        }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualitySheet(
    qualities: List<MovieBoxResolver.MovieBoxShortQuality>,
    selectedRes: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ShortsTokens.Surface,
        scrimColor = Color(0x99000000),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Video Quality", color = ShortsTokens.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            listOf(null to "Auto (Best)").plus(qualities.map { it.resolution to "${it.resolution}p" }).forEach { (resKey, label) ->
                val sel = selectedRes == resKey
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mochyPress { onSelect(resKey) }
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) ShortsTokens.Crimson else ShortsTokens.ChipBg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = Color.White, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                    if (sel) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodeSheet(
    title: String,
    episodes: List<MovieBoxShortEpisode>,
    activeIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val columns = 5
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (activeIndex - activeIndex % columns).coerceAtLeast(0)
    )
    val cellShape = RoundedCornerShape(14.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ShortsTokens.Surface,
        scrimColor = Color(0x99000000),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Text(
                title,
                color = ShortsTokens.Text,
                style = ShortsType.Heading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (episodes.isEmpty()) "Loading episodes" else "${episodes.size} episodes",
                color = ShortsTokens.Muted,
                style = ShortsType.Caption
            )
            Spacer(Modifier.height(16.dp))

            if (episodes.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = ShortsTokens.Crimson,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(episodes.indices.toList()) { idx ->
                        val ep = episodes[idx]
                        val sel = idx == activeIndex
                        val bg by animateColorAsState(
                            if (sel) ShortsTokens.Crimson else ShortsTokens.ChipBg,
                            tween(200),
                            label = "epBg"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .pressClickable(pressedScale = 0.92f) { onSelect(idx) }
                                .clip(cellShape)
                                .background(bg)
                                .border(1.dp, if (sel) Color.Transparent else ShortsTokens.Border, cellShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${ep.episode}",
                                color = Color.White,
                                style = ShortsType.Button.copy(fontSize = 14.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Catalog screen ─────────────────────────────

@Composable
fun MovieBoxCatalogScreen(
    onBack: () -> Unit,
    onOpenTmdb: (id: Int, type: String) -> Unit
) {
    var filterGroups by remember { mutableStateOf<List<MovieBoxFilterGroup>>(emptyList()) }
    var subjectType by remember { mutableIntStateOf(1) } // 1 = Movies, 2 = Series, 7 = Shorts TV
    var selectedSort by remember { mutableStateOf("ForYou") }
    var selectedLang by remember { mutableStateOf("All") }
    var selectedGenre by remember { mutableStateOf("All") }
    var selectedCountry by remember { mutableStateOf("All") }
    var selectedYear by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var submittedSearch by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<MovieBoxCatalogItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var activeShortsPlayer by remember { mutableStateOf<Pair<List<MovieBoxCatalogItem>, Int>?>(null) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        filterGroups = MovieBoxResolver.fetchFilterItems()
    }

    LaunchedEffect(subjectType, selectedSort, selectedLang, selectedGenre, selectedCountry, selectedYear, submittedSearch, reload) {
        generation++
        endReached = false
        page = 1
        items = emptyList()
        isLoading = true
        try {
            items = if (submittedSearch.isNotBlank()) {
                MovieBoxResolver.searchCatalog(
                    query = submittedSearch,
                    subjectType = subjectType,
                    page = 1,
                    perPage = 20
                )
            } else {
                MovieBoxResolver.fetchCatalogList(
                    subjectType = subjectType,
                    page = 1,
                    perPage = 24,
                    genre = selectedGenre,
                    country = selectedCountry,
                    year = selectedYear,
                    classify = selectedLang,
                    sort = selectedSort
                )
            }
            gridState.scrollToItem(0)
        } finally {
            isLoading = false
        }
    }

    fun loadMore() {
        if (isLoading || isLoadingMore || endReached || items.isEmpty()) return
        val gen = generation
        scope.launch {
            isLoadingMore = true
            try {
                val next = page + 1
                val more = if (submittedSearch.isNotBlank()) {
                    MovieBoxResolver.searchCatalog(
                        query = submittedSearch,
                        subjectType = subjectType,
                        page = next,
                        perPage = 20
                    )
                } else {
                    MovieBoxResolver.fetchCatalogList(
                        subjectType = subjectType,
                        page = next,
                        perPage = 24,
                        genre = selectedGenre,
                        country = selectedCountry,
                        year = selectedYear,
                        classify = selectedLang,
                        sort = selectedSort
                    )
                }
                if (gen == generation) {
                    val merged = (items + more).distinctBy { it.subjectId }
                    if (more.isEmpty() || merged.size == items.size) {
                        endReached = true
                    } else {
                        page = next
                        items = merged
                    }
                }
            } finally {
                isLoadingMore = false
            }
        }
    }

    if (activeShortsPlayer != null) {
        ShortsTvScreen(
            onBack = { activeShortsPlayer = null },
            initialItems = activeShortsPlayer!!.first,
            initialIndex = activeShortsPlayer!!.second
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShortsTokens.Bg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                size = 38.dp,
                container = ShortsTokens.ChipBg
            )
            Text("Catalog", color = ShortsTokens.Text, style = ShortsType.Title)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ShortsTokens.ChipBg)
                .border(1.dp, ShortsTokens.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = ShortsTokens.Muted, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    val hint = when (subjectType) {
                        1 -> "Search movies..."
                        2 -> "Search series..."
                        else -> "Search Shorts dramas..."
                    }
                    Text(hint, color = ShortsTokens.Muted, fontSize = 13.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(ShortsTokens.Crimson),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        submittedSearch = searchQuery.trim()
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = ShortsTokens.Muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            searchQuery = ""
                            if (submittedSearch.isNotEmpty()) {
                                submittedSearch = ""
                            }
                        }
                )
            }
        }

        SegmentedControl(
            labels = listOf("Movies", "Series", "Shorts TV"),
            selected = when (subjectType) {
                1 -> 0
                2 -> 1
                else -> 2
            },
            onSelect = { subjectType = when (it) { 0 -> 1; 1 -> 2; else -> 7 } },
            segmentWidth = 96.dp,
            container = ShortsTokens.ChipBg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )

        AnimatedVisibility(visible = submittedSearch.isBlank()) {
            MovieBoxFilterPanel(
                filterGroups = filterGroups,
                selectedSort = selectedSort,
                selectedLang = selectedLang,
                selectedGenre = selectedGenre,
                selectedCountry = selectedCountry,
                selectedYear = selectedYear,
                showYear = subjectType != 7,
                onSortChange = { selectedSort = it },
                onLangChange = { selectedLang = it },
                onGenreChange = { selectedGenre = it },
                onCountryChange = { selectedCountry = it },
                onYearChange = { selectedYear = it },
                onReset = {
                    selectedSort = "ForYou"
                    selectedLang = "All"
                    selectedGenre = "All"
                    selectedCountry = "All"
                    selectedYear = "All"
                }
            )
        }

        PosterGrid(
            items = items,
            columns = 3,
            state = gridState,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            onLoadMore = { loadMore() },
            onRetry = { reload++ },
            onItemClick = { item ->
                if (item.subjectType == 7 || subjectType == 7) {
                    val idx = items.indexOfFirst { it.subjectId == item.subjectId }.coerceAtLeast(0)
                    activeShortsPlayer = items to idx
                } else {
                    scope.launch {
                        val tmdb = lookupTmdbId(item)
                        if (tmdb != null) onOpenTmdb(tmdb.first, tmdb.second)
                    }
                }
            },
            modifier = Modifier.weight(1f)
        )
    }
}

// ───────────────────────────── Filters ─────────────────────────────

@Composable
private fun MovieBoxFilterPanel(
    filterGroups: List<MovieBoxFilterGroup>,
    selectedSort: String,
    selectedLang: String,
    selectedGenre: String,
    selectedCountry: String,
    selectedYear: String,
    showGenre: Boolean = true,
    showYear: Boolean,
    onSortChange: (String) -> Unit,
    onLangChange: (String) -> Unit,
    onGenreChange: (String) -> Unit,
    onCountryChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    onReset: (() -> Unit)? = null
) {
    val sortOpts = filterGroups.firstOrNull { it.filterType == "sort" }?.options ?: listOf("ForYou", "Hottest", "Latest", "Rating")
    val langOpts = filterGroups.firstOrNull { it.filterType == "classify" }?.options ?: listOf("All", "Original Audio", "Hindi dub", "English dub", "Tamil dub", "Telugu dub")
    val genreOpts = filterGroups.firstOrNull { it.filterType == "genre" }?.options ?: listOf("All", "Action", "Adventure", "Animation", "Comedy", "Drama", "Fantasy", "Horror", "Romance", "Sci-Fi", "Thriller")
    val countryOpts = filterGroups.firstOrNull { it.filterType == "country" }?.options ?: listOf("All", "United States", "India", "Korea", "Japan", "China", "United Kingdom")
    val yearOpts = filterGroups.firstOrNull { it.filterType == "year" }?.options ?: listOf("All", "2026", "2025", "2024", "2023", "2022", "2021")

    val hasActive = selectedSort != "ForYou" || selectedLang != "All" ||
        selectedGenre != "All" || selectedCountry != "All" || (showYear && selectedYear != "All")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChipRow("Sort", sortOpts, selectedSort, onSortChange)
        FilterChipRow("Lang", langOpts, selectedLang, onLangChange)
        if (showGenre) FilterChipRow("Genre", genreOpts, selectedGenre, onGenreChange)
        FilterChipRow("Region", countryOpts, selectedCountry, onCountryChange)
        if (showYear) FilterChipRow("Year", yearOpts, selectedYear, onYearChange)

        if (onReset != null) {
            AnimatedVisibility(
                visible = hasActive,
                enter = fadeIn(tween(160)) + expandVertically(),
                exit = fadeOut(tween(120)) + shrinkVertically()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        "Reset filters",
                        color = ShortsTokens.Crimson,
                        style = ShortsType.Button,
                        modifier = Modifier
                            .pressClickable { onReset() }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Fixed-width label column keeps every chip row aligned.
        Text(
            label.uppercase(),
            color = ShortsTokens.Muted,
            style = ShortsType.Caption,
            modifier = Modifier.width(52.dp)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { opt ->
                ShortsChip(
                    text = opt,
                    selected = opt.equals(selected, ignoreCase = true),
                    onClick = { onSelect(opt) }
                )
            }
        }
    }
}

@Composable
private fun ShortsChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    val bg by animateColorAsState(if (selected) Color.White else ShortsTokens.ChipBg, tween(200), label = "chipBg")
    val fg by animateColorAsState(
        if (selected) Color.Black else ShortsTokens.Text.copy(alpha = 0.8f),
        tween(200),
        label = "chipFg"
    )
    Box(
        modifier = Modifier
            .pressClickable(pressedScale = 0.95f) { onClick() }
            .clip(shape)
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else ShortsTokens.Border, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            color = fg,
            style = ShortsType.Chip.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            maxLines = 1
        )
    }
}

private suspend fun lookupTmdbId(item: MovieBoxCatalogItem): Pair<Int, String>? = withContext(Dispatchers.IO) {
    val cleanTitle = item.title.replace(Regex("""\[[^\]]*\]"""), "").trim()
    val mediaType = if (item.subjectType == 2) "tv" else "movie"
    val enc = URLEncoder.encode(cleanTitle, "UTF-8")
    val raw = TmdbRepository.executeTmdbGet("/search/$mediaType", "query=$enc&language=en-US") ?: return@withContext null
    val results = runCatching { JSONObject(raw).optJSONArray("results") }.getOrNull() ?: return@withContext null
    val first = results.optJSONObject(0) ?: return@withContext null
    val id = first.optInt("id", 0)
    if (id > 0) id to mediaType else null
}
