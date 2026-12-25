package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import com.nyyrox.aniverse.ui.components.rememberLightweightBlurSupported
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.hazeEffect
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.ZenkaCharacterPortrait
import com.nyyrox.aniverse.ui.components.ZenkaExpression
import com.nyyrox.aniverse.ui.components.winter.WinterSnowfall
import com.nyyrox.aniverse.ui.components.winter.winterSnowCap

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import kotlinx.coroutines.Job
import kotlin.math.floor
import kotlin.math.sin
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.lerp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.WatchHistoryItem
import com.nyyrox.aniverse.data.manga.MangaHistoryItem
import com.nyyrox.aniverse.data.novel.NovelHistoryItem
import com.nyyrox.aniverse.ui.theme.GlassBackdropHost
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalThemeSettings
import com.nyyrox.aniverse.ui.theme.aniGlass
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.styropyr0.prismal.PrismalGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

// ═════════════════════════════════════════════════════════════════════════════
//  Self-contained Home. No Ott* / Ani* components, no cards.
//  This file now holds the ANIME tab (AnimeHomeContent) plus the shared building blocks.
//  The single home entry point (category pills + All/Anime/Movies/Series/Manga/Novel)
//  is HomeScreen in UnifiedHomeScreen.kt.
// ═════════════════════════════════════════════════════════════════════════════

// ── Palette: every colour is chosen separately for dark and light ────────────

@Immutable
internal class HomePalette(
    val dark: Boolean,
    val glassOn: Boolean,
    val bg: Color,
    val text: Color,
    val textSub: Color,
    val textMuted: Color,
    val accentA: Color,
    val accentB: Color,
    val accentText: Color,
    val onAccent: Color,
    val flatFill: Color,
    val glassBorder: Color,
    val skeleton: Color,
    val skeletonHi: Color,
    val glow: Color,
    val rating: Color,
    val gradTop: Color,
    val gradMid: Color,
    val gradBot: Color
) {
    val accentBrush: Brush = Brush.horizontalGradient(listOf(accentA, accentB))
    val pageBrush: Brush = Brush.verticalGradient(0f to gradTop, 0.40f to gradMid, 1f to gradBot)
    val chipBg: Color get() = if (dark) Color(0x22FFFFFF) else Color(0x18000000)
    val chipActiveBg: Color get() = accentA
    val chipActiveText: Color get() = onAccent
}

/**
 * Black & white UI. Dark theme ratings and progress are white.
 * Dark: burgundy-to-black page gradient. Light: warm white page gradient.
 */
@Composable
internal fun rememberHomePalette(): HomePalette {
    val c = LocalAppColors.current
    val ts = LocalThemeSettings.current
    val dark = c.bg.luminance() < 0.5f
    val glassOn = ts.isGlassmorphismEnabled && PrismalGlass.supportsRefraction
    return remember(c.bg, glassOn) {
        if (dark) HomePalette(
            dark = true, glassOn = glassOn, bg = Color(0xFF000000),
            text = Color(0xFFFFFFFF),
            textSub = Color(0xFFD6D0D3),
            textMuted = Color(0xFF9D959A),
            accentA = Color(0xFFFFFFFF),
            accentB = Color(0xFFFFFFFF),
            accentText = Color(0xFFB4ACB0),
            onAccent = Color(0xFF000000),
            flatFill = Color(0xFF121215),
            glassBorder = Color(0x22FFFFFF),
            skeleton = Color(0xFF18181C),
            skeletonHi = Color(0xFF24242A),
            glow = Color.Transparent,
            rating = Color(0xFFFFFFFF),
            gradTop = Color(0xFF000000),
            gradMid = Color(0xFF000000),
            gradBot = Color(0xFF000000)
        ) else HomePalette(
            dark = false, glassOn = glassOn, bg = c.bg,
            text = Color(0xFF0D0A0B),
            textSub = Color(0xFF362F32),
            textMuted = Color(0xFF6A6266),
            accentA = Color(0xFF0D0A0B),
            accentB = Color(0xFF0D0A0B),
            accentText = Color(0xFF6A6266),
            onAccent = Color(0xFFFFFFFF),
            flatFill = Color(0xF2FFFFFF),
            glassBorder = Color(0x24000000),
            skeleton = Color(0xFFE6E0E2),
            skeletonHi = Color(0xFFF3EFF0),
            glow = Color(0x99FFFFFF),
            rating = Color(0xFFD0102A),
            gradTop = Color(0xFFF6E1E6),
            gradMid = Color(0xFFF7F3F4),
            gradBot = Color(0xFFF1EEEF)
        )
    }
}

/** Liquid glass when the profile toggle is on, a flat tinted pill when it is off. */
@Composable
internal fun Modifier.homeGlass(p: HomePalette, radius: Dp): Modifier =
    if (p.glassOn) {
        this.aniGlass(radius = radius)
    } else {
        val s = RoundedCornerShape(radius)
        this.clip(s).background(p.flatFill).border(0.8.dp, p.glassBorder, s)
    }

// Text / icons sitting on artwork always get a soft shadow instead of a background.
private val ImgShadow = Shadow(color = Color(0xAA000000), offset = Offset(0f, 2f), blurRadius = 8f)

/** Icon with no background: a soft dark copy underneath keeps it readable on any image. */
@Composable
private fun GlyphIcon(icon: ImageVector, desc: String?, size: Dp, modifier: Modifier = Modifier, tint: Color = Color.White) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color(0x73000000), modifier = Modifier.size(size).offset(0.dp, 1.5.dp))
        Icon(icon, desc, tint = tint, modifier = Modifier.size(size))
    }
}

@Composable
internal fun Modifier.tap(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    return this
        .zenkaiFocus(shape = RoundedCornerShape(14.dp), interactionSource = src)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
internal fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press"
    )
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .zenkaiFocus(shape = RoundedCornerShape(14.dp), interactionSource = src)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

/** 3D coverflow effect for horizontal rows: items fold away from the centre as they scroll. */
internal fun Modifier.rowTilt(state: LazyListState, index: Int): Modifier = this.graphicsLayer {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@graphicsLayer
    val vw = (info.viewportEndOffset - info.viewportStartOffset).toFloat().coerceAtLeast(1f)
    val x = ((item.offset + item.size / 2f - (info.viewportStartOffset + vw / 2f)) / (vw / 2f)).coerceIn(-1.2f, 1.2f)
    val ax = abs(x)
    rotationY = -x * 22f
    val s = 1f - 0.08f * ax
    scaleX = s
    scaleY = s
    alpha = (1f - 0.25f * ax * ax).coerceIn(0.4f, 1f)
    cameraDistance = 14f * density
}

/** Drag sideways (either way) and the card tilts in 3D, then springs back. */
@Composable
internal fun Modifier.dragTilt3d(): Modifier {
    val x = remember { Animatable(0f) }
    val w = remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    return this
        .onSizeChanged { w.floatValue = it.width.toFloat().coerceAtLeast(1f) }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = { scope.launch { x.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 220f)) } },
                onDragCancel = { scope.launch { x.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 220f)) } },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    scope.launch { x.snapTo((x.value + amount * 0.8f).coerceIn(-w.floatValue * 0.4f, w.floatValue * 0.4f)) }
                }
            )
        }
        .graphicsLayer {
            val f = (x.value / w.floatValue).coerceIn(-0.5f, 0.5f)
            translationX = x.value * 0.45f
            rotationY = -f * 60f
            rotationZ = f * 3f
            val s = 1f - 0.06f * abs(f)
            scaleX = s
            scaleY = s
            cameraDistance = 14f * density
        }
}

@Composable
internal fun Modifier.shimmer(p: HomePalette): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "x"
    )
    return this.background(
        Brush.horizontalGradient(
            listOf(p.skeleton, p.skeletonHi, p.skeleton),
            startX = -300f + x * 900f,
            endX = 300f + x * 900f
        )
    )
}

