package com.nyyrox.aniverse.ui.screens

import androidx.compose.material.icons.filled.Vibration
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.*
import com.nyyrox.aniverse.ui.theme.ThemeMode
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private enum class SettingsPage(val title: String) {
    Appearance("Appearance"),
    Playback("Playback"),
    Content("Content & privacy"),
    Cloud("Cloud & sync"),
    About("About"),
}

/** Things the settings screen asks its host to open. */
internal class ZenkaiSettingsActions(
    val login: () -> Unit,
    val navigate: (String) -> Unit,
    val downloads: () -> Unit,
    val discord: () -> Unit,
    val aniList: () -> Unit,
    val servers: () -> Unit,
    val plugins: () -> Unit,
    val wifiProxy: () -> Unit,
    val customize: (Int) -> Unit,
    val setup: () -> Unit,
    val changelogs: () -> Unit,
    val updateFound: (ZenkaiRelease) -> Unit,
)

private class ZenkaiSettingsEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: String,
    val open: () -> Unit,
)

private val PageEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
internal fun ZenkaiSettingsScreen(
    vm: MainViewModel,
    isAdult: Boolean,
    nsfwEnabled: Boolean,
    onNsfwChange: (Boolean) -> Unit,
    hasServerUpdates: Boolean,
    enabledPlugins: Int,
    avatarUrl: String,
    formatLastSync: (Long?) -> String,
    bottomPadding: Dp,
    onBack: (() -> Unit)?,
    actions: ZenkaiSettingsActions,
) {
    var pageName by rememberSaveable { mutableStateOf<String?>(null) }
    val page = SettingsPage.values().firstOrNull { it.name == pageName }
    BackHandler(enabled = page != null) { pageName = null }
    var query by rememberSaveable { mutableStateOf("") }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState != null
            (slideInHorizontally(tween(420, easing = PageEase)) { if (forward) it / 3 else -it / 5 } +
                fadeIn(tween(260)) + scaleIn(tween(420, easing = PageEase), initialScale = 0.96f)) togetherWith
                (slideOutHorizontally(tween(320, easing = PageEase)) { if (forward) -it / 5 else it / 3 } +
                    fadeOut(tween(160)) + scaleOut(tween(320, easing = PageEase), targetScale = 0.96f))
        },
        label = "settingsPages",
        modifier = Modifier.fillMaxSize().background(zkColors.bg),
    ) { target ->
        val back = { pageName = null }
        if (target == null) {
            ZkProfileScaffold(vm, avatarUrl, query.isBlank(), onBack, bottomPadding, actions) {
                ZenkaiSettingsHub(
                    vm, avatarUrl, query, { query = it }, hasServerUpdates, enabledPlugins, actions,
                ) { pageName = it.name }
            }
        } else {
            ZkScaffold(title = target.title, onBack = back, bottomPadding = bottomPadding) {
            when (target) {
                SettingsPage.Appearance -> ZenkaiAppearancePage(vm)
                SettingsPage.Playback -> ZenkaiPlaybackPage(vm)
                SettingsPage.Content -> ZenkaiContentPage(vm, isAdult, nsfwEnabled, onNsfwChange)
                SettingsPage.Cloud -> ZenkaiCloudPage(vm, formatLastSync, actions)
                SettingsPage.About -> ZenkaiAboutPage(actions)
                null -> Unit
            }
            }
        }
    }
}

// ───────────────────────── hub ─────────────────────────

