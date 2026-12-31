package com.nyyrox.aniverse.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Exact design tokens adapted from Mochy Music (dark-only, monochrome chrome).
 * Use these tokens across Home, Hub, Community, Ranks, Browse, Details, Music, and Player.
 */
object MochyTokens {
    // ── Colors ───────────────────────────────────────────────────────────────
    val Page = Color(0xFF000000)
    val GroupCard = Color(0xFF141416)
    val FieldFocused = Color(0xFF1E1E21)
    val Tile = Color(0xFF121214)
    val RaisedTile = Color(0xFF1C1C1F)
    val Divider = Color(0xFF232326)
    val Text = Color(0xFFFFFFFF)
    val Text92 = Color(0xEBFFFFFF)
    val Text69 = Color(0xB0FFFFFF)
    val Text55 = Color(0x8CFFFFFF)
    val Text50 = Color(0x80FFFFFF)
    val Secondary = Color(0xFF9A9AA0)
    val Placeholder = Color(0xFF77777D)
    val GlassBase = Color(0xFF131313)
    val GlassEdge = Color(0x0DFFFFFF)      // white 5%
    val ActiveHighlight = Color(0x1AFFFFFF) // white 10%
    val PressHighlight = Color(0x1FFFFFFF)  // white 12%

    // ── Shapes ───────────────────────────────────────────────────────────────
    val MediaCardRadius = 25.dp
    val GroupCardRadius = 28.dp
    val SettingsCardRadius = 20.dp
    val RowRadius = 14.dp
    val HighlightedTrackRowRadius = 22.dp

    val MediaCardShape: Shape = RoundedCornerShape(MediaCardRadius)
    val GroupCardShape: Shape = RoundedCornerShape(GroupCardRadius)
    val SettingsCardShape: Shape = RoundedCornerShape(SettingsCardRadius)
    val RowShape: Shape = RoundedCornerShape(RowRadius)
    val HighlightedTrackRowShape: Shape = RoundedCornerShape(HighlightedTrackRowRadius)
    val PillShape: Shape = CircleShape

    // ── Spacing & Heights ────────────────────────────────────────────────────
    val Gutter = 18.dp          // mobile edge gutter (36px @ 2x)
    val CardGap = 15.dp
    val SectionGap = 28.dp
    val ListRowHeight = 64.dp
    val CompactRowHeight = 54.dp
    val ThumbnailSize = 48.dp
    val NavHeight = 64.dp
    val SearchHeight = 52.dp
    val ChipHeight = 42.dp
    val MinTouchTarget = 44.dp
}

/**
 * Press interaction: shrinks smoothly to ~0.96f and springs back with slight overshoot.
 */
fun Modifier.mochyPress(
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "mochyPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Section label (16/19, 700, -0.06em, white 69%) sitting 6dp above its content,
 * with an 18dp chevron (white 55%) when tappable.
 */
@Composable
fun MochySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.mochyPress(0.98f, onClick) else Modifier)
            .padding(horizontal = MochyTokens.Gutter)
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = MochyTokens.Text69,
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.96).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MochyTokens.Text55,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Smooth dark skeleton shimmer matching Mochy surface tokens (#141416 -> #1C1C1F).
 */
@Composable
fun rememberMochyShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "mochyShimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mochyShimmerX"
    )
    return Brush.linearGradient(
        colors = listOf(
            MochyTokens.Tile,
            MochyTokens.RaisedTile,
            MochyTokens.Tile
        ),
        start = Offset(translate - 320f, 0f),
        end = Offset(translate, 220f)
    )
}

@Composable
fun MochySkeletonBox(
    modifier: Modifier,
    shape: Shape = MochyTokens.MediaCardShape
) {
    val brush = rememberMochyShimmerBrush()
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun MochyHomeSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberMochyShimmerBrush()
    val innerChip = Color.White.copy(alpha = 0.08f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MochyTokens.Page)
            .padding(horizontal = MochyTokens.Gutter)
    ) {
        // Hero card skeleton matching the new editorial hero layout
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(390.dp)
                .clip(MochyTokens.GroupCardShape)
                .background(brush)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.width(96.dp).height(20.dp).clip(CircleShape).background(innerChip))
                Box(Modifier.width(210.dp).height(26.dp).clip(RoundedCornerShape(8.dp)).background(innerChip))
                Box(Modifier.width(240.dp).height(12.dp).clip(CircleShape).background(innerChip))
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(124.dp).height(40.dp).clip(CircleShape).background(innerChip))
                    Box(Modifier.size(40.dp).clip(CircleShape).background(innerChip))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(18.dp).height(5.dp).clip(CircleShape).background(brush))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(5.dp).clip(CircleShape).background(brush))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(5.dp).clip(CircleShape).background(brush))
        }
        Spacer(Modifier.height(MochyTokens.SectionGap))
        // Continue Watching wide strip skeleton
        Box(Modifier.width(156.dp).height(16.dp).clip(CircleShape).background(brush))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(MochyTokens.CardGap)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(124.dp)
                        .clip(MochyTokens.MediaCardShape)
                        .background(brush)
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(CircleShape).background(innerChip))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(innerChip))
                    }
                }
            }
        }
        Spacer(Modifier.height(MochyTokens.SectionGap))
        // Trending / Shelf section skeleton
        Box(Modifier.width(136.dp).height(16.dp).clip(CircleShape).background(brush))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(MochyTokens.CardGap)) {
            repeat(3) {
                Column(modifier = Modifier.width(124.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(MochyTokens.MediaCardShape)
                            .background(brush)
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.82f).height(12.dp).clip(CircleShape).background(brush))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth(0.52f).height(10.dp).clip(CircleShape).background(brush))
                }
            }
        }
    }
}

@Composable
fun MochyListRowSkeleton(
    count: Int = 6,
    height: Dp = MochyTokens.ListRowHeight
) {
    val brush = rememberMochyShimmerBrush()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(MochyTokens.RowShape)
                    .background(MochyTokens.Tile)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(MochyTokens.ThumbnailSize)
                        .clip(RoundedCornerShape(10.dp))
                        .background(brush)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth(0.6f).height(13.dp).clip(CircleShape).background(brush))
                    Box(Modifier.fillMaxWidth(0.35f).height(10.dp).clip(CircleShape).background(brush))
                }
            }
        }
    }
}