// ── Small shared pieces ──────────────────────────────────────────────────────

@Composable
private fun GradientPill(label: String, icon: ImageVector?, p: HomePalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .pressable(onClick)
            .clip(CircleShape)
            .background(p.accentBrush)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.onAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = p.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun GlassPill(label: String, icon: ImageVector?, p: HomePalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .pressable(onClick)
            .homeGlass(p, 999.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.text, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun SectionTitle(
    title: String,
    p: HomePalette,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(subtitle, color = p.textMuted, fontSize = 12.sp, maxLines = 1)
            }
        }
        trailingContent?.invoke()
        if (onSeeAll != null) {
            Text(
                "See all", color = p.accentText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.tap(onSeeAll).padding(6.dp)
            )
        }
    }
}

@Composable
internal fun ContinueWatchingSyncActions(
    vm: MainViewModel,
    p: HomePalette
) {
    val context = LocalContext.current
    var isPushing by remember { mutableStateOf(false) }
    var isPulling by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clickable(
                    enabled = !isPushing && !isPulling,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    isPushing = true
                    vm.pushToCloud { ok ->
                        isPushing = false
                        val signedIn = vm.authState::class.simpleName == "LoggedIn"
                        android.widget.Toast.makeText(
                            context,
                            when {
                                ok -> "Progress pushed to cloud"
                                !signedIn -> "Sign in to push progress"
                                else -> "Could not push progress, try again"
                            },
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isPushing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.7.dp,
                    color = p.accentText
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.CloudUpload,
                    contentDescription = "Push to cloud",
                    tint = p.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clickable(
                    enabled = !isPushing && !isPulling,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    isPulling = true
                    vm.pullFromCloud { ok ->
                        isPulling = false
                        val signedIn = vm.authState::class.simpleName == "LoggedIn"
                        android.widget.Toast.makeText(
                            context,
                            when {
                                ok -> "Pulled latest progress from cloud"
                                !signedIn -> "Sign in to pull progress"
                                else -> "No newer cloud progress found"
                            },
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isPulling) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.7.dp,
                    color = p.accentText
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = "Pull from cloud",
                    tint = p.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private fun ratingText(a: Anime): String? = a.score?.let { String.format("%.1f", it.toDouble() / 10.0) }

@Composable
private fun RatingText(a: Anime, p: HomePalette, iconSize: Dp = 13.dp, fontSize: androidx.compose.ui.unit.TextUnit = 12.sp) {
    val r = ratingText(a) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Star, null, tint = p.rating, modifier = Modifier.size(iconSize))
        Spacer(Modifier.width(3.dp))
        Text(r, color = p.rating, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun pickEpisode(anime: Anime): Int =
    if (anime.isMovie || anime.episodes == 1) 1
    else {
        val maxEp = (anime.episodes ?: 12).coerceAtLeast(1)
        ((anime.id % maxEp) + 1).coerceIn(1, maxEp)
    }

// ── Poster tile + rows ───────────────────────────────────────────────────────

@Composable
internal fun PosterTile(
    title: String, image: String?, meta: String?, p: HomePalette,
    anime: Anime? = null, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val coordinator = com.nyyrox.aniverse.ui.animation.LocalSharedPosterCoordinator.current
    var cardBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val isSharedActive = anime != null && coordinator?.activeAnimeId == anime.id && coordinator.isTransitioning

    Column(
        modifier
            .width(140.dp)
            .pressable {
                val bounds = cardBounds
                if (anime != null && coordinator != null && bounds != null && bounds.width > 0f) {
                    coordinator.startForwardTransition(
                        animeId = anime.id,
                        posterUrl = image ?: anime.cover,
                        bounds = bounds,
                        onNavigate = onClick
                    )
                } else {
                    onClick()
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .onGloballyPositioned { cardBounds = it.boundsInWindow() }
                .clip(RoundedCornerShape(25.dp))
                .shimmer(p)
                .winterSnowCap(16.dp)
        ) {
            AsyncImage(
                model = image, contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (isSharedActive) 0f else 1f },
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (anime != null && ratingText(anime) != null) {
                RatingText(anime, p)
                if (!meta.isNullOrBlank()) Text("  ·  ", color = p.textMuted, fontSize = 12.sp)
            }
            if (!meta.isNullOrBlank()) {
                Text(meta, color = p.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun AnimeRow(list: List<Anime>, p: HomePalette, onAnimeClick: (Int) -> Unit) {
    val st = rememberLazyListState()
    LazyRow(
        state = st,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(list, key = { i, a -> "${a.id}_$i" }) { i, anime ->
            PosterTile(anime.displayTitle, anime.cover, anime.displayFormat, p, anime, Modifier.rowTilt(st, i)) { onAnimeClick(anime.id) }
        }
    }
}

@Composable
internal fun Top10Row(list: List<Anime>, p: HomePalette, onAnimeClick: (Int) -> Unit) {
    val top = remember(list) { list.take(10) }
    val st = rememberLazyListState()
    LazyRow(
        state = st,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(top, key = { i, a -> "top_${a.id}_$i" }) { idx, anime ->
            Box(Modifier.rowTilt(st, idx).width(if (idx >= 9) 196.dp else 164.dp).height(184.dp).pressable { onAnimeClick(anime.id) }) {
                Text(
                    text = "${idx + 1}",
                    color = p.text.copy(alpha = 0.30f),
                    fontSize = 104.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-6).sp,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = 4.dp, y = 10.dp)
                )
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .width(118.dp).height(176.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .shimmer(p)
                        .winterSnowCap(14.dp)
                ) {
                    AsyncImage(
                        model = anime.cover, contentDescription = anime.displayTitle,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }
}

// ── Hero: 3D coverflow stack, swipe left/right (infinite), blurred poster backdrop ──

private val HeroCardW = 200.dp
private val HeroCardH = 292.dp
private val HeroCardShape = RoundedCornerShape(14.dp)

/** Blurred poster that fades out toward the bottom so it melts into the page gradient. Decoded tiny, so the blur is cheap. */
@Composable
private fun HeroBackdrop(poster: String?, p: HomePalette, modifier: Modifier) {
    val ctx = LocalContext.current
    Crossfade(
        targetState = poster,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0.40f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn
                )
            },
        label = "heroBg"
    ) { url ->
        val req = remember(url) { ImageRequest.Builder(ctx).data(url).size(96, 144).build() }
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = req, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(24.dp)
                    .graphicsLayer { scaleX = 1.25f; scaleY = 1.25f; alpha = if (p.dark) 0.60f else 0.50f }
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(p.gradTop.copy(alpha = 0.45f), Color.Transparent))
                )
            )
        }
    }
}

private const val TWO_PI = (2.0 * Math.PI).toFloat()

private val HeroEase = CubicBezierEasing(0.32f, 0f, 0.15f, 1f)

/** Progressive dark blur for a screen edge: strongest at the edge, gone toward the middle. */
@Composable
internal fun HomeEdgeBlur(haze: HazeState?, atTop: Boolean, tint: Color, modifier: Modifier = Modifier) {
    val strong = tint.copy(alpha = if (haze != null) 0.80f else 0.95f)
    val mid = tint.copy(alpha = if (haze != null) 0.42f else 0.68f)
    val clear = tint.copy(alpha = 0f)
    Box(modifier) {
        if (haze != null) {
            Box(
                Modifier.fillMaxSize().hazeEffect(
                    state = haze,
                    style = HazeStyle(backgroundColor = tint, tint = null, blurRadius = 28.dp, noiseFactor = 0f)
                ) {
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = if (atTop) 1f else 0f,
                        endIntensity = if (atTop) 0f else 1f
                    )
                }
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(if (atTop) listOf(strong, mid, clear) else listOf(clear, mid, strong))
            )
        )
    }
}

/**
 * One continuous position drives everything (3.0 = card 3 centred), so there is no index/offset
 * reset to glitch. Cards only ever show as: centre + one peeking on each side. Nothing reaches the edges.
 */
@Composable
internal fun HomeHero(
    shows: List<Anime>,
    vm: MainViewModel,
    p: HomePalette,
    listScrolling: Boolean,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: ((Int, Int) -> Unit)? = null
) {
    // Only display shows that have a valid TMDB logo PNG
    val tmdbPngShows = remember(shows, vm.tmdbArtworks) {
        val filtered = shows.filter { anime ->
            val logo = vm.tmdbArtworks[anime.id]?.logoUrl
            !logo.isNullOrBlank() && (logo.endsWith(".png", ignoreCase = true) || logo.contains("/t/p/"))
        }
        if (filtered.isNotEmpty()) filtered else shows.filter { vm.tmdbArtworks[it.id]?.logoUrl?.isNotBlank() == true }.ifEmpty { shows }
    }
    if (tmdbPngShows.isEmpty()) return
    val count = tmdbPngShows.size
    // Unlimited loop: start in the middle of an effectively endless pager.
    val pagerState = rememberPagerState(
        initialPage = if (count > 1) Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2) % count else 0,
        pageCount = { if (count > 1) Int.MAX_VALUE else 1 }
    )
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val blurOk = rememberLightweightBlurSupported()

    var pressed by remember { mutableStateOf(false) }
    val pressZoom by animateFloatAsState(
        targetValue = if (pressed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 260f),
        label = "heroPressZoom"
    )

    LaunchedEffect(pagerState, listScrolling, pressed, pagerState.settledPage, count) {
        if (count < 2 || listScrolling || pressed) return@LaunchedEffect
        delay(5500)
        pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(1100, easing = HeroEase))
    }

    // A tick when the finger has moved the carousel to another show (never on auto advance).
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.drop(1).collect {
            if (touched) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp.coerceIn(440.dp, 600.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pressed = true
                    touched = true
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        pressed = false
                    }
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val anime = tmdbPngShows[page.mod(count)]
            val artwork = vm.tmdbArtworks[anime.id]
            val backdrop = artwork?.backdropUrl?.takeIf { it.isNotBlank() }
                ?: anime.banner?.takeIf { it.isNotBlank() }
                ?: anime.cover

            LaunchedEffect(anime.id) {
                vm.loadTmdbArtwork(anime)
            }

            val isCurrentPage = pagerState.currentPage == page
            val kenBurns = remember { Animatable(1f) }
            LaunchedEffect(isCurrentPage) {
                if (isCurrentPage) kenBurns.animateTo(1.10f, tween(7000, easing = LinearEasing))
                else kenBurns.snapTo(1f)
            }

            // Pages stay in place: the incoming one fades in sharp out of a blur while it settles back from a zoom.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val d = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
                        val away = abs(d).coerceAtMost(1f)
                        translationX = -d * size.width
                        alpha = when {
                            away >= 1f -> 0f
                            d > 0f -> 1f - d
                            else -> 1f
                        }
                        val blurPx = away * 22.dp.toPx()
                        renderEffect = if (blurOk && blurPx > 1f) BlurEffect(blurPx, blurPx, TileMode.Clamp) else null
                        clip = true
                    }
            ) {
                val imageMotion = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val d = (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction
                        val scale = kenBurns.value * pressZoom * (1f + 0.12f * abs(d).coerceAtMost(1f))
                        scaleX = scale
                        scaleY = scale
                    }

                AsyncImage(
                    model = backdrop,
                    contentDescription = anime.displayTitle,
                    modifier = imageMotion,
                    contentScale = ContentScale.Crop
                )

                // Progressive blur: a blurred copy shown only toward the top and bottom edges.
                if (blurOk) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to Color.Black,
                                        0.24f to Color.Transparent,
                                        0.50f to Color.Transparent,
                                        0.82f to Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    ) {
                        AsyncImage(
                            model = backdrop,
                            contentDescription = null,
                            modifier = imageMotion.blur(28.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color(0xB3000000),
                            0.25f to Color(0x1F000000),
                            0.45f to Color(0x1F000000),
                            0.72f to Color(0xB3000000),
                            0.96f to Color.Black
                        )
                    )
                )
            }
        }

        WinterSnowfall(
            modifier = Modifier.fillMaxSize(),
            flakes = 24,
            strength = 0.62f
        )

        // Foreground details & actions aligned to bottom
        val currentAnime = tmdbPngShows[pagerState.currentPage.mod(count)]
        val currentArtwork = vm.tmdbArtworks[currentAnime.id]
        val logo = currentArtwork?.logoUrl?.takeIf { it.isNotBlank() }
        val title = currentArtwork?.title?.takeIf { it.isNotBlank() } ?: currentAnime.displayTitle

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    // Details dip out and back as the artwork changes underneath.
                    val t = (abs(pagerState.currentPageOffsetFraction) * 2f).coerceIn(0f, 1f)
                    alpha = 1f - t
                    translationY = 14.dp.toPx() * t
                }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TMDB Logo or Title Text
            if (logo != null) {
                AsyncImage(
                    model = logo,
                    contentDescription = title,
                    modifier = Modifier
                        .heightIn(max = 66.dp)
                        .fillMaxWidth(0.72f),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            // Metadata row: Airing | ★ 8.8 | TV-14 | TV | 1999 | Action, Adventure
            val rating = ratingText(currentAnime)
            val format = currentAnime.displayFormat ?: "TV"
            val year = currentAnime.seasonYear?.toString() ?: ""
            val genres = currentAnime.genres.take(2).joinToString(", ")
            val metaList = listOfNotNull(
                currentAnime.status.takeIf { it.isNotBlank() && it != "UNKNOWN" },
                rating?.let { "\u2605 $it" },
                format.takeIf { it.isNotBlank() },
                year.takeIf { it.isNotBlank() },
                genres.takeIf { it.isNotBlank() }
            )

            Text(
                text = metaList.joinToString("  |  "),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xD9FFFFFF),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Synopsis
            val desc = currentAnime.description.replace(Regex("<[^>]+>"), "").trim()
            if (desc.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Color(0xB3FFFFFF),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Action Buttons: White pill "Watch now" + circular action buttons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                // "Watch now" button
                Button(
                    onClick = {
                        if (onPlayClick != null) onPlayClick(currentAnime.id, 1)
                        else onAnimeClick(currentAnime.id)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Watch now",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Watchlist button
                val inList = vm.isInWatchlist(currentAnime.id)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .clickable { vm.toggleWatchlist(currentAnime) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (inList) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Watchlist",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                // Info / Details button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .clickable { onAnimeClick(currentAnime.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Details",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Carousel pager dots matching Image 3
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotCount = count.coerceAtMost(10)
                for (i in 0 until dotCount) {
                    val isCurrent = pagerState.currentPage.mod(count) * dotCount / count == i
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(4.dp)
                            .width(if (isCurrent) 22.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (isCurrent) Color.White else Color(0x55FFFFFF))
                            .clickable {
                                scope.launch {
                                    val target = (i * count + dotCount - 1) / dotCount
                                    pagerState.animateScrollToPage(
                                        pagerState.currentPage + target - pagerState.currentPage.mod(count)
                                    )
                                }
                            }
                    )
                }
            }
        }
    }
}

/** Page gradient (burgundy to black in dark, warm white in light) with a faint glow behind the cards. */
@Composable
internal fun HomeBackdrop(p: HomePalette) {
    Box(
        Modifier
            .fillMaxSize()
            .background(p.bg)
    )
}

// ── Episode feed item ────────────────────────────────────────────────────────

/** 16:9 thumbnail (tap = play) with label / title / meta underneath (tap = details). No card, no play button. */
@Composable
fun YouTubeStyleEpisodeCard(
    anime: Anime,
    episodeNumber: Int = 1,
    badgeText: String? = null,
    episodeStill: String? = null,
    logoUrl: String? = null,
    tmdbTitle: String? = null,
    onLoadStill: (() -> Unit)? = null,
    onLoadArtwork: (() -> Unit)? = null,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(anime.id, episodeNumber) {
        onLoadStill?.invoke()
        onLoadArtwork?.invoke()
    }

    val p = rememberHomePalette()
    val title = tmdbTitle?.takeIf { it.isNotBlank() } ?: anime.displayTitle
    val headerTitle = if (anime.isMovie) title else "$title • Episode $episodeNumber"
    val thumb = remember(episodeStill, anime.banner, anime.cover) {
        episodeStill?.takeIf { it.isNotBlank() }
            ?: anime.banner?.takeIf { it.isNotBlank() }
            ?: anime.cover
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .dragTilt3d()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .shimmer(p)
                .tap { onPlayClick(anime.id, episodeNumber) }
        ) {
            SubcomposeAsyncImage(
                model = thumb, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                error = {
                    AsyncImage(
                        model = anime.banner?.takeIf { it.isNotBlank() } ?: anime.cover,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                }
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color(0x99000000))
                )
            )
            if (!logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = logoUrl, contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 12.dp)
                        .heightIn(max = 30.dp)
                        .fillMaxWidth(0.45f),
                    contentScale = ContentScale.Fit, alignment = Alignment.BottomStart
                )
            }
            Text(
                "${anime.duration ?: 24} min", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                style = TextStyle(shadow = ImgShadow),
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
            )
        }

        Column(Modifier.fillMaxWidth().tap { onAnimeClick(anime.id) }.padding(top = 10.dp)) {
            if (!badgeText.isNullOrBlank()) {
                Text(badgeText, color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1)
                Spacer(Modifier.height(3.dp))
            }
            Text(
                headerTitle, color = p.text, fontSize = 16.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOfNotNull(anime.genres.take(2).joinToString(" • ").ifBlank { null }, anime.displayFormat ?: "TV")
                        .joinToString(" • "),
                    color = p.textSub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (ratingText(anime) != null) {
                    Text("  •  ", color = p.textMuted, fontSize = 12.5.sp)
                    RatingText(anime, p, 13.dp, 12.5.sp)
                }
            }
        }
    }
}