@Composable
private fun ZenkaiSettingsHub(
    vm: MainViewModel,
    avatarUrl: String,
    query: String,
    onQuery: (String) -> Unit,
    hasServerUpdates: Boolean,
    enabledPlugins: Int,
    actions: ZenkaiSettingsActions,
    onOpen: (SettingsPage) -> Unit,
) {
    val c = zkColors
    val login = vm.authState as? AuthState.LoggedIn
    val discordAccount by com.nyyrox.aniverse.data.discord.DiscordAccountManager.accountState.collectAsState()

    if (query.isBlank()) ZenkaiProfileHeader(vm, avatarUrl, actions)

    Row(
        Modifier.fillMaxWidth().zkEnter(1).clip(CircleShape).background(c.card)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = c.muted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (query.isEmpty()) Text("Search settings", color = c.muted, fontSize = 15.sp)
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = TextStyle(color = c.ink, fontSize = 15.sp),
                cursorBrush = SolidColor(c.ink), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(Icons.Default.Close, "Clear search", tint = c.muted, modifier = Modifier.size(20.dp).zkPressable { onQuery("") })
        }
    }

    val appearance = ZenkaiSettingsEntry("Appearance", "Colours, language, haptics, reduce motion", Icons.Default.Palette, "language locale hindi japanese spanish arabic french portuguese indonesian color accent haptics vibration intensity strength reduce motion") { onOpen(SettingsPage.Appearance) }
    val playback = ZenkaiSettingsEntry("Playback", "Audio, quality, skip", Icons.Default.PlayCircle, "sub dub server autoplay intro outro filler preview resolution") { onOpen(SettingsPage.Playback) }
    val content = ZenkaiSettingsEntry("Content & privacy", "Anime Mode, watchlist, 18+", Icons.Default.Shield, "nsfw public private movies") { onOpen(SettingsPage.Content) }
    val downloads = ZenkaiSettingsEntry("Download settings", "Storage, quality, Wi-Fi rules", Icons.Default.Tune, "offline location", actions.downloads)
    val files = ZenkaiSettingsEntry("Downloads", "Offline episodes and queue", Icons.Default.Download, "offline saved") { actions.navigate("downloads") }
    val cloud = ZenkaiSettingsEntry("Cloud & sync", "Backup, restore, sign out", Icons.Default.Cloud, "account login push pull") { onOpen(SettingsPage.Cloud) }
    val anilist = ZenkaiSettingsEntry("AniList", vm.aniListAccount?.let { "Connected as ${it.username}" } ?: "Track your progress", Icons.Default.Sync, "tracker connect", actions.aniList)
    val discord = ZenkaiSettingsEntry("Discord Rich Presence", discordAccount?.let { "Logged in as @${it.username}" } ?: "Show what you are watching", Icons.Default.SportsEsports, "rpc status", actions.discord)
    val messages = ZenkaiSettingsEntry("Messages", "Direct messages", Icons.Default.Email, "chat dm") { actions.navigate("messages") }
    val servers = ZenkaiSettingsEntry("Servers", if (hasServerUpdates) "Update available" else "Source extensions", Icons.Default.Dns, "extensions", actions.servers)
    val plugins = ZenkaiSettingsEntry("Plugins", "$enabledPlugins active", Icons.Default.Build, "repos tokens cloudstream", actions.plugins)
    val proxy = ZenkaiSettingsEntry("Wi-Fi Proxy & Cast", "LAN sharing and Chromecast", Icons.Default.Cast, "tv", actions.wifiProxy)
    val companion = ZenkaiSettingsEntry("AI companion", "Personality and look", Icons.Default.AutoAwesome, "zenka chatbot") { actions.navigate("zenka_ai_settings") }
    val setup = ZenkaiSettingsEntry("Setup & tour", "Run onboarding again", Icons.Default.RocketLaunch, "languages country name", actions.setup)
    val about = ZenkaiSettingsEntry("About", "Updates, credits, community", Icons.Default.Info, "version beta release discord telegram disclaimer") { onOpen(SettingsPage.About) }

    fun route(title: String, sub: String, icon: ImageVector, to: String) =
        ZenkaiSettingsEntry(title, sub, icon, to) { actions.navigate(to) }
    val library = route("Saved library", "Watchlist, bookmarks and history", Icons.Default.Bookmark, "library")
    val airing = route("Airing schedule", "Release calendar and countdowns", Icons.Default.Schedule, "airing")
    val wrapped = route("Wrapped", "Your year in review", Icons.Default.DateRange, "wrapped")
    val party = route("Watch together", "Synced watching with chat", Icons.Default.Groups, "party")
    val lounge = route("Lounge", "Global chat and reactions", Icons.Default.Forum, "community")
    val assistant = route("Zenka AI", "Your anime assistant", Icons.Default.AutoAwesome, "zenka_ai")
    val ascension = route("Ascension and ranks", "Level up by watching", Icons.Default.Star, "ascension")
    val wallet = route("Wallet", "${com.nyyrox.aniverse.data.economy.WalletRepository.getCachedBalance(LocalContext.current)} ZC", Icons.Default.AccountBalanceWallet, "wallet")
    val threads = ZenkaiSettingsEntry("Thread decorations", "Hub post frames", Icons.Default.Style, "customize") { actions.customize(5) }

    if (query.isNotBlank()) {
        val q = query.trim()
        val hits = listOf(library, files, airing, wrapped, party, lounge, messages, assistant, ascension, wallet, threads, appearance, playback, content, downloads, cloud, anilist, discord, servers, plugins, proxy, companion, setup, about)
            .filter { "${it.title} ${it.subtitle} ${it.keywords}".contains(q, ignoreCase = true) }
        if (hits.isEmpty()) Text("Nothing matches \"$q\"", color = c.muted, modifier = Modifier.padding(8.dp))
        else ZkGroup { hits.forEach { ZkRow(it.icon, it.title, it.subtitle, onClick = it.open) } }
        return
    }

    val activeWorld by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.activeWorldMode.collectAsState()
    val extensionOnly by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.extensionOnlyMode.collectAsState()
    val ctx = LocalContext.current

    if (query.isBlank()) {
        val currentLang = com.nyyrox.aniverse.util.ZenkaiLocaleManager.currentLanguageCode
        val activeOpt = com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages
            .firstOrNull { it.code == currentLang }
            ?: com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages.first()
        var showQuickLang by remember { mutableStateOf(false) }
        ZkGroup(Modifier.zkEnter(1)) {
            ZkRow(
                icon = Icons.Default.Language,
                title = "App language",
                subtitle = "${activeOpt.nativeName} · ${activeOpt.englishName}",
                onClick = { showQuickLang = true },
            )
            ZkRow(
                icon = Icons.Default.Extension,
                title = "Extension-Only Mode",
                subtitle = if (extensionOnly) "ON · Using installed extensions only" else "OFF · Built-in sources + extensions",
                onClick = {
                    com.nyyrox.aniverse.data.config.ZenkaiPluginManager.setExtensionOnlyMode(ctx, !extensionOnly)
                },
            )
        }
        if (showQuickLang) {
            AlertDialog(
                onDismissRequest = { showQuickLang = false },
                containerColor = androidx.compose.ui.graphics.Color(0xFF101014),
                titleContentColor = androidx.compose.ui.graphics.Color.White,
                textContentColor = androidx.compose.ui.graphics.Color(0xCCFFFFFF),
                title = { Text("Choose App Language", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages.forEach { opt ->
                            val selected = opt.code == currentLang
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) androidx.compose.ui.graphics.Color(0x1EFFFFFF) else androidx.compose.ui.graphics.Color(0xFF0A0A0E))
                                    .border(1.dp, if (selected) androidx.compose.ui.graphics.Color(0xAAFFFFFF) else androidx.compose.ui.graphics.Color(0x1AFFFFFF), RoundedCornerShape(12.dp))
                                    .clickable {
                                        showQuickLang = false
                                        com.nyyrox.aniverse.util.ZenkaiLocaleManager.setLanguage(ctx, opt.code)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(opt.nativeName, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(opt.englishName, color = androidx.compose.ui.graphics.Color(0x99FFFFFF), fontSize = 12.sp)
                                }
                                if (selected) {
                                    Icon(Icons.Default.Check, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showQuickLang = false }) { Text("Close", color = androidx.compose.ui.graphics.Color.White) } },
            )
        }
    }

    ZenkaiSettingsSection("Your library", listOf(library, files, airing, wrapped), 2)
    ZenkaiSettingsSection("Social", listOf(party, lounge, messages, assistant), 3)
    ZenkaiSettingsSection("Rewards and style", listOf(ascension, wallet, threads), 4)
    ZenkaiSettingsSection("Preferences", listOf(appearance, playback, content, downloads, cloud), 5)
    ZkSectionTitle("Feedback & motion", Modifier.zkEnter(5))
    ZenkaiFeedbackAndMotionGroup(Modifier.zkEnter(5))
    ZenkaiSettingsSection("Connections", listOf(anilist, discord), 6)
    ZenkaiSettingsSection("Sources", listOf(servers, plugins, proxy), 7)
    ZenkaiSettingsSection("App", listOf(companion, setup, about), 8)
}

