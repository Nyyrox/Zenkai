package com.nyyrox.aniverse.ui2.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.BuildConfig
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.components.CategoryBubble
import com.nyyrox.aniverse.ui2.components.CollapsingSearchTopBar
import com.nyyrox.aniverse.ui2.components.CollapsingTopBarDefaults
import com.nyyrox.aniverse.ui2.components.SearchAvatar
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.rememberCollapseProgress
import com.nyyrox.aniverse.ui2.components.searchTopBarHeight
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.home.HomeConfig
import com.nyyrox.aniverse.ui2.home.HomeConfigViewModel
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.HapticStrength
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SettingsRoute(
    homeConfigViewModel: HomeConfigViewModel,
    appearanceViewModel: AppearanceViewModel,
    musicSettingsViewModel: MusicSettingsViewModel,
    extensionsViewModel: ExtensionsViewModel,
    recentSearchCount: Int = 0,
    initialPage: SettingsPageId? = null,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onOpenMedia: (Media) -> Unit = {},
    onOpenLiveTv: () -> Unit = {},
    onOpenSportsLive: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val homeConfig by homeConfigViewModel.config.collectAsState()
    val appearance by appearanceViewModel.state.collectAsState()
    val musicSettings by musicSettingsViewModel.state.collectAsState()
    val disabledExtensions by extensionsViewModel.disabledState.collectAsState()
    val customExtensions by extensionsViewModel.customExtensions.collectAsState()
    val priorityOrder by extensionsViewModel.priorityOrder.collectAsState()

    SettingsContent(
        homeConfig = homeConfig,
        appearance = appearance,
        musicSettings = musicSettings,
        disabledExtensions = disabledExtensions,
        customExtensions = customExtensions,
        priorityOrder = priorityOrder,
        recentSearchCount = recentSearchCount,
        initialPage = initialPage,
        hasMiniPlayer = hasMiniPlayer,
        hazeState = hazeState,
        onToggleMedia = homeConfigViewModel::toggleMedia,
        onToggleSection = homeConfigViewModel::setSectionEnabled,
        onReorderSections = homeConfigViewModel::reorderSections,
        onSelectHaptics = appearanceViewModel::setHapticStrength,
        onToggleReduceMotion = appearanceViewModel::setReduceMotion,
        onSelectAnimationSpeed = appearanceViewModel::setAnimationSpeed,
        onSelectAppLanguage = appearanceViewModel::setAppLanguageTag,
        onToggleUpdateNotices = appearanceViewModel::setUpdateNoticesEnabled,
        onToggleNsfw = appearanceViewModel::setNsfwEnabled,
        onUpdateMusic = musicSettingsViewModel::update,
        onToggleExtension = extensionsViewModel::setEnabled,
        onAddExtension = extensionsViewModel::addCustomExtension,
        onRemoveExtension = extensionsViewModel::removeCustomExtension,
        onMovePriority = extensionsViewModel::movePriority,
        onOpenMedia = onOpenMedia,
        onOpenLiveTv = onOpenLiveTv,
        onOpenSportsLive = onOpenSportsLive,
        onOpenDownloads = onOpenDownloads,
        modifier = modifier,
    )
}

private sealed interface SettingsRouteTarget {
    data object Profile : SettingsRouteTarget
    data object AllSettings : SettingsRouteTarget
    data class SubPage(val id: SettingsPageId, val fromProfile: Boolean = false) : SettingsRouteTarget
}