// ── Continue row ─────────────────────────────────────────────────────────────

internal enum class ContinueKind(val label: String) { ANIME("ANIME"), MANGA("MANGA"), NOVEL("NOVEL"), MOVIE("MOVIE") }

internal class ContinueEntry(
    val key: String,
    val kind: ContinueKind,
    val title: String,
    val subtitle: String,
    val progress: Float,
    val image: () -> Any?,
    val onOpen: () -> Unit,
    val onRemove: () -> Unit,
    val loadStill: (() -> Unit)? = null
)

private fun firstNonBlank(vararg s: String?): String? = s.firstOrNull { !it.isNullOrBlank() }

private fun Number?.asLong(): Long = this?.toLong() ?: 0L

@Composable
internal fun ContinueRow(
    animeHistory: List<WatchHistoryItem>,
    mangaHistory: List<MangaHistoryItem>,
    novelHistory: List<NovelHistoryItem>,
    p: HomePalette,
    stillFor: (Int, Int) -> String?,
    onLoadEpisodeStill: (Int, Int) -> Unit,
    onPlayAnime: (Int, Int) -> Unit,
    onReadManga: (String, String) -> Unit,
    onReadNovel: (String, String) -> Unit,
    onRemoveAnime: (Int) -> Unit,
    onRemoveManga: (String) -> Unit,
    onRemoveNovel: (String) -> Unit,
    title: String = "Continue Watching",
    subtitle: String? = "Pick up where you left off",
    trailingContent: (@Composable () -> Unit)? = null
) {
    var pendingRemoveEntry by remember { mutableStateOf<ContinueEntry?>(null) }

    val entries = remember(animeHistory, mangaHistory, novelHistory) {
        val out = ArrayList<ContinueEntry>()
        animeHistory.forEach { h ->
            val ep = h.lastEpisode
            val pos = h.positionMs.asLong()
            val dur = h.durationMs.asLong()
            val left = ((dur - pos) / 60_000L).coerceAtLeast(1L)
            out += ContinueEntry(
                key = "a_${h.animeId}",
                kind = ContinueKind.ANIME,
                title = h.title,
                subtitle = "EP $ep" + if (dur > 0L) " · ${left}m left" else "",
                progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                image = { firstNonBlank(stillFor(h.animeId, ep), h.banner, h.cover) },
                onOpen = { onPlayAnime(h.animeId, ep) },
                onRemove = {
                    pendingRemoveEntry = ContinueEntry(
                        key = "a_${h.animeId}",
                        kind = ContinueKind.ANIME,
                        title = h.title,
                        subtitle = "EP $ep",
                        progress = 0f,
                        image = { "" },
                        onOpen = {},
                        onRemove = { onRemoveAnime(h.animeId) }
                    )
                },
                loadStill = { onLoadEpisodeStill(h.animeId, ep) }
            )
        }
        mangaHistory.forEach { m ->
            val total = m.pageCount
            out += ContinueEntry(
                key = "m_${m.mangaId}",
                kind = ContinueKind.MANGA,
                title = m.title,
                subtitle = "Ch ${m.chapterNumber}" + if (total > 0) " · p${m.pageIndex + 1}/$total" else "",
                progress = if (total > 0) ((m.pageIndex + 1).toFloat() / total).coerceIn(0f, 1f) else 0f,
                image = { m.poster },
                onOpen = { onReadManga(m.mangaId, m.chapterId) },
                onRemove = {
                    pendingRemoveEntry = ContinueEntry(
                        key = "m_${m.mangaId}",
                        kind = ContinueKind.MANGA,
                        title = m.title,
                        subtitle = "",
                        progress = 0f,
                        image = { "" },
                        onOpen = {},
                        onRemove = { onRemoveManga(m.mangaId) }
                    )
                }
            )
        }
        novelHistory.forEach { n ->
            val chapter = (n.lastChapterTitle as String?)?.takeIf { it.isNotBlank() } ?: "Continue reading"
            out += ContinueEntry(
                key = "n_${n.slug}",
                kind = ContinueKind.NOVEL,
                title = n.title,
                subtitle = chapter,
                progress = 0f,
                image = { n.cover },
                onOpen = { onReadNovel(n.slug, n.lastChapterSlug ?: "") },
                onRemove = {
                    pendingRemoveEntry = ContinueEntry(
                        key = "n_${n.slug}",
                        kind = ContinueKind.NOVEL,
                        title = n.title,
                        subtitle = "",
                        progress = 0f,
                        image = { "" },
                        onOpen = {},
                        onRemove = { onRemoveNovel(n.slug) }
                    )
                }
            )
        }
        out.take(20)
    }
    if (entries.isEmpty()) return

    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title, p, subtitle, trailingContent = trailingContent)
        val st = rememberLazyListState()
        LazyRow(
            state = st,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(entries, key = { _, e -> e.key }) { i, e -> ContinueTile(e, p, Modifier.rowTilt(st, i)) }
        }
    }

    pendingRemoveEntry?.let { entry ->
        val (dialogTitle, dialogMsg) = when (entry.kind) {
            ContinueKind.ANIME -> "Remove from History?" to "Remove \"${entry.title}\" from continue watching?"
            ContinueKind.MANGA -> "Remove Reading History?" to "Remove \"${entry.title}\" from manga reading history?"
            ContinueKind.NOVEL -> "Remove Reading History?" to "Remove \"${entry.title}\" from novel reading history?"
            ContinueKind.MOVIE -> "Remove from History?" to "Remove \"${entry.title}\" from continue watching?"
        }
        com.nyyrox.aniverse.ui.components.RemoveConfirmDialog(
            title = dialogTitle,
            message = dialogMsg,
            confirmText = "Remove",
            cancelText = "Cancel",
            onConfirm = {
                val key = entry.key
                if (key.startsWith("a_")) {
                    key.removePrefix("a_").toIntOrNull()?.let(onRemoveAnime)
                } else if (key.startsWith("m_")) {
                    onRemoveManga(key.removePrefix("m_"))
                } else if (key.startsWith("n_")) {
                    onRemoveNovel(key.removePrefix("n_"))
                }
            },
            onDismiss = { pendingRemoveEntry = null }
        )
    }
}