@Composable
private fun ZenkaiSettingsSection(title: String, entries: List<ZenkaiSettingsEntry>, order: Int) {
    ZkSectionTitle(title, Modifier.zkEnter(order))
    ZkGroup(Modifier.zkEnter(order)) {
        entries.forEach { ZkRow(it.icon, it.title, it.subtitle, onClick = it.open) }
    }
}

// ───────────────────────── pages ─────────────────────────

@Composable
private fun ZenkaiFeedbackAndMotionGroup(modifier: Modifier = Modifier) {
    var lastNonZeroHaptics by remember {
        mutableIntStateOf(com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level.takeIf { it > 0 } ?: 2)
    }
    val hapticsEnabled = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level > 0
    val reduceMotion = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.reduceMotion
    ZkGroup(modifier) {
        ZkSwitchRow(
            Icons.Default.Vibration,
            "Haptics",
            if (hapticsEnabled) "Tactile feedback enabled" else "All app & player vibrations off",
            hapticsEnabled,
        ) { enabled ->
            if (enabled) {
                com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.set(lastNonZeroHaptics.coerceIn(1, 3))
            } else {
                if (com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level > 0) {
                    lastNonZeroHaptics = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level
                }
                com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.set(0)
            }
        }
        if (hapticsEnabled) {
            ZkChoiceRow(
                Icons.Default.Vibration,
                "Haptic intensity",
                "Vibration strength for taps and player controls",
                listOf(1 to "Light", 2 to "Medium", 3 to "Strong"),
                com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level.coerceIn(1, 3),
            ) {
                lastNonZeroHaptics = it
                com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.set(it)
            }
        }
        ZkSwitchRow(
            Icons.Default.Speed,
            "Reduce motion",
            "Minimize heavy animations, parallax, and transitions",
            reduceMotion,
        ) {
            com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.updateReduceMotion(it)
        }
    }
}