@Composable
fun SettingsContent(
    homeConfig: HomeConfig,
    appearance: AppearanceState,
    musicSettings: MusicSettingsState,
    disabledExtensions: Set<String> = emptySet(),
    customExtensions: List<CustomExtensionEntry> = emptyList(),
    priorityOrder: List<String> = emptyList(),
    recentSearchCount: Int = 0,
    initialPage: SettingsPageId? = null,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onToggleMedia: (Media) -> Unit,
    onToggleSection: (String, Boolean) -> Unit,
    onReorderSections: (Int, Int) -> Unit,
    onSelectHaptics: (HapticStrength) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onSelectAnimationSpeed: (Float) -> Unit = {},
    onSelectAppLanguage: (String) -> Unit = {},
    onToggleUpdateNotices: (Boolean) -> Unit = {},
    onToggleNsfw: (Boolean) -> Unit = {},
    onUpdateMusic: ((MusicSettingsState) -> MusicSettingsState) -> Unit,
    onToggleExtension: (String, Boolean) -> Unit = { _, _ -> },
    onAddExtension: (String, String, ExtensionType, ExtensionCategory) -> Unit = { _, _, _, _ -> },
    onRemoveExtension: (String) -> Unit = {},
    onMovePriority: (String, Int, List<String>) -> Unit = { _, _, _ -> },
    onOpenMedia: (Media) -> Unit = {},
    onOpenLiveTv: () -> Unit = {},
    onOpenSportsLive: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var route by remember(initialPage) {
        mutableStateOf<SettingsRouteTarget>(
            if (initialPage != null) SettingsRouteTarget.SubPage(initialPage, fromProfile = true)
            else SettingsRouteTarget.Profile,
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalZenkaiHaptics.current

    val popBack: () -> Unit = {
        route = when (val cur = route) {
            is SettingsRouteTarget.SubPage -> if (cur.fromProfile) SettingsRouteTarget.Profile else SettingsRouteTarget.AllSettings
            SettingsRouteTarget.AllSettings -> SettingsRouteTarget.Profile
            SettingsRouteTarget.Profile -> SettingsRouteTarget.Profile
        }
    }

    BackHandler(enabled = route != SettingsRouteTarget.Profile, onBack = popBack)

    val containerModifier = modifier
        .fillMaxSize()
        .background(ZenkaiTokens.Background)

    AnimatedContent(
        targetState = route,
        modifier = containerModifier,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(ZenkaiMotion.DurationMicroFast)) togetherWith
                    fadeOut(tween(ZenkaiMotion.DurationMicroFast))
            } else {
                val dur = 380
                val easing = ZenkaiMotion.FastOutSlowIn
                val forward = targetState !is SettingsRouteTarget.Profile &&
                    !(initialState is SettingsRouteTarget.SubPage && targetState is SettingsRouteTarget.AllSettings)
                if (forward) {
                    (fadeIn(tween(dur, easing = easing)) + scaleIn(tween(dur, easing = easing), initialScale = 0.97f)) togetherWith
                        (fadeOut(tween(dur, easing = easing)) + scaleOut(tween(dur, easing = easing), targetScale = 1.02f))
                } else {
                    (fadeIn(tween(dur, easing = easing)) + scaleIn(tween(dur, easing = easing), initialScale = 1.02f)) togetherWith
                        (fadeOut(tween(dur, easing = easing)) + scaleOut(tween(dur, easing = easing), targetScale = 0.95f))
                }
            }
        },
        label = "settings_nav",
    ) { target ->
        when (target) {
            SettingsRouteTarget.Profile -> {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val savedName = remember(ctx) { ZenkaiUserPrefs.getUsername(ctx).ifBlank { "Zenkai User" } }
                val handle = "@" + savedName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "zenkai" }
                ProfileScreen(
                    user = ZenkaiUserProfile(displayName = savedName, username = handle),
                    homeConfig = homeConfig,
                    recentSearchCount = recentSearchCount,
                    enabledExtensionCount = ExtensionCatalog.all.size - disabledExtensions.size,
                    totalExtensionCount = ExtensionCatalog.all.size,
                    hasMiniPlayer = hasMiniPlayer,
                    hazeState = hazeState,
                    onOpenSettings = { route = SettingsRouteTarget.AllSettings },
                    onOpenAbout = { route = SettingsRouteTarget.SubPage(SettingsPageId.ABOUT, fromProfile = true) },
                    onOpenMedia = onOpenMedia,
                    onOpenLiveTv = onOpenLiveTv,
                    onOpenSportsLive = onOpenSportsLive,
                    onOpenExtensions = { route = SettingsRouteTarget.SubPage(SettingsPageId.EXTENSIONS, fromProfile = true) },
                    onOpenDownloads = onOpenDownloads,
                )
            }
            SettingsRouteTarget.AllSettings -> {
                SettingsRootList(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onClearSearch = { searchQuery = "" },
                    onOpenPage = { route = SettingsRouteTarget.SubPage(it, fromProfile = false) },
                    onBackToProfile = { route = SettingsRouteTarget.Profile },
                    hazeState = hazeState,
                    hasMiniPlayer = hasMiniPlayer,
                )
            }
            is SettingsRouteTarget.SubPage -> {
                val page = target.id
                val spec = remember(page) {
                    SettingsRegistry.categories.first { it.id == page }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenkaiTokens.Background)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ZenkaiTokens.AppBarHeight)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                haptics?.play(HapticCue.TAP)
                                popBack()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = spec.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            letterSpacing = (-0.04).em,
                        )
                    }

                    when (page) {
                        SettingsPageId.HOME -> SettingsHomeScreen(
                            config = homeConfig,
                            onToggleMedia = onToggleMedia,
                            onToggleSection = onToggleSection,
                            onReorderSections = onReorderSections,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.APPEARANCE -> SettingsAppearanceScreen(
                            state = appearance,
                            onSelectHaptics = onSelectHaptics,
                            onToggleReduceMotion = onToggleReduceMotion,
                            onSelectAnimationSpeed = onSelectAnimationSpeed,
                            onSelectAppLanguage = onSelectAppLanguage,
                            onToggleNsfw = onToggleNsfw,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.NOTIFICATIONS_UPDATES -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ZenkaiTokens.Background)
                                    .padding(top = 8.dp),
                            ) {
                                SettingsGroupLabel("Updates")
                                SettingsSwitch(
                                    title = "Update notices",
                                    subtitle = "Check Nyyrox/Zenkai releases on launch",
                                    icon = Icons.Outlined.Notifications,
                                    checked = appearance.updateNoticesEnabled,
                                    onCheckedChange = onToggleUpdateNotices,
                                )
                                SettingsRow(
                                    title = "Check for updates",
                                    subtitle = "View latest release & contributors",
                                    icon = Icons.Outlined.Info,
                                    onClick = { route = SettingsRouteTarget.SubPage(SettingsPageId.ABOUT, fromProfile = false) },
                                )
                            }
                        }
                        SettingsPageId.MUSIC,
                        SettingsPageId.PLAYBACK -> SettingsMusicScreen(
                            state = musicSettings,
                            onUpdate = onUpdateMusic,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.ANIME -> SettingsMediaSourcesPage(
                            header = "Anime Sources (Auto-Fallback)",
                            sources = listOf(
                                "FlixCloud" to "Direct HLS master playlists (primary)",
                                "MegaPlay" to "Direct stream with synced captions",
                                "Vidstream" to "Multi-quality anime fallback stream",
                                "MovieBox (Anime)" to "Searches MP4 & regional dubs automatically",
                                "ACDN (Multi-Lang)" to "Mapped automatically or searched on demand",
                                "AniList / MAL / Kitsu" to "Metadata, watch order & TMDB mapping",
                            ),
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.MOVIES_SERIES -> SettingsMediaSourcesPage(
                            header = "Movies & Series Sources",
                            sources = listOf(
                                "MovieBox" to "Direct movie & TV streams with Wrong Show search",
                                "TMDB" to "Posters, episode stills, logos & cast credits",
                            ),
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.MANGA_NOVELS -> SettingsMediaSourcesPage(
                            header = "Manga & Novel Sources",
                            sources = listOf(
                                "Manga Repository" to "Search & chapter browsing via Zenkai data layer",
                                "Unified Novel Repository" to "Light novels & web novels via Zenkai data layer",
                            ),
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.EXTENSIONS -> SettingsExtensionsScreen(
                            disabledIds = disabledExtensions,
                            customExtensions = customExtensions,
                            priorityOrder = priorityOrder,
                            onToggleExtension = onToggleExtension,
                            onAddExtension = onAddExtension,
                            onRemoveExtension = onRemoveExtension,
                            onMovePriority = onMovePriority,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.WATCHLIST_SYNC -> SettingsWatchlistSyncScreen(
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        SettingsPageId.DOWNLOADS_STORAGE -> SettingsDownloadsScreen(
                            hasMiniPlayer = hasMiniPlayer,
                            onOpenDownloadsPage = onOpenDownloads,
                        )
                        SettingsPageId.SECURITY -> {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            var appLock by remember { mutableStateOf(ZenkaiUserPrefs.isAppLockEnabled(ctx)) }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 8.dp),
                            ) {
                                SettingsGroupLabel("Security")
                                SettingsSwitch(
                                    title = "App Lock",
                                    subtitle = "Require confirmation when reopening Zenkai",
                                    icon = Icons.Outlined.Info,
                                    checked = appLock,
                                    onCheckedChange = {
                                        appLock = it
                                        ZenkaiUserPrefs.setAppLockEnabled(ctx, it)
                                    },
                                )
                            }
                        }
                        SettingsPageId.SUPPORT -> {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 8.dp),
                            ) {
                                SettingsGroupLabel("Community")
                                SettingsRow(
                                    title = "Join our Discord",
                                    subtitle = "Updates, feedback & watch parties",
                                    icon = Icons.Outlined.Info,
                                    onClick = {
                                        runCatching {
                                            ctx.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse("https://discord.gg/zenkai"),
                                                ),
                                            )
                                        }
                                    },
                                )
                                SettingsRow(
                                    title = "Join our Telegram",
                                    subtitle = "Release alerts & announcements",
                                    icon = Icons.Outlined.Info,
                                    onClick = {
                                        runCatching {
                                            ctx.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse("https://t.me/zenkai_app"),
                                                ),
                                            )
                                        }
                                    },
                                )
                                SettingsRow(
                                    title = "Share Zenkai",
                                    subtitle = "Send Zenkai 2.0 to a friend",
                                    icon = Icons.Outlined.Info,
                                    onClick = {
                                        runCatching {
                                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    android.content.Intent.EXTRA_TEXT,
                                                    "Check out Zenkai 2.0 — Anime, Movies, Series & Live Sports.",
                                                )
                                            }
                                            ctx.startActivity(android.content.Intent.createChooser(send, "Share Zenkai"))
                                        }
                                    },
                                )
                            }
                        }
                        SettingsPageId.ABOUT -> SettingsAboutScreen(
                            hasMiniPlayer = hasMiniPlayer,
                            onOpenSupport = { route = SettingsRouteTarget.SubPage(SettingsPageId.SUPPORT, fromProfile = false) },
                        )
                        else -> SettingsPlaceholderSubPage(
                            subtitle = spec.subtitle,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRootList(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenPage: (SettingsPageId) -> Unit,
    onBackToProfile: () -> Unit,
    hazeState: HazeState?,
    hasMiniPlayer: Boolean,
) {
    val q = searchQuery.trim()
    val listState = rememberLazyListState()
    val collapseProgress = rememberCollapseProgress(listState)
    val topSpacerHeight = searchTopBarHeight(
        titleBlockHeight = CollapsingTopBarDefaults.SettingsTitleBlockHeight,
    )

    val filteredCategories = remember(q) {
        if (q.isEmpty()) {
            SettingsRegistry.categories
        } else {
            SettingsRegistry.categories.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .let { if (hazeState != null) it.hazeSource(hazeState) else it },
            contentPadding = PaddingValues(
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
            ),
        ) {
            item(key = "top_spacer") {
                Spacer(Modifier.height(topSpacerHeight))
            }

            if (filteredCategories.isEmpty()) {
                item(key = "no_matches") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No settings match \"$q\"",
                            color = ZenkaiTokens.TextIconMuted,
                            fontFamily = ZenkaiInterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            } else {
                item(key = "category_bubbles") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        filteredCategories.forEach { item ->
                            CategoryBubble(
                                title = item.title,
                                icon = item.icon,
                                onClick = { onOpenPage(item.id) },
                            )
                        }
                    }
                }
            }
        }

        CollapsingSearchTopBar(
            hazeState = hazeState,
            progressProvider = { collapseProgress.value },
            title = "Settings",
            titleBlockHeight = CollapsingTopBarDefaults.SettingsTitleBlockHeight,
            titleContent = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(
                        painter = painterResource(R.drawable.zenkai_mark),
                        contentDescription = "Zenkai",
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Settings",
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.05).em,
                        maxLines = 1,
                    )
                }
            },
            trailing = {
                SearchAvatar(
                    imageUrl = null,
                    onClick = onBackToProfile,
                )
            },
        ) {
            SettingsSearchField(
                query = searchQuery,
                onQueryChange = onSearchChange,
                onClear = onClearSearch,
            )
        }
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ZenkaiTokens.SearchBarHeight)
            .clip(RoundedCornerShape(50))
            .background(ZenkaiTokens.SurfaceVariant)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = ZenkaiTokens.TextTertiary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search settings...",
                    color = ZenkaiTokens.TextTertiary,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = (-0.03).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                textStyle = TextStyle(
                    color = ZenkaiTokens.TextPrimaryCard,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = (-0.03).em,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsAboutSubPage(hasMiniPlayer: Boolean) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item(key = "credits_grp") { SettingsGroupLabel("Credits") }
        item(key = "mochy_credit") {
            SettingsRow(
                title = "UI inspired by Mochy Music by realidkroo",
                subtitle = "Design tokens, motion physics, and frosted chrome",
                icon = Icons.Outlined.Info,
                showChevron = false,
                onClick = {},
            )
        }
        item(key = "version_row") {
            SettingsRow(
                title = "Zenkai ${BuildConfig.VERSION_NAME}",
                subtitle = "Build ${BuildConfig.VERSION_CODE}",
                showChevron = false,
                onClick = {},
            )
        }
    }
}

@Composable
private fun SettingsPlaceholderSubPage(
    subtitle: String,
    hasMiniPlayer: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background)
            .padding(
                start = ZenkaiTokens.ScreenSidePadding,
                end = ZenkaiTokens.ScreenSidePadding,
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = subtitle,
            color = ZenkaiTokens.TextIconMuted,
            fontFamily = ZenkaiInterFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SettingsMediaSourcesPage(
    header: String,
    sources: List<Pair<String, String>>,
    hasMiniPlayer: Boolean,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item { SettingsGroupLabel(header) }
        items(sources) { (title, subtitle) ->
            SettingsRow(
                title = title,
                subtitle = subtitle,
                icon = Icons.Outlined.Info,
                onClick = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsScreenPreview() {
    ZenkaiTheme {
        SettingsContent(
            homeConfig = HomeConfig.default(),
            appearance = AppearanceState(),
            musicSettings = MusicSettingsState(),
            onToggleMedia = {},
            onToggleSection = { _, _ -> },
            onReorderSections = { _, _ -> },
            onSelectHaptics = {},
            onToggleReduceMotion = {},
            onUpdateMusic = {},
        )
    }
}