@Composable
internal fun ContinueTile(e: ContinueEntry, p: HomePalette, modifier: Modifier = Modifier) {
    LaunchedEffect(e.key) { e.loadStill?.invoke() }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .width(280.dp)
            .aspectRatio(16f / 10f)
            .pressable(e.onOpen)
            .clip(shape)
            .shimmer(p)
            .border(1.dp, p.glassBorder, shape)
    ) {
        AsyncImage(
            model = e.image(), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            alignment = if (e.kind == ContinueKind.ANIME) Alignment.Center else Alignment.TopCenter
        )
        // Text always sits on artwork, so it stays white on a dark fade in both themes.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color(0x40000000), 0.35f to Color.Transparent, 1f to Color(0xF2000000))
            )
        )
        Box(
            Modifier.align(Alignment.TopEnd).size(44.dp).tap(e.onRemove),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(Color(0x80000000)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Close, "Remove", tint = Color.White, modifier = Modifier.size(15.dp)) }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${e.kind.label} \u00b7 ${e.subtitle}", color = Color(0xB3FFFFFF), fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(22.dp)) }
            }
            if (e.progress > 0f) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x40FFFFFF))) {
                    Box(Modifier.fillMaxWidth(e.progress).height(4.dp).clip(CircleShape).background(Color.White))
                }
            }
        }
    }
}