@Composable
private fun ZenkaiAppearancePage(vm: MainViewModel) {
    val ctx = LocalContext.current
    val currentLang = com.nyyrox.aniverse.util.ZenkaiLocaleManager.currentLanguageCode
    val activeOption = com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages
        .firstOrNull { it.code == currentLang }
        ?: com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages.first()
    var showLanguageDialog by remember { mutableStateOf(false) }

    ZkSectionTitle("App language", Modifier.zkEnter(0))
    ZkGroup(Modifier.zkEnter(0)) {
        ZkRow(
            icon = Icons.Default.Language,
            title = "Language",
            subtitle = "${activeOption.nativeName} · ${activeOption.englishName}",
            onClick = { showLanguageDialog = true },
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = androidx.compose.ui.graphics.Color(0xFF101014),
            titleContentColor = androidx.compose.ui.graphics.Color.White,
            textContentColor = androidx.compose.ui.graphics.Color(0xCCFFFFFF),
            title = {
                Text(
                    "Choose App Language",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.nyyrox.aniverse.util.ZenkaiLocaleManager.supportedLanguages.forEach { opt ->
                        val selected = opt.code == currentLang
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) androidx.compose.ui.graphics.Color(0x1EFFFFFF)
                                    else androidx.compose.ui.graphics.Color(0xFF0A0A0E)
                                )
                                .border(
                                    1.dp,
                                    if (selected) androidx.compose.ui.graphics.Color(0xAAFFFFFF)
                                    else androidx.compose.ui.graphics.Color(0x1AFFFFFF),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    showLanguageDialog = false
                                    com.nyyrox.aniverse.util.ZenkaiLocaleManager.setLanguage(ctx, opt.code)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    opt.nativeName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = androidx.compose.ui.graphics.Color.White,
                                )
                                Text(
                                    opt.englishName,
                                    fontSize = 11.5.sp,
                                    color = androidx.compose.ui.graphics.Color(0x88FFFFFF),
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = androidx.compose.ui.graphics.Color.White)
                }
            },
        )
    }
    ZenkaiFeedbackAndMotionGroup(Modifier.zkEnter(1))
    ZkSectionTitle("Accent colours", Modifier.zkEnter(1))
    ZkGroup(Modifier.zkEnter(2)) {
        ZkBlock {
            Text(
                "Used by player controls, Lounge, Ascension and extensions. OLED Stealth keeps it monochrome.",
                color = zkColors.muted, fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(12.dp))
            ZenkaiThemeColorPicker(
                settings = vm.themeSettings,
                onSelectPreset = { vm.setTheme(it) },
                onSelectCustomColors = { primary, secondary -> vm.setCustomThemeColors(primary, secondary) },
            )
        }
    }
}

