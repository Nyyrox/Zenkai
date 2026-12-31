package com.nyyrox.aniverse.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui.components.ZkSwitch
import com.nyyrox.aniverse.ui.components.rememberZkHaptics
import com.nyyrox.aniverse.ui.components.zkColors
import com.nyyrox.aniverse.data.music.DlStatus
import com.nyyrox.aniverse.data.music.DownloadRepository
import com.nyyrox.aniverse.data.music.AudioEffectMode
import com.nyyrox.aniverse.data.music.AudioSource
import com.nyyrox.aniverse.data.music.EqPreset
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.MusicFlag
import com.nyyrox.aniverse.data.music.MusicPlayerDesign
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.data.music.on
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val SettingsFont = FontFamily(androidx.compose.ui.text.font.Font(R.font.outfit))
private val Ease = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

private enum class Page(val title: String, val icon: ImageVector, val blurb: String) {
    Equaliser("Equaliser & Audio FX", Icons.Rounded.GraphicEq, "5-band EQ, 8D Audio, Slowed + Reverb, Nightcore & more"),
    Downloads("Downloads", Icons.Rounded.Download, "Offline songs, Wi-Fi only"),
    Playback("Playback", Icons.Rounded.PlayCircleOutline, "Speed, sleep timer, skip silence"),
    Content("Content Preferences", Icons.Rounded.Tune, "What shows on Home"),
    Appearance("Appearance", Icons.Rounded.Palette, "5 player designs and lyrics"),
    Performance("Performance", Icons.Rounded.Speed, "Smoother on slower phones"),
    Storage("Storage", Icons.Rounded.Storage, "Downloads and history"),
    Network("Network", Icons.Rounded.SignalCellularAlt, "Audio quality on Wi-Fi / data"),
}

/** One searchable row. [content] draws itself so every row type can live in one list. */
private class Setting(
    val title: String,
    val desc: String?,
    val content: @Composable () -> Unit,
)

// ───────────────────────────── entry point ─────────────────────────────

@Composable
internal fun MusicSettingsScreen(onDismiss: () -> Unit) {
    var pageName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val page = pageName?.let { n -> Page.values().firstOrNull { it.name == n } }

    Dialog(
        onDismissRequest = { if (page != null) pageName = null else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = zkColors.bg) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ if (page != null) pageName = null else onDismiss() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                    Text(
                        page?.title ?: "Music settings",
                        fontFamily = SettingsFont, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }

                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = targetState != null
                        (slideInHorizontally(tween(500, easing = Ease)) { if (forward) it / 4 else -it / 4 } + androidx.compose.animation.scaleIn(tween(500), initialScale = 0.94f) + fadeIn(tween(380))) togetherWith
                            (slideOutHorizontally(tween(450, easing = Ease)) { if (forward) -it / 6 else it / 6 } + androidx.compose.animation.scaleOut(tween(450), targetScale = 0.9f) + fadeOut(tween(260)))
                    },
                    label = "settingsPage",
                    modifier = Modifier.weight(1f),
                ) { p ->
                    if (p == null) RootPage(query, { query = it }) { pageName = it.name }
                    else PageBody(p)
                }
            }
        }
    }
}

// ───────────────────────────── root list + search ─────────────────────────────

