package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.components.decorations.AvatarDecorationRenderer
import com.nyyrox.aniverse.ui.screens.HomePalette

private data class RailNavEntry(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Collapsible DesktopSidebar-inspired navigation rail for Tablets & Android TV.
 * Full D-pad focus support with high-contrast focus borders and crisp collapsed/expanded modes.
 */
@Composable
internal fun ZenkaiAdaptiveRail(
    currentRoute: String,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    palette: HomePalette,
    isAnimeOnlyMode: Boolean,
    isTv: Boolean,
    activeDownloadCount: Int,
    unreadNotificationCount: Int,
    userAvatarUrl: String?,
    avatarDecorationId: String?,
    avatarFrameId: String?,
    username: String,
    modifier: Modifier = Modifier,
    initialFocusRequester: FocusRequester? = null
) {
    val targetWidth = if (collapsed) 72.dp else 218.dp
    val railWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = spring(stiffness = 380f),
        label = "railWidth"
    )

    val mainItems = remember(isAnimeOnlyMode) {
        buildList {
            add(RailNavEntry("home", "Home", Icons.Default.Home))
            if (!isAnimeOnlyMode) {
                add(RailNavEntry("movies", "Movies & TV", Icons.Default.Movie))
            }
            add(RailNavEntry("browse", "Browse", Icons.Default.Explore))
            add(RailNavEntry("search", "Search", Icons.Default.Search))
            add(RailNavEntry("airing", "Schedule", Icons.Default.Schedule))
            add(RailNavEntry("manga", "Manga", Icons.Default.MenuBook))
            add(RailNavEntry("novel", "Novels", Icons.Default.MenuBook))
        }
    }

    val utilityItems = remember(isAnimeOnlyMode, activeDownloadCount, unreadNotificationCount) {
        buildList {
            add(RailNavEntry("downloads", "Downloads", Icons.Default.Download, activeDownloadCount))
            add(RailNavEntry("watchlist", "Library", Icons.Default.Bookmark))
            if (!isAnimeOnlyMode) {
                add(RailNavEntry("party", "Watch Party", Icons.Default.Groups))
            }
            add(RailNavEntry("community", "Lounge", Icons.Default.Forum))
            add(RailNavEntry("ascension", "Ascension", Icons.Default.Star))
            add(RailNavEntry("messages", "Messages", Icons.AutoMirrored.Filled.Send))
            add(RailNavEntry("notifications", "Alerts", Icons.Default.Notifications, unreadNotificationCount))
        }
    }

    val scrollState = rememberScrollState()
    val borderColor = if (palette.dark) Color(0x1EFFFFFF) else Color(0x18000000)
    val railBg = if (palette.dark) Color(0xFF0A0A0D) else palette.bg

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(railBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = if (collapsed) 10.dp else 12.dp, vertical = 12.dp)
            .focusGroup(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header + Primary Navigation
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (collapsed) {
                RailIconButton(
                    icon = if (collapsed) Icons.Default.Menu else Icons.AutoMirrored.Filled.MenuOpen,
                    contentDescription = "Expand Sidebar",
                    palette = palette,
                    onClick = onToggleCollapse,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                if (canGoBack) {
                    Spacer(Modifier.height(2.dp))
                    RailIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        palette = palette,
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (palette.dark) Color.White else Color(0xFF09090B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Z",
                                color = if (palette.dark) Color(0xFF09090B) else Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text(
                                text = "ZENKAI",
                                color = palette.text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                            Text(
                                text = if (isTv) "TV Mode" else "Tablet",
                                color = palette.textMuted,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canGoBack) {
                            RailIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                palette = palette,
                                onClick = onBack
                            )
                        }
                        RailIconButton(
                            icon = Icons.AutoMirrored.Filled.MenuOpen,
                            contentDescription = "Collapse Sidebar",
                            palette = palette,
                            onClick = onToggleCollapse
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            mainItems.forEachIndexed { idx, entry ->
                val isSelected = currentRoute == entry.route ||
                    (entry.route == "search" && currentRoute.startsWith("search")) ||
                    (entry.route == "movies" && currentRoute.startsWith("movie_detail"))
                val itemModifier = if (idx == 0 && initialFocusRequester != null) {
                    Modifier.focusRequester(initialFocusRequester)
                } else {
                    Modifier
                }
                RailNavButton(
                    entry = entry,
                    selected = isSelected,
                    collapsed = collapsed,
                    palette = palette,
                    modifier = itemModifier,
                    onClick = { onNavigate(entry.route) }
                )
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = borderColor)
            Spacer(Modifier.height(6.dp))

            utilityItems.forEach { entry ->
                val isSelected = currentRoute == entry.route ||
                    (entry.route == "watchlist" && (currentRoute.startsWith("watchlist") || currentRoute.startsWith("library"))) ||
                    (entry.route == "notifications" && currentRoute.startsWith("notifications"))
                RailNavButton(
                    entry = entry,
                    selected = isSelected,
                    collapsed = collapsed,
                    palette = palette,
                    onClick = { onNavigate(entry.route) }
                )
            }
        }

        // Bottom Profile Entry
        Column {
            HorizontalDivider(color = borderColor)
            Spacer(Modifier.height(8.dp))
            val profileSource = remember { MutableInteractionSource() }
            val profileFocused by profileSource.collectIsFocusedAsState()
            val isProfileActive = currentRoute == "profile"

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zenkaiFocus(
                        shape = RoundedCornerShape(14.dp),
                        scaleOnFocus = 1.03f,
                        focusBorderColor = if (palette.dark) Color.White else palette.text,
                        interactionSource = profileSource
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            profileFocused -> Color(0x28FFFFFF)
                            isProfileActive -> Color(0x1CFFFFFF)
                            else -> Color.Transparent
                        }
                    )
                    .clickable(interactionSource = profileSource, indication = null) {
                        onNavigate("profile")
                    }
                    .padding(horizontal = if (collapsed) 8.dp else 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start
            ) {
                AvatarDecorationRenderer(
                    decorationId = avatarDecorationId,
                    frameId = avatarFrameId,
                    size = 34.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0x20FFFFFF))
                            .border(1.dp, Color(0x38FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!userAvatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userAvatarUrl,
                                contentDescription = "Profile",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = palette.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (!collapsed) {
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = username.ifBlank { "Profile" },
                            color = palette.text,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Settings & Account",
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    contentDescription: String,
    palette: HomePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(38.dp)
            .zenkaiFocus(
                shape = RoundedCornerShape(11.dp),
                scaleOnFocus = 1.07f,
                focusBorderColor = if (palette.dark) Color.White else palette.text,
                interactionSource = source
            )
            .clip(RoundedCornerShape(11.dp))
            .background(if (focused) Color(0x26FFFFFF) else Color(0x12FFFFFF))
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.text,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun RailNavButton(
    entry: RailNavEntry,
    selected: Boolean,
    collapsed: Boolean,
    palette: HomePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bg by animateColorAsState(
        targetValue = when {
            focused -> Color.White
            selected -> if (palette.dark) Color(0x22FFFFFF) else Color(0x16000000)
            else -> Color.Transparent
        },
        label = "railBg"
    )
    val fg = when {
        focused -> Color(0xFF09090B)
        selected -> palette.text
        else -> palette.textMuted
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .zenkaiFocus(
                shape = RoundedCornerShape(12.dp),
                scaleOnFocus = 1.03f,
                focusBorderColor = if (palette.dark) Color.White else palette.text,
                focusFillColor = Color.Transparent,
                interactionSource = source
            )
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = if (collapsed) 8.dp else 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = entry.icon,
                contentDescription = entry.label,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            val railBrand = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
            val railOnBrand = com.nyyrox.aniverse.ui.components.contrastOnAccent(railBrand)
            if (collapsed && entry.badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(railBrand)
                )
            }
        }
        AnimatedVisibility(
            visible = !collapsed,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val expandedBrand = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
            val expandedOnBrand = com.nyyrox.aniverse.ui.components.contrastOnAccent(expandedBrand)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(expandedBrand)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (entry.badgeCount > 99) "99+" else "${entry.badgeCount}",
                            color = expandedOnBrand,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