@Composable
private fun ZenkaiPlaybackPage(vm: MainViewModel) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val storage = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var audio by remember { mutableStateOf(prefs.getString("pref_audio", "sub") ?: "sub") }
    var quality by remember { mutableStateOf(prefs.getString("pref_quality", "") ?: "") }
    var autoPlay by remember { mutableStateOf(prefs.getBoolean("auto_play_next", true)) }
    var preview by remember { mutableStateOf(storage.isNextEpisodePreviewEnabled()) }
    var autoSkip by remember { mutableStateOf(prefs.getBoolean("auto_skip_intro_outro", true)) }
    var skipFiller by remember { mutableStateOf(prefs.getBoolean("pref_skip_filler", false)) }

    ZkSectionTitle("Stream", Modifier.zkEnter(0))
    ZkGroup(Modifier.zkEnter(1)) {
        ZkChoiceRow(
            Icons.Default.GraphicEq, "Default audio", "For multi-audio streams",
            listOf("sub" to "SUB", "dub" to "DUB"), audio.lowercase(),
        ) { audio = it; prefs.edit().putString("pref_audio", it).apply() }
        ZkChoiceRow(
            Icons.Default.HighQuality, "Preferred quality", "Video resolution",
            listOf("" to "Auto", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p"), quality,
        ) { quality = it; prefs.edit().putString("pref_quality", it).apply() }
        ZkChoiceRow(
            Icons.Default.Dns, "Preferred server", "Default playback source",
            listOf("megaplay" to "MegaPlay", "acdn" to "ACDN", "direct" to "Direct", "animesalt" to "Salt"),
            vm.preferredServerId?.ifBlank { "megaplay" } ?: "megaplay",
        ) { vm.setPreferredServer(it) }
    }

    ZkSectionTitle("Episodes", Modifier.zkEnter(2))
    ZkGroup(Modifier.zkEnter(3)) {
        ZkSwitchRow(Icons.Default.SkipNext, "Autoplay next episode", "Plays the next one when this ends", autoPlay) {
            autoPlay = it; prefs.edit().putBoolean("auto_play_next", it).apply()
        }
        ZkSwitchRow(Icons.Default.Preview, "Next episode preview", "Compact popup 11s before the end", preview) {
            preview = it; storage.setNextEpisodePreviewEnabled(it)
        }
        ZkSwitchRow(Icons.Default.FastForward, "Auto-skip intro & outro", "Skips openings and endings", autoSkip) {
            autoSkip = it; prefs.edit().putBoolean("auto_skip_intro_outro", it).apply()
        }
        ZkSwitchRow(Icons.Default.FilterAlt, "Skip filler episodes", "Jumps over non-canon episodes", skipFiller) {
            skipFiller = it; prefs.edit().putBoolean("pref_skip_filler", it).apply()
        }
    }
}