@Composable
private fun RootPage(query: String, onQuery: (String) -> Unit, open: (Page) -> Unit) {
    val all = Page.values().flatMap { p -> settingsFor(p).map { p to it } }
    val hits = remember(query) { query.trim() }.let { q ->
        if (q.isEmpty()) emptyList() else all.filter { (_, s) ->
            s.title.contains(q, true) || (s.desc?.contains(q, true) == true)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(Icons.Rounded.Close, "Clear") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        }
        if (query.isNotBlank()) {
            item {
                if (hits.isEmpty()) Text("No settings match “$query”", Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else SettingsCard { hits.forEachIndexed { i, (p, s) ->
                    if (i > 0) RowDivider()
                    Text(p.title, Modifier.padding(start = 20.dp, top = 10.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    s.content()
                } }
            }
        } else {
            item {
                SettingsCard {
                    Page.values().forEachIndexed { i, p ->
                        if (i > 0) RowDivider()
                        NavRow(p.icon, p.title, p.blurb) { open(p) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageBody(page: Page) {
    val items = settingsFor(page)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (page == Page.Downloads) item { DownloadSummary() }
        item { SettingsCard { items.forEachIndexed { i, s -> if (i > 0) RowDivider(); s.content() } } }
        if (page == Page.Downloads) downloadList(this)
    }
}

// ───────────────────────────── page contents ─────────────────────────────

@Composable
private fun settingsFor(page: Page): List<Setting> = when (page) {
    Page.Equaliser -> listOf(
        Setting("Audio FX Mode", "Normal, Slowed + Reverb, Speed Up", { AudioFxCard() }),
        Setting("5-Band Equaliser", "Presets and custom frequency bands", { EqualiserCard() }),
        Setting("Live Audio Details", "Codec, sample rate, channels & bitrate", { AudioDetailsCard() }),
    )
    Page.Downloads -> listOf(
        flagSetting(Icons.Rounded.Wifi, "Download over Wi-Fi only", "Pause downloads on mobile data", MusicFlag.DownloadWifiOnly),
        flagSetting(Icons.Rounded.CloudDownload, "Auto-download on Wi-Fi", "Automatically save songs you play while on Wi-Fi", MusicFlag.AutoDownloadWifi),
        flagSetting(Icons.Rounded.OfflinePin, "Smart offline playback", "Prefer downloaded local audio whenever available", MusicFlag.SmartOfflinePlayback),
    )
    Page.Playback -> listOf(
        Setting("Audio FX Mode", "Normal, Slowed + Reverb, Speed Up", { AudioFxCard() }),
        Setting("Sleep timer", "Stop playback after a while", { SleepRow() }),
        Setting("Playback speed", "0.5x – 2x", { SpeedRow() }),
        flagSetting(Icons.Rounded.GraphicEq, "Skip silence", "Jump over quiet gaps in tracks", MusicFlag.SkipSilence),
        flagSetting(Icons.Rounded.Restore, "Remember queue", "Restore your queue when the app reopens", MusicFlag.PersistentQueue),
        flagSetting(Icons.Rounded.SkipNext, "Skip unavailable songs", "Move on when a track cannot play", MusicFlag.SkipOnError),
        flagSetting(Icons.Rounded.Explicit, "No explicit in autoplay", "Keep explicit songs out of suggestions", MusicFlag.HideExplicit),
        Setting("Auto-play similar tracks", "Queue related songs when playing a single track", {
            val on = playerSlice { it.autoPlayRelated }
            SwitchRow(Icons.Rounded.AutoAwesome, "Auto-play similar tracks", "Queue related songs when playing a single track", on) { MusicRepository.setAutoPlayRelated(it) }
        }),
    )
    Page.Content -> listOf(
        flagSetting(Icons.Rounded.History, "Hide Recents", "Remove Continue Listening from Home", MusicFlag.HideRecents),
        flagSetting(Icons.Rounded.Person, "Hide Top Songs", "Remove your most-played artist shelf", MusicFlag.HideContinueArtist),
        flagSetting(Icons.Rounded.VisibilityOff, "Hide Category Chips", "Remove the mood / genre chips", MusicFlag.HideCategoryChips),
        flagSetting(Icons.Rounded.GridView, "Square thumbnails", "Show song art as squares", MusicFlag.SquareThumbnails),
    )
    Page.Appearance -> listOf(
        Setting("Player Design", "Choose from 4 player layouts", { PlayerDesignCard() }),
        flagSetting(Icons.Rounded.Fullscreen, "Full-screen cover art", "Run the cover to the edges of the player", MusicFlag.FullScreenCover),
        flagSetting(Icons.Rounded.Timer, "Show total duration", "Full length instead of time remaining", MusicFlag.ShowTotalDuration),
        flagSetting(Icons.Rounded.Lyrics, "Hide lyrics preview", "Hide the lyric line on the player screen", MusicFlag.HideLyricsPreview),
        Setting("Beat & motion effects", "Poster pulse and ambient motion", {
            val on = playerSlice { it.extraMotionEffects }
            SwitchRow(Icons.Rounded.Animation, "Beat & motion effects", "Poster pulse and ambient motion", on) { MusicRepository.setExtraMotionEffects(it) }
        }),
        flagSetting(Icons.Rounded.BlurOn, "Blurred backdrop", "Blur the cover behind the player", MusicFlag.BlurBackdrop),
    )
    Page.Performance -> listOf(
        flagSetting(Icons.Rounded.Speed, "Reduce motion", "Turns off beat pulse and shaking — fewer frames to draw", MusicFlag.ReduceMotion),
        flagSetting(Icons.Rounded.Bolt, "Light backdrop", "Skip the blur completely (best for low-end phones)", MusicFlag.LightBackdrop),
    )
    Page.Storage -> listOf(
        Setting("Downloaded music", "Size on this device", { StorageRow() }),
        Setting("Clear downloads", "Delete every offline song", { ClearDownloadsRow() }),
        Setting("Clear listening history", "Resets Continue Listening and Top Artist", {
            ActionRow(Icons.Rounded.DeleteOutline, "Clear listening history", "Resets Continue Listening and Top Artist", danger = true) { MusicRepository.clearHistory() }
        }),
    )
    Page.Network -> listOf(
        Setting("On Wi-Fi", "Audio quality", {
            val q = playerSlice { it.audioQuality }
            QualityRow(Icons.Rounded.Wifi, "On Wi-Fi", q) { MusicRepository.setAudioQuality(it) }
        }),
        Setting("On mobile data", "Audio quality", {
            val q = playerSlice { it.mobileQuality }
            QualityRow(Icons.Rounded.SignalCellularAlt, "On mobile data", q) { MusicRepository.setMobileQuality(it) }
        }),
        Setting("Source priority", "Top source plays first with auto fallback", {
            SourcePriorityCard()
        }),
    )
}

private fun flagSetting(icon: ImageVector, title: String, desc: String, flag: MusicFlag) = Setting(title, desc) {
    val on = playerSlice { it.on(flag) }
    SwitchRow(icon, title, desc, on) { MusicRepository.setFlag(flag, it) }
}

// ───────────────────────────── row widgets ─────────────────────────────

@Composable
private fun SourcePriorityCard() {
    val priority = playerSlice { it.sourcePriority }
    val monoActive by MonochromeSessionManager.hasValidSession.collectAsState()
    var showVerifySheet by remember { mutableStateOf(false) }

    if (showVerifySheet) {
        MonochromeVerifySheet(onDismiss = { showVerifySheet = false })
    }

    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Source priority", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Top source plays first; falls back automatically on error",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { MusicRepository.resetAudioSourcePriority() }) {
                Text("Reset", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        priority.forEachIndexed { idx, src ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${idx + 1}.",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(24.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(src.label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text(src.qualityTag, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (src == AudioSource.MONOCHROME) {
                    TextButton(
                        onClick = { showVerifySheet = true },
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Text(
                            text = if (monoActive) "Active" else "Verify",
                            fontSize = 11.5.sp,
                            color = if (monoActive) androidx.compose.ui.graphics.Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = { MusicRepository.moveAudioSourcePriority(idx, idx - 1) },
                    enabled = idx > 0,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, "Move up", Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { MusicRepository.moveAudioSourcePriority(idx, idx + 1) },
                    enabled = idx < priority.lastIndex,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Move down", Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { enter.animateTo(1f, tween(550)) }
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 48.dp.toPx()
            }
            .clip(RoundedCornerShape(32.dp)).background(zkColors.card),
        content = content,
    )
}

@Composable
private fun RowDivider() = HorizontalDivider(thickness = 4.dp, color = zkColors.bg)

/** Gentle press-in so every row feels alive; the scale is read in the draw phase only. */
@Composable
private fun Modifier.settingsPressable(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "press")
    val haptics = rememberZkHaptics()
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = src, indication = null) { haptics.tap(); onClick() }
}

@Composable
private fun IconBadge(icon: ImageVector, tint: androidx.compose.ui.graphics.Color = zkColors.ink) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (tint == zkColors.ink) MaterialTheme.colorScheme.onPrimaryContainer else tint)
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, sub: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().settingsPressable(onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().settingsPressable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (desc != null) Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ZkSwitch(checked, onChange)
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, desc: String?, danger: Boolean = false, onClick: () -> Unit) {
    val c = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().settingsPressable(onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, c)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (danger) c else MaterialTheme.colorScheme.onSurface)
            if (desc != null) Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChipsRow(icon: ImageVector, title: String, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Text(title, Modifier.padding(start = 14.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun SleepRow() {
    val rem = playerSlice { it.sleepTimerRemainingSec }
    ChipsRow(Icons.Rounded.Bedtime, "Sleep timer") {
        listOf<Int?>(null, 15, 30, 45, 60).forEach { mins ->
            val active = if (mins == null) rem == null else rem != null && kotlin.math.abs(rem / 60 - mins) <= 1
            FilterChip(active, { MusicRepository.setSleepTimerMinutes(mins) }, {
                Text(if (mins != null && active && rem != null) "${(rem + 59) / 60}m left" else mins?.let { "${it}m" } ?: "Off")
            })
        }
    }
}

@Composable
private fun SpeedRow() {
    val speed = playerSlice { it.playbackSpeed }
    ChipsRow(Icons.Rounded.Speed, "Playback speed") {
        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
            FilterChip(kotlin.math.abs(speed - s) < 0.05f, { MusicRepository.setPlaybackSpeed(s) }, { Text("${s}x") })
        }
    }
}

@Composable
private fun QualityRow(icon: ImageVector, title: String, current: AudioQuality, onPick: (AudioQuality) -> Unit) {
    val labels = mapOf(
        AudioQuality.AUTO to "Auto", AudioQuality.HIGH to "Lossless / highest",
        AudioQuality.LOW to "Data saver", AudioQuality.MP4 to "M4A",
    )
    ChipsRow(icon, title) {
        AudioQuality.values().forEach { q -> FilterChip(q == current, { onPick(q) }, { Text(labels[q] ?: q.name) }) }
    }
}

// ───────────────────────────── downloads ─────────────────────────────

@Composable
private fun downloadTotals(): Pair<Int, Long> {
    val flow = remember {
        DownloadRepository.state.map { m ->
            val done = m.values.filter { it.status == DlStatus.DONE }
            done.size to done.sumOf { it.bytes }
        }.distinctUntilChanged()
    }
    val v by flow.collectAsState(initial = 0 to 0L)
    return v
}

private fun fmtBytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.1f MB".format(b / (1L shl 20).toDouble())
    b >= 1L shl 10 -> "%.0f KB".format(b / (1L shl 10).toDouble())
    else -> "$b B"
}

@Composable
private fun DownloadSummary() {
    val (count, bytes) = downloadTotals()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.DownloadForOffline, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.padding(start = 14.dp)) {
            Text("$count ${if (count == 1) "song" else "songs"} offline", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(fmtBytes(bytes), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun downloadList(scope: androidx.compose.foundation.lazy.LazyListScope) {
    scope.item {
        val songs = remember { DownloadRepository.state.map { m -> m.values.map { it.song } }.distinctUntilChanged() }
            .collectAsState(initial = DownloadRepository.state.value.values.map { it.song }).value
        if (songs.isEmpty()) {
            Text(
                "Nothing downloaded yet. Tap the download arrow on any song or in the player.",
                Modifier.fillMaxWidth().padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
            )
        } else {
            SettingsCard { songs.forEachIndexed { i, s ->
                if (i > 0) RowDivider()
                DownloadRow(s, songs)
            } }
        }
    }
}

@Composable
private fun DownloadRow(song: SongItem, all: List<SongItem>) {
    val st = downloadStateOf(song.id)
    val done = st?.status == DlStatus.DONE
    Row(
        Modifier.fillMaxWidth().settingsPressable { if (done) MusicRepository.playSong(song, all.filter { downloadedIds().contains(it.id) }) }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(song.thumbnail, Modifier.size(46.dp), RoundedCornerShape(8.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(song.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = when (st?.status) {
                DlStatus.QUEUED -> "Waiting…"
                DlStatus.RUNNING -> "${(st.progress * 100).toInt()}% · ${fmtBytes(st.bytes)}"
                DlStatus.FAILED -> st.error ?: "Failed — tap the icon to retry"
                else -> song.artists.joinToString { it.name }.ifBlank { "Music" } + (st?.bytes?.let { " · ${fmtBytes(it)}" } ?: "")
            }
            Text(sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (st?.status == DlStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (st?.status == DlStatus.RUNNING) {
                val p by animateFloatAsState(st.progress, tween(250), label = "dlp")
                LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp).clip(CircleShape))
            }
        }
        DownloadButton(song)
        if (done) IconButton({ DownloadRepository.remove(song.id) }, Modifier.size(40.dp)) {
            Icon(Icons.Rounded.DeleteOutline, "Delete download", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun downloadedIds(): Set<String> =
    DownloadRepository.state.value.values.filter { it.status == DlStatus.DONE }.map { it.song.id }.toSet()

@Composable
private fun StorageRow() {
    val (count, bytes) = downloadTotals()
    ActionRow(Icons.Rounded.Storage, "Downloaded music", "$count songs · ${fmtBytes(bytes)}") {}
}

@Composable
private fun ClearDownloadsRow() {
    var confirm by remember { mutableStateOf(false) }
    ActionRow(Icons.Rounded.CleaningServices, "Clear downloads", "Delete every offline song", danger = true) { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete all downloads?") },
        text = { Text("Offline songs will be removed from this device. You can download them again anytime.") },
        confirmButton = { TextButton({ DownloadRepository.clearAll(); confirm = false }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
    )
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
private fun PlayerDesignCard() {
    val stored = playerSlice { it.playerDesign }
    val active = if (stored == MusicPlayerDesign.STUDIO || stored == MusicPlayerDesign.IMMERSIVE) MusicPlayerDesign.OBSIDIAN else stored
    val haptics = rememberZkHaptics()
    val options = MusicPlayerDesign.values().filter { it != MusicPlayerDesign.STUDIO && it != MusicPlayerDesign.IMMERSIVE }
    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Player style", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        val thumb = playerValue { it.currentSong?.thumbnail }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(options.size) { i ->
                val design = options[i]
                Surface(
                    onClick = {
                        haptics.tick()
                        MusicRepository.setPlayerDesign(design)
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = if (design == active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                ) {
                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val box = Modifier.size(88.dp)
                        when (design) {
                            MusicPlayerDesign.SLEEVE -> SleeveArt(thumb, design == active, box)
                            MusicPlayerDesign.CASSETTE -> CassetteArt(thumb, design == active, box)
                            MusicPlayerDesign.BLOOM -> BloomArt(thumb, design == active, box)
                            else -> Art(thumb, box, RoundedCornerShape(if (design == MusicPlayerDesign.CANVAS) 4.dp else 18.dp))
                        }
                        Text(design.title, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
        Text(active.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AudioFxCard() {
    val fx = playerSlice { it.audioEffectMode }
    val haptics = rememberZkHaptics()
    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Trending Audio FX", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (fx != AudioEffectMode.NORMAL) {
                Surface(
                    onClick = {
                        haptics.tick()
                        MusicRepository.setAudioEffectMode(AudioEffectMode.NORMAL)
                    },
                    shape = CircleShape,
                    color = zkColors.bg.copy(alpha = 0.75f),
                ) {
                    Text(
                        "Reset",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioEffectMode.values().toList().chunked(2).forEach { rowModes ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowModes.forEach { mode ->
                        val sel = mode == fx
                        Surface(
                            onClick = {
                                haptics.tick()
                                MusicRepository.setAudioEffectMode(mode)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (sel) MaterialTheme.colorScheme.primary else zkColors.bg.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = mode.subtitle,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (rowModes.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun EqualiserCard() {
    val eqOn = playerSlice { it.eqEnabled }
    val preset = playerSlice { it.eqPreset }
    val bands = playerSlice { it.eqBandsMb }
    val haptics = rememberZkHaptics()
    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Equaliser", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(if (eqOn) "${preset.label} active" else "Tap to enable 5-band EQ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ZkSwitch(checked = eqOn, onCheckedChange = {
                haptics.tick()
                MusicRepository.setEqEnabled(it)
            })
        }

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPreset.values().forEach { p ->
                val sel = p == preset && eqOn
                Surface(
                    onClick = {
                        haptics.tick()
                        MusicRepository.selectEqPreset(p)
                    },
                    shape = CircleShape,
                    color = if (sel) MaterialTheme.colorScheme.primary else zkColors.bg.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = p.label,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }

        bandLabels.forEachIndexed { idx, hz ->
            val mb = bands.getOrElse(idx) { 0 }
            val db = mb / 100f
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hz, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(46.dp))
                Slider(
                    value = mb.toFloat(),
                    onValueChange = { MusicRepository.setEqBandLevel(idx, it.toInt()) },
                    valueRange = -1200f..1200f,
                    enabled = eqOn,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = String.format("%+.1fdB", db),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(48.dp),
                )
            }
        }
    }
}

@Composable
internal fun AudioDetailsCard() {
    val details = playerSlice { it.audioDetails }
    val src = playerSlice { it.currentAudioSource }
    val fx = playerSlice { it.audioEffectMode }
    Column(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Audio Output Telemetry", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        val rows = listOf(
            "Source" to (src?.audioSource?.label ?: "Idle"),
            "Codec" to details.codec.ifBlank { src?.audioSource?.qualityTag ?: "—" },
            "Sample Rate" to if (details.sampleRateHz > 0) "${details.sampleRateHz / 1000.0} kHz" else "—",
            "Channels" to if (details.channelCount > 0) "${details.channelCount}ch" else "—",
            "Bitrate" to if (details.bitrateBps > 0) "${details.bitrateBps / 1000} kbps" else "—",
            "Audio FX" to fx.label,
        )
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