// ── Random episode breaks between shelves ────────────────────────────────────

private fun LazyListScope.episodeBreak(
    slot: String,
    pool: List<Anime>,
    order: Int,
    vm: MainViewModel,
    p: HomePalette,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit
) {
    val anime = pool.getOrNull(order) ?: return
    item(key = "ep_break_${slot}_${anime.id}") {
        val epNum = remember(anime.id, anime.episodes, anime.isMovie) { pickEpisode(anime) }
        val titles = listOf("Jump Into an Episode", "Pick Up Here", "Top Episode Right Now", "Don't Miss This")
        val artwork = vm.tmdbArtworks[anime.id]
        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            SectionTitle(titles[order % titles.size], p)
            Spacer(Modifier.height(8.dp))
            YouTubeStyleEpisodeCard(
                anime = anime,
                episodeNumber = epNum,
                badgeText = "TOP EPISODE",
                episodeStill = vm.tmdbEpisodeStills["${anime.id}_$epNum"],
                logoUrl = artwork?.logoUrl,
                tmdbTitle = artwork?.title,
                onLoadStill = { vm.loadTmdbEpisodeStill(anime, epNum) },
                onLoadArtwork = { vm.loadTmdbArtwork(anime) },
                onAnimeClick = onAnimeClick,
                onPlayClick = onPlayClick
            )
        }
    }
}

// ── Loading skeleton ─────────────────────────────────────────────────────────