@Composable
private fun ZenkaiContentPage(vm: MainViewModel, isAdult: Boolean, nsfwEnabled: Boolean, onNsfwChange: (Boolean) -> Unit) {
    val profile = vm.userProfile
    val loggedIn = vm.authState is AuthState.LoggedIn
    ZkSectionTitle("Library", Modifier.zkEnter(0))
    ZkGroup(Modifier.zkEnter(1)) {
        ZkSwitchRow(Icons.Default.Animation, "Anime Mode", "Only Anime, Manga & Light Novels", vm.isAnimeOnlyMode) {
            vm.updateAnimeOnlyMode(it)
        }
        ZkChoiceRow(
            Icons.Default.Visibility, "Watchlist visibility",
            if (profile.isWatchlistPrivate) "Only you can see it" else "Anyone can see it on your profile",
            listOf(false to "Public", true to "Private"), profile.isWatchlistPrivate,
        ) { vm.saveProfileCustomization(profile.copy(isWatchlistPrivate = it)) }
    }
    ZkSectionTitle("Mature content", Modifier.zkEnter(2))
    ZkGroup(Modifier.zkEnter(3)) {
        ZkChoiceRow(
            Icons.Default.Lock, "NSFW content (18+)",
            when {
                !loggedIn -> "Sign in and confirm you are 18+ to manage this"
                !isAdult -> "Locked. You must be 18 or older."
                nsfwEnabled -> "18+ posts, moments and extensions are visible"
                else -> "18+ posts, moments and extensions are hidden"
            },
            listOf(false to "Off", true to "On"), nsfwEnabled, enabled = isAdult,
        ) { onNsfwChange(it) }
    }
}

