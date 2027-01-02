package com.nyyrox.aniverse.ui.minimal.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui.minimal.model.HomeMediaItem
import com.nyyrox.aniverse.ui.minimal.model.HomeSection
import com.nyyrox.aniverse.ui.minimal.theme.ChaiCardShape
import com.nyyrox.aniverse.ui.minimal.theme.ChaiPillShape
import com.nyyrox.aniverse.ui.minimal.theme.LocalChaiColors

/**
 * Top Dropdown Bar for Zenkai Home
 * Features the Zenkai logo, the 4-section dropdown (Anime, Movies, Series, Manga), and the search icon.
 */
@Composable
fun ChaiTopBar(
    currentSection: HomeSection,
    onSectionSelected: (HomeSection) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalChaiColors.current
    var dropdownExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Logo & Dropdown Switcher
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Zenkai Logo Text in Hind/Bold with Sindoor Red dot
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ZENKAI",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = 1.5.sp
                )
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp, bottom = 2.dp)
                        .size(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.brandRed)
                )
            }

            // Dropdown Selector Pill
            Box {
                Row(
                    modifier = Modifier
                        .clip(ChaiPillShape)
                        .border(1.dp, colors.border, ChaiPillShape)
                        .background(colors.surface)
                        .clickable { dropdownExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = currentSection.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Switch Section",
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                ) {
                    HomeSection.values().forEach { sec ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sec.label,
                                        fontSize = 14.sp,
                                        fontWeight = if (sec == currentSection) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sec == currentSection) colors.textPrimary else colors.textMuted
                                    )
                                    Text(
                                        text = sec.badge,
                                        fontSize = 10.sp,
                                        color = colors.textMuted,
                                        modifier = Modifier.padding(start = 12.dp)
                                    )
                                }
                            },
                            onClick = {
                                onSectionSelected(sec)
                                dropdownExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Search Action
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(38.dp)
                .clip(ChaiPillShape)
                .border(1.dp, colors.border, ChaiPillShape)
                .background(colors.surface)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Clean Poster-Only Card (12dp radius, 1dp border, title in muted text below)
 * If isTv is true, it uses a subtle 1.08x scale and crisp white focus border (never red on TV).
 */
@Composable
fun ChaiPosterCard(
    item: HomeMediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 120.dp,
    cardHeight: Dp = 175.dp,
    isTv: Boolean = false
) {
    val colors = LocalChaiColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isTv && isFocused) 1.08f else 1.0f,
        label = "tv_card_scale"
    )

    val borderColor = if (isTv && isFocused) {
        colors.tvFocusBorder
    } else {
        colors.border
    }

    val borderWidth = if (isTv && isFocused) 2.dp else 1.dp

    Column(
        modifier = modifier
            .width(cardWidth)
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .focusable(interactionSource = interactionSource)
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clip(ChaiCardShape)
                .border(borderWidth, borderColor, ChaiCardShape)
                .background(colors.surface)
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Continue watching progress bar at card bottom
            if (item.progress != null && item.progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progress)
                            .fillMaxHeight()
                            .background(colors.brandRed)
                    )
                }
            }

            // Episode / Chapter badge if present
            if (!item.episodeBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.background.copy(alpha = 0.85f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.episodeBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Title below poster in muted text
        Text(
            text = item.title,
            fontSize = 12.sp,
            color = if (isTv && isFocused) colors.textPrimary else colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (isTv && isFocused) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/**
 * Horizontal Shelf Row (Heading + Row of Poster Cards)
 */
@Composable
fun ChaiShelf(
    title: String,
    items: List<HomeMediaItem>,
    onItemClick: (HomeMediaItem) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 120.dp,
    cardHeight: Dp = 175.dp,
    isTv: Boolean = false
) {
    val colors = LocalChaiColors.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }) { item ->
                ChaiPosterCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    isTv = isTv
                )
            }
        }
    }
}

/**
 * Hero Spotlight Banner (Single Sindoor Red Play Button, Zero Glows)
 */
@Composable
fun ChaiHeroBanner(
    item: HomeMediaItem?,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier,
    isTv: Boolean = false
) {
    if (item == null) return
    val colors = LocalChaiColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isTv) 360.dp else 260.dp)
            .padding(horizontal = 16.dp)
            .clip(ChaiCardShape)
            .border(1.dp, colors.border, ChaiCardShape)
            .background(colors.surface)
    ) {
        // Backdrop Image
        AsyncImage(
            model = item.backdropUrl ?: item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Warm dark fade from bottom and left (depth without heavy blurs)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.4f to colors.background.copy(alpha = 0.4f),
                        0.85f to colors.background.copy(alpha = 0.95f),
                        1.0f to colors.background
                    )
                )
        )

        // Hero Content Info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            // Tags: Rating + Year + Type
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!item.rating.isNullOrBlank()) {
                    Text(
                        text = "★ ${item.rating}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                if (!item.year.isNullOrBlank()) {
                    Text(
                        text = "• ${item.year}",
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )
                }
                item.genres.take(2).forEach { g ->
                    Box(
                        modifier = Modifier
                            .clip(ChaiPillShape)
                            .border(1.dp, colors.border, ChaiPillShape)
                            .background(colors.surfaceElevated.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = g,
                            fontSize = 10.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = item.title,
                fontSize = if (isTv) 24.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons: EXACTLY ONE Primary Sindoor Red Button
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Primary Play Button (Sindoor Red #D62828)
                Button(
                    onClick = onPlayClick,
                    shape = ChaiPillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.brandRed,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Play",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Secondary Details Outlined Button
                OutlinedButton(
                    onClick = onDetailsClick,
                    shape = ChaiPillShape,
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = Brush.linearGradient(listOf(colors.border, colors.border))),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surface.copy(alpha = 0.8f),
                        contentColor = colors.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Details",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}