@Composable
internal fun HomeSkeleton(p: HomePalette, embedded: Boolean = false) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (embedded) Spacer(Modifier.height(12.dp))
                else Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars).height(88.dp))
                Box(Modifier.width(HeroCardW).height(HeroCardH).clip(RoundedCornerShape(25.dp)).shimmer(p))
            }
        }
        repeat(3) {
            item {
                Column {
                    Box(Modifier.padding(start = 18.dp).width(140.dp).height(18.dp).clip(RoundedCornerShape(6.dp)).shimmer(p))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.padding(start = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(3) { Box(Modifier.width(124.dp).height(184.dp).clip(RoundedCornerShape(14.dp)).shimmer(p)) }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  HomeScreen
// ═════════════════════════════════════════════════════════════════════════════

/** Anime tab. Rendered below the category pills, so it adds no status-bar / top-bar clearance of its own. */
@Composable
fun AnimeHomeContent(
    vm: MainViewModel,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit,
    onMangaClick: (String, String?, String?) -> Unit = { id, title, poster -> vm.openMangaDetail(id, title, poster) },
    onMangaReadClick: (mangaId: String, chapterId: String) -> Unit = { _, _ -> },
    onNovelClick: (String, String?, String?) -> Unit = { slug, title, poster -> vm.openNovelDetail(slug, title, poster) },
    onNovelReadClick: (novelSlug: String, chapterSlug: String) -> Unit = { _, _ -> },
    onDownloadsClick: () -> Unit = {},
    onOpenHub: () -> Unit = {},
    onOpenMoments: () -> Unit = {},
    onOpenHubPost: (Long) -> Unit = {}
) {
    val isOnline = com.nyyrox.aniverse.util.rememberIsNetworkConnected()

    LaunchedEffect(isOnline) {
        if (isOnline && (vm.trending.isEmpty() || vm.homeError != null)) {
            vm.loadHome()
        }
    }

    val p = rememberHomePalette()

    Box(Modifier.fillMaxSize().background(p.pageBrush)) {
        if (vm.homeLoading && vm.trending.isEmpty()) {
            Box(Modifier.fillMaxSize().background(com.nyyrox.aniverse.ui.theme.MochyTokens.Page)) {
                com.nyyrox.aniverse.ui.theme.MochyHomeSkeleton(Modifier.padding(top = 12.dp))
            }
            return@Box
        }

        if (!isOnline || (vm.trending.isEmpty() && vm.popular.isEmpty() && (vm.homeError != null || !vm.homeLoading))) {
            OfflineHomeScreenContent(
                vm = vm,
                onAnimeClick = onAnimeClick,
                onPlayClick = onPlayClick,
                onMangaClick = onMangaClick,
                onMangaReadClick = onMangaReadClick,
                onNovelClick = onNovelClick,
                onNovelReadClick = onNovelReadClick,
                onDownloadsClick = onDownloadsClick,
                embedded = true
            )
            return@Box
        }

        val lazyListState = vm.homeLazyListState
        val candidates = remember(vm.trending, vm.popular) {
            (vm.trending + vm.popular).distinctBy { it.id }.take(25)
        }
        LaunchedEffect(candidates) {
            candidates.forEach { vm.loadTmdbArtwork(it) }
        }
        val heroShows = remember(candidates, vm.tmdbArtworks) {
            val withPng = candidates.filter { anime ->
                val art = vm.tmdbArtworks[anime.id]
                val logo = art?.logoUrl
                !logo.isNullOrBlank() && (logo.endsWith(".png", ignoreCase = true) || logo.contains("/t/p/"))
            }
            if (withPng.isNotEmpty()) withPng else candidates.filter { vm.tmdbArtworks[it.id]?.logoUrl?.isNotBlank() == true }.ifEmpty { candidates.take(8) }
        }

            if (p.glassOn) {
            GlassBackdropHost(
                background = { HomeBackdrop(p) }
            ) {
                HomeFeed(
                    vm, p, heroShows, lazyListState,
                    onAnimeClick, onPlayClick, onOpenHub, onOpenMoments, onOpenHubPost
                )
            }
        } else {
            HomeBackdrop(p)
            HomeFeed(
                vm, p, heroShows, lazyListState,
                onAnimeClick, onPlayClick, onOpenHub, onOpenMoments, onOpenHubPost
            )
        }
    }
}

@Composable
private fun HomeFeed(
    vm: MainViewModel,
    p: HomePalette,
    heroShows: List<Anime>,
    lazyListState: LazyListState,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit,
    onOpenHub: () -> Unit = {},
    onOpenMoments: () -> Unit = {},
    onOpenHubPost: (Long) -> Unit = {}
) {
    val exploreList = vm.homeExplore.ifEmpty { vm.popular }
    val trendingTopEpisodes = remember(vm.trending, vm.popular) { (vm.trending.ifEmpty { vm.popular }).take(2) }
    var openedHubPost by remember { mutableStateOf<com.nyyrox.aniverse.data.community.HubPost?>(null) }

    val genreShelves = remember(
        vm.actionAnime, vm.fantasyAnime, vm.topRated, vm.scifiAnime,
        vm.romanceAnime, vm.newReleases, vm.upcomingAnime, vm.popular, vm.extraGenreAnime
    ) {
        val extra = vm.extraGenreAnime
        listOfNotNull(
            if (vm.actionAnime.isNotEmpty()) ("Action & Adrenaline" to vm.actionAnime) else null,
            if (vm.fantasyAnime.isNotEmpty()) ("Fantasy & Magic" to vm.fantasyAnime) else null,
            if (vm.topRated.isNotEmpty()) ("Masterpieces & Critically Acclaimed" to vm.topRated) else null,
            if (vm.scifiAnime.isNotEmpty()) ("Sci-Fi & Cyberpunk" to vm.scifiAnime) else null,
            if (vm.romanceAnime.isNotEmpty()) ("Romance & Drama" to vm.romanceAnime) else null,
            extra["Adventure"]?.takeIf { it.isNotEmpty() }?.let { "Adventure & Quests" to it },
            extra["Comedy"]?.takeIf { it.isNotEmpty() }?.let { "Comedy & Laughs" to it },
            extra["Drama"]?.takeIf { it.isNotEmpty() }?.let { "Drama & Emotion" to it },
            extra["Mystery"]?.takeIf { it.isNotEmpty() }?.let { "Mystery & Detective" to it },
            extra["Psychological"]?.takeIf { it.isNotEmpty() }?.let { "Psychological & Mind Games" to it },
            extra["Slice of Life"]?.takeIf { it.isNotEmpty() }?.let { "Slice of Life & Cozy" to it },
            extra["Supernatural"]?.takeIf { it.isNotEmpty() }?.let { "Supernatural & Occult" to it },
            extra["Sports"]?.takeIf { it.isNotEmpty() }?.let { "Sports & Rivalry" to it },
            extra["Horror"]?.takeIf { it.isNotEmpty() }?.let { "Horror & Dark" to it },
            extra["Thriller"]?.takeIf { it.isNotEmpty() }?.let { "Thriller & Suspense" to it },
            extra["Music"]?.takeIf { it.isNotEmpty() }?.let { "Music & Performance" to it },
            extra["Mecha"]?.takeIf { it.isNotEmpty() }?.let { "Mecha & Robots" to it },
            if (vm.newReleases.isNotEmpty()) ("Fresh Broadcast Hits" to vm.newReleases) else null,
            if (vm.upcomingAnime.isNotEmpty()) ("Highly Anticipated" to vm.upcomingAnime) else null,
            if (vm.popular.isNotEmpty()) ("Fan Favorite Hits" to vm.popular) else null
        ).shuffled()
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = lazyListState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !vm.homeExploreLoading && vm.homeExploreHasMore) {
            vm.loadMoreHomeExplore()
        }
    }

    val breakRnd = remember { kotlin.random.Random(System.nanoTime()) }
    val breakSlots = remember {
        listOf("top_rated", "fantasy", "new", "upcoming", "scifi", "romance").shuffled(breakRnd).take(3).toSet()
    }
    val breakPool = remember(vm.trending, vm.popular, vm.topRated, vm.actionAnime) {
        val used = setOfNotNull(
            (vm.popular.getOrNull(1) ?: vm.trending.getOrNull(2))?.id,
            vm.actionAnime.firstOrNull()?.id,
            (vm.scifiAnime.firstOrNull() ?: vm.fantasyAnime.firstOrNull())?.id
        )
        (vm.trending + vm.popular + vm.topRated + vm.actionAnime)
            .distinctBy { it.id }
            .filter { it.id !in used }
            .shuffled(breakRnd)
    }

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (heroShows.isNotEmpty()) {
            item(key = "home_hero_banner") {
                HomeHero(
                    shows = heroShows, vm = vm, p = p,
                    listScrolling = lazyListState.isScrollInProgress,
                    onAnimeClick = onAnimeClick,
                    onPlayClick = onPlayClick
                )
            }
        }

        if (vm.homeError != null && vm.trending.isNotEmpty()) {
            item(key = "home_error_note") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp)
                        .homeGlass(p, 14.dp)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        vm.homeError ?: "", fontSize = 12.sp, color = p.textSub,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (vm.history.isNotEmpty()) {
            item(key = "home_continue_watching") {
                ContinueRow(
                    animeHistory = vm.history, mangaHistory = emptyList(), novelHistory = emptyList(),
                    p = p,
                    stillFor = { id, ep -> vm.tmdbEpisodeStills["${id}_$ep"] },
                    onLoadEpisodeStill = { id, ep -> vm.loadHistoryEpisodeStill(id, ep) },
                    onPlayAnime = onPlayClick, onReadManga = { _, _ -> }, onReadNovel = { _, _ -> },
                    onRemoveAnime = { vm.removeHistory(it) },
                    onRemoveManga = { }, onRemoveNovel = { },
                    trailingContent = { ContinueWatchingSyncActions(vm, p) }
                )
            }
        }

        if (vm.trending.isNotEmpty()) {
            item(key = "home_top_10") {
                Column {
                    SectionTitle("Top 10 Today", p)
                    Top10Row(vm.trending, p, onAnimeClick)
                }
            }
        }

        item(key = "home_community_buzz") {
            com.nyyrox.aniverse.ui.components.TopCommentsHomeRow(
                onOpenAnime = onAnimeClick,
                onOpenMovie = { id, type -> vm.openMovieDetail(id, type) },
                onOpenUserProfile = { uidOrHandle -> vm.openPublicProfile(uidOrHandle) },
                onOpenHubPost = onOpenHubPost
            )
        }

        item(key = "home_top_hub_posts") {
            TopHubPostsHomeRow(
                vm = vm,
                onOpenPost = { post -> openedHubPost = post },
                onOpenUserProfile = { uidOrHandle -> vm.openPublicProfile(uidOrHandle) },
                onSeeAll = onOpenHub
            )
        }

        item(key = "home_moments_promo") {
            ZenkaiMomentsHomeCard(p = p, onExploreMoments = onOpenMoments)
        }

        if (trendingTopEpisodes.isNotEmpty()) {
            item(key = "home_trending_episodes_header") { SectionTitle("Trending Top Watched", p) }
            itemsIndexed(trendingTopEpisodes, key = { idx, a -> "trending_ep_${a.id}_$idx" }) { idx, anime ->
                val artwork = vm.tmdbArtworks[anime.id]
                YouTubeStyleEpisodeCard(
                    anime = anime, episodeNumber = 1,
                    badgeText = if (idx == 0) "MUST WATCH" else "TRENDING NOW",
                    episodeStill = vm.tmdbEpisodeStills["${anime.id}_1"],
                    logoUrl = artwork?.logoUrl, tmdbTitle = artwork?.title,
                    onLoadStill = { vm.loadTmdbEpisodeStill(anime, 1) },
                    onLoadArtwork = { vm.loadTmdbArtwork(anime) },
                    onAnimeClick = onAnimeClick, onPlayClick = onPlayClick
                )
            }
        }

        fun LazyListScope.shelf(key: String, title: String, list: List<Anime>) {
            if (list.isEmpty()) return
            item(key = key) {
                Column {
                    SectionTitle(title, p)
                    AnimeRow(list, p, onAnimeClick)
                }
            }
        }

        fun LazyListScope.spotlight(key: String, title: String, badge: String, anime: Anime?) {
            if (anime == null) return
            item(key = key) {
                val artwork = vm.tmdbArtworks[anime.id]
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    SectionTitle(title, p)
                    Spacer(Modifier.height(8.dp))
                    YouTubeStyleEpisodeCard(
                        anime = anime, episodeNumber = 1, badgeText = badge,
                        episodeStill = vm.tmdbEpisodeStills["${anime.id}_1"],
                        logoUrl = artwork?.logoUrl, tmdbTitle = artwork?.title,
                        onLoadStill = { vm.loadTmdbEpisodeStill(anime, 1) },
                        onLoadArtwork = { vm.loadTmdbArtwork(anime) },
                        onAnimeClick = onAnimeClick, onPlayClick = onPlayClick
                    )
                }
            }
        }

        shelf("home_popular_series", "Popular Anime", vm.popular)

        val spotlight1 = vm.popular.getOrNull(1) ?: vm.trending.getOrNull(2)
        spotlight("spotlight_popular_${spotlight1?.id}", "Must Watch Spotlight", "MUST WATCH", spotlight1)

        shelf("home_top_rated", "Critically Acclaimed", vm.topRated)
        if ("top_rated" in breakSlots) episodeBreak("top_rated", breakPool, 0, vm, p, onAnimeClick, onPlayClick)

        shelf("home_action_anime", "Action & High Adrenaline", vm.actionAnime)

        val actionSpotlight = vm.actionAnime.firstOrNull()
        if (actionSpotlight != null && actionSpotlight.id != spotlight1?.id) {
            spotlight("spotlight_action_${actionSpotlight.id}", "Action Spotlight", "MUST WATCH • ACTION", actionSpotlight)
        }

        shelf("home_fantasy_anime", "Fantasy & Magic", vm.fantasyAnime)
        if ("fantasy" in breakSlots) episodeBreak("fantasy", breakPool, 1, vm, p, onAnimeClick, onPlayClick)

        shelf("home_new_releases", "New Releases", vm.newReleases)
        if ("new" in breakSlots) episodeBreak("new", breakPool, 2, vm, p, onAnimeClick, onPlayClick)

        shelf("home_upcoming_anime", "Upcoming Shows", vm.upcomingAnime)
        if ("upcoming" in breakSlots) episodeBreak("upcoming", breakPool, 3, vm, p, onAnimeClick, onPlayClick)

        shelf("home_scifi_anime", "Sci-Fi & Cyberpunk", vm.scifiAnime)
        if ("scifi" in breakSlots) episodeBreak("scifi", breakPool, 4, vm, p, onAnimeClick, onPlayClick)

        shelf("home_romance_anime", "Romance & Drama", vm.romanceAnime)
        if ("romance" in breakSlots) episodeBreak("romance", breakPool, 5, vm, p, onAnimeClick, onPlayClick)

        shelf("home_adventure_anime", "Adventure & Quests", vm.extraGenreAnime["Adventure"].orEmpty())
        shelf("home_comedy_anime", "Comedy & Laughs", vm.extraGenreAnime["Comedy"].orEmpty())
        shelf("home_mystery_anime", "Mystery & Detective", vm.extraGenreAnime["Mystery"].orEmpty())
        shelf("home_supernatural_anime", "Supernatural & Occult", vm.extraGenreAnime["Supernatural"].orEmpty())
        shelf("home_sports_anime", "Sports & Rivalry", vm.extraGenreAnime["Sports"].orEmpty())
        shelf("home_slice_of_life_anime", "Slice of Life & Cozy", vm.extraGenreAnime["Slice of Life"].orEmpty())

        val featureSpotlight = vm.scifiAnime.firstOrNull() ?: vm.fantasyAnime.firstOrNull()
        if (featureSpotlight != null && featureSpotlight.id != spotlight1?.id && featureSpotlight.id != actionSpotlight?.id) {
            spotlight("spotlight_feature_${featureSpotlight.id}", "Featured Spotlight", "MUST WATCH", featureSpotlight)
        }

        if (exploreList.isNotEmpty()) {
            item(key = "home_explore_header") {
                Column(Modifier.padding(top = 10.dp)) { SectionTitle("Top Episodes & Discover", p) }
            }

            itemsIndexed(exploreList, key = { idx, anime -> "explore_yt_feed_${anime.id}_$idx" }) { index, anime ->
                val epNum = remember(anime.id, anime.episodes, anime.isMovie) { pickEpisode(anime) }
                val badge = remember(index) {
                    when (index % 5) {
                        0 -> "MUST WATCH"
                        1 -> "TOP EPISODE"
                        2 -> "TOP WATCHED"
                        3 -> "TRENDING NOW"
                        else -> "POPULAR PICK"
                    }
                }
                val artwork = vm.tmdbArtworks[anime.id]
                Column {
                    YouTubeStyleEpisodeCard(
                        anime = anime, episodeNumber = epNum, badgeText = badge,
                        episodeStill = vm.tmdbEpisodeStills["${anime.id}_$epNum"],
                        logoUrl = artwork?.logoUrl, tmdbTitle = artwork?.title,
                        onLoadStill = { vm.loadTmdbEpisodeStill(anime, epNum) },
                        onLoadArtwork = { vm.loadTmdbArtwork(anime) },
                        onAnimeClick = onAnimeClick, onPlayClick = onPlayClick
                    )
                    if (genreShelves.isNotEmpty() && index % 2 == 1) {
                        val (genreTitle, genreList) = genreShelves[(index / 2) % genreShelves.size]
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            SectionTitle(genreTitle, p)
                            AnimeRow(genreList, p, onAnimeClick)
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }

            if (vm.homeExploreLoading) {
                item(key = "home_explore_spinner") {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = p.accentA, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }

    openedHubPost?.let { post ->
        HubPostFullscreenDialog(
            initialPost = post,
            vm = vm,
            onDismiss = { openedHubPost = null },
            onOpenUserProfile = { uid ->
                openedHubPost = null
                vm.openPublicProfile(uid)
            }
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Offline home
// ═════════════════════════════════════════════════════════════════════════════

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}

private val OfflineMargin = 18.dp

/** Offline home: plain status block, then the downloaded shelves. Clears the floating top bar and nav bar. */
@Composable
fun OfflineHomeScreenContent(
    vm: MainViewModel,
    onAnimeClick: (Int) -> Unit,
    onPlayClick: (animeId: Int, episode: Int) -> Unit,
    onMangaClick: (String, String?, String?) -> Unit,
    onMangaReadClick: (mangaId: String, chapterId: String) -> Unit,
    onNovelClick: (String, String?, String?) -> Unit,
    onNovelReadClick: (novelSlug: String, chapterSlug: String) -> Unit,
    onDownloadsClick: () -> Unit,
    embedded: Boolean = false
) {
    val p = rememberHomePalette()
    val downloadedAnime by vm.downloadManager.downloadedAnime.collectAsState()
    val downloadedManga by vm.downloadManager.downloadedManga.collectAsState()
    val downloadedNovels by vm.downloadManager.downloadedNovels.collectAsState()

    val animeBytes = remember(downloadedAnime) { downloadedAnime.sumOf { it.totalSizeBytes } }
    val mangaBytes = remember(downloadedManga) { downloadedManga.sumOf { it.totalSizeBytes } }
    val novelBytes = remember(downloadedNovels) { downloadedNovels.sumOf { it.totalSizeBytes } }
    val totalDownloadsCount = downloadedAnime.size + downloadedManga.size + downloadedNovels.size
    val totalDownloadedBytes = animeBytes + mangaBytes + novelBytes
    val hasAnyHistory = vm.history.isNotEmpty() || vm.mangaHistory.isNotEmpty() || vm.novelHistoryList.isNotEmpty()

    val content: @Composable () -> Unit = {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item(key = "offline_top_spacer") {
                if (embedded) Spacer(Modifier.height(4.dp))
                else Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars).height(56.dp))
            }

            item(key = "offline_status") {
                Column(Modifier.fillMaxWidth().padding(horizontal = OfflineMargin)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ZenkaCharacterPortrait(
                            expression = ZenkaExpression.NO_INTERNET,
                            accentColor = Color(0xFFF43F5E),
                            size = 108.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = Color(0xFFF43F5E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("OFFLINE MODE", color = Color(0xFFF43F5E), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("No Internet Connection", color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (totalDownloadsCount > 0) {
                            "Your data or Wi-Fi is currently off. Let's move to your Downloads to watch your saved anime offline!"
                        } else {
                            "Your data or Wi-Fi is currently off. Connect to Wi-Fi or mobile data to explore trending shows, or browse your downloaded library."
                        },
                        color = p.textSub, fontSize = 14.sp, lineHeight = 21.sp
                    )

                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradientPill("Let's Move to Downloads", Icons.Default.Download, p, onDownloadsClick)
                        GlassPill("Retry", Icons.Default.Refresh, p, { vm.loadHome() })
                    }

                    if (totalDownloadsCount > 0) {
                        Spacer(Modifier.height(24.dp))
                        Row(Modifier.fillMaxWidth()) {
                            OfflineStat(downloadedAnime.size.toString(), "Anime", p)
                            OfflineStat(downloadedManga.size.toString(), "Manga", p)
                            OfflineStat(downloadedNovels.size.toString(), "Novels", p)
                        }
                        if (totalDownloadedBytes > 0L) {
                            Spacer(Modifier.height(16.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Storage used", color = p.textMuted, fontSize = 12.5.sp)
                                Text(formatBytes(totalDownloadedBytes), color = p.text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(p.skeleton),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (animeBytes > 0L) Box(Modifier.weight(animeBytes.toFloat()).fillMaxHeight().background(p.text))
                                if (mangaBytes > 0L) Box(Modifier.weight(mangaBytes.toFloat()).fillMaxHeight().background(p.text.copy(alpha = 0.6f)))
                                if (novelBytes > 0L) Box(Modifier.weight(novelBytes.toFloat()).fillMaxHeight().background(p.text.copy(alpha = 0.3f)))
                            }
                        }
                    }
                }
            }

            if (hasAnyHistory) {
                item(key = "offline_continue_watching") {
                    ContinueRow(
                        animeHistory = vm.history, mangaHistory = vm.mangaHistory, novelHistory = vm.novelHistoryList,
                        p = p,
                        stillFor = { id, ep -> vm.tmdbEpisodeStills["${id}_$ep"] },
                        onLoadEpisodeStill = { id, ep -> vm.loadHistoryEpisodeStill(id, ep) },
                        onPlayAnime = onPlayClick, onReadManga = onMangaReadClick, onReadNovel = onNovelReadClick,
                        onRemoveAnime = { vm.removeHistory(it) },
                        onRemoveManga = { vm.removeMangaHistory(it) },
                        onRemoveNovel = { vm.removeNovelHistory(it) },
                        trailingContent = { ContinueWatchingSyncActions(vm, p) }
                    )
                }
            }

            if (downloadedAnime.isNotEmpty()) {
                item(key = "offline_downloaded_anime") {
                    Column {
                        SectionTitle("Downloaded Anime", p, "${downloadedAnime.size} title(s) • ${formatBytes(animeBytes)}", onDownloadsClick)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OfflineMargin, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(downloadedAnime, key = { "offline_anime_${it.animeId}" }) { anime ->
                                OfflineTile(
                                    title = anime.title, coverUrl = anime.cover,
                                    countBadge = "${anime.episodesCount} EPS", sizeBytes = anime.totalSizeBytes, p = p,
                                    onClick = { onAnimeClick(anime.animeId) },
                                    onPlay = { onPlayClick(anime.animeId, 1) }
                                )
                            }
                        }
                    }
                }
            }

            if (downloadedManga.isNotEmpty()) {
                item(key = "offline_downloaded_manga") {
                    Column {
                        SectionTitle("Downloaded Manga", p, "${downloadedManga.size} series • ${formatBytes(mangaBytes)}", onDownloadsClick)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OfflineMargin, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(downloadedManga, key = { "offline_manga_${it.mangaId}" }) { manga ->
                                OfflineTile(
                                    title = manga.title, coverUrl = manga.poster,
                                    countBadge = "${manga.chaptersCount} CH", sizeBytes = manga.totalSizeBytes, p = p,
                                    onClick = { onMangaClick(manga.mangaId, manga.title, manga.poster) }
                                )
                            }
                        }
                    }
                }
            }

            if (downloadedNovels.isNotEmpty()) {
                item(key = "offline_downloaded_novels") {
                    Column {
                        SectionTitle("Downloaded Novels", p, "${downloadedNovels.size} light novel(s) • ${formatBytes(novelBytes)}", onDownloadsClick)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OfflineMargin, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(downloadedNovels, key = { "offline_novel_${it.novelSlug}" }) { novel ->
                                OfflineTile(
                                    title = novel.title, coverUrl = novel.cover,
                                    countBadge = "${novel.chaptersCount} CH", sizeBytes = novel.totalSizeBytes, p = p,
                                    onClick = { onNovelClick(novel.novelSlug, novel.title, novel.cover) }
                                )
                            }
                        }
                    }
                }
            }

            if (totalDownloadsCount == 0 && !hasAnyHistory) {
                item(key = "offline_empty_state") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = OfflineMargin * 2),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Storage, null, tint = p.textMuted, modifier = Modifier.size(32.dp))
                        Text("No downloads yet", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text, textAlign = TextAlign.Center)
                        Text(
                            "Download anime episodes, manga chapters, and novel chapters while connected so you can enjoy them anywhere without internet.",
                            fontSize = 13.sp, color = p.textSub, textAlign = TextAlign.Center, lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        GradientPill("Open Downloads Hub", null, p, onDownloadsClick)
                    }
                }
            }
        }
    }

    if (p.glassOn) {
        GlassBackdropHost(background = { HomeBackdrop(p) }) { content() }
    } else {
        Box(Modifier.fillMaxSize()) {
            HomeBackdrop(p)
            content()
        }
    }
}

@Composable
private fun RowScope.OfflineStat(value: String, label: String, p: HomePalette) {
    Column(Modifier.weight(1f)) {
        Text(value, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(label, color = p.textMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun OfflineTile(
    title: String,
    coverUrl: String?,
    countBadge: String,
    sizeBytes: Long,
    p: HomePalette,
    onClick: () -> Unit,
    onPlay: (() -> Unit)? = null
) {
    Column(Modifier.width(130.dp).pressable(onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).shimmer(p)) {
            SubcomposeAsyncImage(
                model = coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                error = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Movie, null, tint = p.textMuted, modifier = Modifier.size(32.dp))
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (onPlay != null) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(48.dp).tap(onPlay),
                    contentAlignment = Alignment.Center
                ) { GlyphIcon(Icons.Default.PlayArrow, "Play", 30.dp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            listOfNotNull(countBadge, if (sizeBytes > 0L) formatBytes(sizeBytes) else null).joinToString(" · "),
            color = p.textMuted, fontSize = 11.5.sp, maxLines = 1
        )
    }
}

@Composable
internal fun ZenkaiMomentsHomeCard(
    p: HomePalette,
    onExploreMoments: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onExploreMoments)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Movie,
            contentDescription = "Moments",
            tint = Color(0xFFF43F5E),
            modifier = Modifier.size(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Zenkai Moments",
                color = p.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Share your favorite anime clips & explore community moments",
                color = p.textMuted,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Explore",
                color = Color.Black,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