@Composable
private fun ZenkaiCloudPage(vm: MainViewModel, formatLastSync: (Long?) -> String, actions: ZenkaiSettingsActions) {
    val context = LocalContext.current
    val haptics = rememberZkHaptics()
    val login = vm.authState as? AuthState.LoggedIn
    if (login == null) {
        ZkGroup(Modifier.zkEnter(0)) {
            ZkRow(Icons.Default.Cloud, "Sign in to Cloud Sync", "Back up history, bookmarks and continue watching", onClick = actions.login)
        }
        return
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    ZkGroup(Modifier.zkEnter(0)) {
        ZkRow(
            Icons.Default.CloudDone,
            login.email ?: vm.userProfile.username.ifBlank { "Cloud connected" },
            if (vm.isCloudSyncing) "Syncing..." else "Last synced: ${formatLastSync(vm.lastCloudSyncTime)}",
        )
        ZkRow(Icons.Default.CloudUpload, "Push to cloud", "Upload this device's data", enabled = !vm.isCloudSyncing, onClick = {
            vm.pushToCloud { ok ->
                if (!ok) haptics.reject()
                toast(if (ok) "Synced to Cloud successfully" else "Sync failed")
            }
        })
        ZkRow(Icons.Default.CloudDownload, "Pull from cloud", "Restore your cloud backup", enabled = !vm.isCloudSyncing, onClick = {
            vm.pullFromCloud { ok ->
                if (!ok) haptics.reject()
                toast(if (ok) "Restored from Cloud" else "Cloud sync failed")
            }
        })
    }
    ZkGroup(Modifier.zkEnter(1)) {
        ZkRow(Icons.AutoMirrored.Filled.Logout, "Sign out", "Your cloud backup stays safe", onClick = {
            com.nyyrox.aniverse.data.economy.WalletRepository.clearCache(context)
            com.nyyrox.aniverse.data.cosmetics.CosmeticRepository.clearCache(context)
            vm.signOut()
            toast("Signed out")
        })
    }
    if (vm.aniListAccount != null) {
        ZkSectionTitle("AniList", Modifier.zkEnter(2))
        ZkGroup(Modifier.zkEnter(3)) {
            ZkRow(Icons.Default.Sync, "Sync AniList now", "Pull your latest progress", onClick = {
                vm.syncTrackers { res -> toast("AniList synced (${res.totalPulled} items)") }
            })
        }
    }
}

@Composable
private fun ZenkaiAboutPage(actions: ZenkaiSettingsActions) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = zkColors
    var beta by remember { mutableStateOf(com.nyyrox.aniverse.data.StorageManager(context).isBetaUpdatesEnabled()) }
    var checking by remember { mutableStateOf(false) }
    val version = com.nyyrox.aniverse.BuildConfig.VERSION_NAME

    fun openLink(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxWidth().zkEnter(0).clip(RoundedCornerShape(25.dp)).background(c.card).padding(22.dp)) {
        Text("version", color = c.muted, fontSize = 14.sp)
        Text(version, color = c.ink, fontSize = 44.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text("Build ${com.nyyrox.aniverse.BuildConfig.VERSION_CODE} · Android native", color = c.muted, fontSize = 12.5.sp)
    }

    ZkGroup(Modifier.zkEnter(1)) {
        ZkRow(Icons.Default.SystemUpdate, if (checking) "Checking..." else "Check for update", null, enabled = !checking, onClick = {
            checking = true
            scope.launch {
                val release = com.nyyrox.aniverse.data.update.GithubReleaseExtractor.fetchLatestRelease(
                    context = context, forceRefresh = true, includeBeta = beta,
                )
                checking = false
                if (release != null && isNewerVersion(release.tag, version)) actions.updateFound(release)
                else Toast.makeText(context, "Zenkai v$version is up to date", Toast.LENGTH_SHORT).show()
            }
        })
        ZkRow(Icons.Default.Description, "Release notes", null, onClick = actions.changelogs)
        ZkSwitchRow(Icons.Default.Science, "Beta release channel", "Get pre-releases and their notes", beta) {
            beta = it
            com.nyyrox.aniverse.data.StorageManager(context).setBetaUpdatesEnabled(it)
        }
    }

    ZkSectionTitle("Community", Modifier.zkEnter(2))
    ZkGroup(Modifier.zkEnter(3)) {
        ZkRow(Icons.Default.Forum, "Discord", "Chat, watch parties and support", onClick = { openLink("https://discord.gg/VXPfuDn3Qk") })
        ZkRow(Icons.AutoMirrored.Filled.Send, "Telegram", "Announcements and releases", onClick = { openLink("https://t.me/StreamverseOfc") })
    }

    ZkSectionTitle("Legal", Modifier.zkEnter(4))
    ZkGroup(Modifier.zkEnter(5)) {
        ZkBlock {
            Text("Disclaimer", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                "Zenkai does not host, upload or store any video, novel text or manga images. Streams, chapters and pages are provided by third-party services. All titles, artwork and trademarks belong to their respective owners.",
                color = c.muted, fontSize = 12.5.sp, lineHeight = 18.sp,
            )
        }
        ZkBlock {
            Text("Data & credits", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                "Anime data from AniList & MyAnimeList (via Jikan); filler information from AnimeFillerList; artwork and episode details from TMDB. Avatar frames from SillyTavern-AvatarDecorations collection.",
                color = c.muted, fontSize = 12.5.sp, lineHeight = 18.sp,
            )
        }
    }
}
