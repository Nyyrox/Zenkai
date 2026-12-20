package com.nyyrox.aniverse.ui2.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
    initialPage: SettingsPageId? = null,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val homeConfig by homeConfigViewModel.config.collectAsState()
    val appearance by appearanceViewModel.state.collectAsState()
    val musicSettings by musicSettingsViewModel.state.collectAsState()
    val disabledExtensions by extensionsViewModel.disabledState.collectAsState()

    SettingsContent(
        homeConfig = homeConfig,
        appearance = appearance,
        musicSettings = musicSettings,
        disabledExtensions = disabledExtensions,
        initialPage = initialPage,
        hasMiniPlayer = hasMiniPlayer,
        hazeState = hazeState,
        onToggleMedia = homeConfigViewModel::toggleMedia,
        onToggleSection = homeConfigViewModel::setSectionEnabled,
        onReorderSections = homeConfigViewModel::reorderSections,
        onSelectHaptics = appearanceViewModel::setHapticStrength,
        onToggleReduceMotion = appearanceViewModel::setReduceMotion,
        onUpdateMusic = musicSettingsViewModel::update,
        onToggleExtension = extensionsViewModel::setEnabled,
        modifier = modifier,
    )
}

@Composable
fun SettingsContent(
    homeConfig: HomeConfig,
    appearance: AppearanceState,
    musicSettings: MusicSettingsState,
    disabledExtensions: Set<String> = emptySet(),
    initialPage: SettingsPageId? = null,
    hasMiniPlayer: Boolean = false,
    hazeState: HazeState? = null,
    onToggleMedia: (Media) -> Unit,
    onToggleSection: (String, Boolean) -> Unit,
    onReorderSections: (Int, Int) -> Unit,
    onSelectHaptics: (HapticStrength) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onUpdateMusic: ((MusicSettingsState) -> MusicSettingsState) -> Unit,
    onToggleExtension: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var activePage by remember(initialPage) { mutableStateOf(initialPage) }
    var searchQuery by remember { mutableStateOf("") }
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalZenkaiHaptics.current

    BackHandler(enabled = activePage != null) {
        activePage = null
    }

    val containerModifier = modifier
        .fillMaxSize()
        .background(ZenkaiTokens.Background)
        .let { if (hazeState != null) it.hazeSource(hazeState) else it }

    AnimatedContent(
        targetState = activePage,
        modifier = containerModifier,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(ZenkaiMotion.DurationMicroFast)) togetherWith
                    fadeOut(tween(ZenkaiMotion.DurationMicroFast))
            } else {
                val dur = ZenkaiMotion.DurationPanel
                val easing = ZenkaiMotion.FastOutSlowIn
                if (targetState != null) {
                    (slideInHorizontally(tween(dur, easing = easing)) { it / 3 } + fadeIn(tween(dur, easing = easing))) togetherWith
                        (slideOutHorizontally(tween(dur, easing = easing)) { -it / 4 } + fadeOut(tween(dur, easing = easing)))
                } else {
                    (slideInHorizontally(tween(dur, easing = easing)) { -it / 3 } + fadeIn(tween(dur, easing = easing))) togetherWith
                        (slideOutHorizontally(tween(dur, easing = easing)) { it / 4 } + fadeOut(tween(dur, easing = easing)))
                }
            }
        },
        label = "settings_subpage",
    ) { page ->
        if (page == null) {
            SettingsRootList(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                onClearSearch = { searchQuery = "" },
                onOpenPage = { activePage = it },
                hazeState = hazeState,
                hasMiniPlayer = hasMiniPlayer,
            )
        } else {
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
                            activePage = null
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
                        hasMiniPlayer = hasMiniPlayer,
                    )
                    SettingsPageId.PLAYBACK -> SettingsMusicScreen(
                        state = musicSettings,
                        onUpdate = onUpdateMusic,
                        hasMiniPlayer = hasMiniPlayer,
                    )
                    SettingsPageId.EXTENSIONS -> SettingsExtensionsScreen(
                        disabledIds = disabledExtensions,
                        onToggleExtension = onToggleExtension,
                        hasMiniPlayer = hasMiniPlayer,
                    )
                    SettingsPageId.ABOUT -> SettingsAboutSubPage(hasMiniPlayer = hasMiniPlayer)
                    else -> SettingsPlaceholderSubPage(
                        subtitle = spec.subtitle,
                        hasMiniPlayer = hasMiniPlayer,
                    )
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
                        painter = painterResource(R.drawable.zenkai_logo),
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
                    onClick = {},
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
