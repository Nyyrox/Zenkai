package com.nyyrox.aniverse.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.download.DownloadPreferences
import com.nyyrox.aniverse.data.download.DownloadStatus
import com.nyyrox.aniverse.data.download.DownloadTaskInfo
import com.nyyrox.aniverse.data.download.DownloadType
import com.nyyrox.aniverse.data.download.DownloadedAnime
import com.nyyrox.aniverse.data.download.DownloadedManga
import com.nyyrox.aniverse.data.download.DownloadedNovel
import com.nyyrox.aniverse.ui.components.iosGlass
import com.nyyrox.aniverse.ui.theme.LocalThemeSettings
import com.nyyrox.aniverse.ui.theme.OttBg
import com.nyyrox.aniverse.ui.theme.OttCardShape
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.ui.theme.OttPrimary
import com.nyyrox.aniverse.ui.theme.OttSecondary
import com.nyyrox.aniverse.ui.theme.OttTextPrimary
import com.nyyrox.aniverse.ui.theme.OttTextSecondary
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer

data class DeleteConfirmationTarget(
    val title: String,
    val subtitle: String,
    val itemType: String,
    val sizeFormatted: String? = null,
    val onConfirm: () -> Unit
)

private enum class DlCategoryTab { ANIME, MOVIES, MANGA, NOVELS }

private val AnimeAccent = Color.White
private val MovieAccent = Color(0xFFD4D4DC)
private val MangaAccent = Color(0xFFA1A1AA)
private val NovelAccent = Color(0xFF71717A)
private val DangerRed = Color(0xFFE57373)
private val MonoObsidian = Color(0xFF09090B)
private val MonoSurface = Color(0xFF111114)
private val MonoRecessed = Color(0xFF0C0C0F)
private val MonoMuted = Color(0xFF8E8E98)
private val MonoSilver = Color(0xFFD4D4DC)
private val ItemPad = Modifier.padding(horizontal = 16.dp)

/**
 * Follows Settings > Liquid Glassmorphism (AGSL glass needs API 33+), same rule as the detail page.
 * Glass is kept for the small header controls; cards are cheap translucent surfaces (on) or solid AMOLED (off).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onPlayAnimeEpisode: (animeId: Int, episode: Int) -> Unit = { _, _ -> },
    onReadNovelChapter: (novelSlug: String, chapterSlug: String) -> Unit = { _, _ -> },
    onReadMangaChapter: (mangaId: String, chapterId: String) -> Unit = { _, _ -> },
    onPlayMovie: (movieId: Int, type: String, season: Int, episode: Int) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val isAnimeOnly = com.nyyrox.aniverse.ui.theme.LocalAnimeOnlyMode.current || vm.isAnimeOnlyMode
    val visibleCategoryTabs = remember(isAnimeOnly) {
        if (isAnimeOnly) listOf(DlCategoryTab.ANIME, DlCategoryTab.MANGA, DlCategoryTab.NOVELS)
        else listOf(DlCategoryTab.ANIME, DlCategoryTab.MOVIES, DlCategoryTab.MANGA, DlCategoryTab.NOVELS)
    }
    var selectedCategory by remember { mutableStateOf(DlCategoryTab.ANIME) }
    LaunchedEffect(isAnimeOnly) {
        if (isAnimeOnly && selectedCategory == DlCategoryTab.MOVIES) {
            selectedCategory = DlCategoryTab.ANIME
        }
    }
    val downloadedAnime by vm.downloadManager.downloadedAnime.collectAsState()
    val downloadedMovies by vm.downloadManager.downloadedMovies.collectAsState()
    val downloadedManga by vm.downloadManager.downloadedManga.collectAsState()
    val downloadedNovels by vm.downloadManager.downloadedNovels.collectAsState()
    val allTasks by vm.downloadManager.tasks.collectAsState()
    val activeTasks = remember(allTasks, isAnimeOnly) {
        allTasks.filter {
            (it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.PAUSED) &&
                (!isAnimeOnly || it.type != DownloadType.MOVIE)
        }
    }
    val failedTasks = remember(allTasks, isAnimeOnly) {
        allTasks.filter {
            it.status == DownloadStatus.FAILED && (!isAnimeOnly || it.type != DownloadType.MOVIE)
        }
    }
    var deleteConfirmation by remember { mutableStateOf<DeleteConfirmationTarget?>(null) }
    var isDownloadingExpanded by remember { mutableStateOf(true) }
    var isFailedExpanded by remember { mutableStateOf(true) }
    LaunchedEffect(failedTasks.size) {
        if (failedTasks.isNotEmpty()) isFailedExpanded = true
    }
    var showDownloadSettingsSheet by remember { mutableStateOf(false) }
    var showWifiProxySheet by remember { mutableStateOf(false) }
    var movieChangeServerTarget by remember { mutableStateOf<DownloadTaskInfo?>(null) }

    val animeBytes = remember(downloadedAnime) { downloadedAnime.sumOf { it.totalSizeBytes } }
    val movieBytes = remember(downloadedMovies) { downloadedMovies.sumOf { it.totalSizeBytes } }
    val mangaBytes = remember(downloadedManga) { downloadedManga.sumOf { it.totalSizeBytes } }
    val novelBytes = remember(downloadedNovels) { downloadedNovels.sumOf { it.totalSizeBytes } }
    val totalItems = downloadedAnime.size + (if (isAnimeOnly) 0 else downloadedMovies.size) + downloadedManga.size + downloadedNovels.size

    val glassOn = LocalThemeSettings.current.isGlassmorphismEnabled && Build.VERSION.SDK_INT >= 33
    val glassLayer = rememberPrismalGlassLayer()
    val backdrop = if (glassOn) glassLayer else null // null = flat AMOLED controls
    val context = LocalContext.current
    var isIgnoringBattery by remember {
        mutableStateOf(DownloadPreferences.isIgnoringBatteryOptimizations(context))
    }
    var dismissedBatteryBanner by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isIgnoringBattery = DownloadPreferences.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val ambient = when (selectedCategory) {
        DlCategoryTab.ANIME -> downloadedAnime.firstOrNull()?.cover
        DlCategoryTab.MOVIES -> downloadedMovies.firstOrNull()?.let {
            val c = it.poster ?: it.backdrop
            com.nyyrox.aniverse.data.download.DownloadManager.normalizeTmdbImageUrl(c, isBackdrop = true)
        }
        DlCategoryTab.MANGA -> downloadedManga.firstOrNull()?.poster
        DlCategoryTab.NOVELS -> downloadedNovels.firstOrNull()?.cover
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OttBg)
    ) {
        if (glassOn) {
            // What the glass controls refract: accent wash + blurred artwork of the current tab.
            Box(Modifier.fillMaxSize().prismalGlassLayer(glassLayer)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Color(0x12FFFFFF), Color(0x06FFFFFF), Color.Transparent)))
                )
                if (!ambient.isNullOrBlank()) {
                    AsyncImage(
                        model = ambient,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(50.dp)
                            .graphicsLayer {
                                alpha = 0.35f
                                scaleX = 1.3f
                                scaleY = 1.3f
                            }
                    )
                }
            }
            // Keeps text readable over the art.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(MonoObsidian.copy(alpha = 0.72f), MonoObsidian.copy(alpha = 0.96f))))
            )
        }

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // ── Header ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerGlassButton(backdrop, onClick = onBack, height = 40.dp, circle = true) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Offline Library",
                        color = OttTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = if (totalItems == 0) "Nothing saved yet" else "$totalItems title${if (totalItems == 1) "" else "s"} saved on this device",
                        color = OttTextSecondary,
                        fontSize = 12.sp
                    )
                }
                PlayerGlassButton(backdrop, onClick = { showWifiProxySheet = true }, height = 40.dp, circle = true) {
                    Icon(Icons.Default.Cast, contentDescription = "Wi-Fi Proxy & Cast", tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(8.dp))
                PlayerGlassButton(backdrop, onClick = { showDownloadSettingsSheet = true }, height = 40.dp, circle = true) {
                    Icon(Icons.Default.Tune, contentDescription = "Download settings", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            // One scrolling list so banners never squeeze the library on small screens; tabs stay pinned.
            val dp = LocalZenkaiDeviceProfile.current
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 8.dp, bottom = if (dp.usesRail) 28.dp else 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "storage") {
                    StorageCard(
                        glass = glassOn,
                        anime = animeBytes,
                        movies = if (isAnimeOnly) 0L else movieBytes,
                        manga = mangaBytes,
                        novels = novelBytes,
                        includeMovies = !isAnimeOnly,
                        modifier = ItemPad
                    )
                }

                if (!isIgnoringBattery && !dismissedBatteryBanner) {
                    item(key = "battery_banner") {
                        BatteryOptimizationBanner(
                            glass = glassOn,
                            onEnable = {
                                DownloadPreferences.requestIgnoreBatteryOptimizations(context)
                                isIgnoringBattery = DownloadPreferences.isIgnoringBatteryOptimizations(context)
                            },
                            onDismiss = {
                                dismissedBatteryBanner = true
                            },
                            modifier = ItemPad
                        )
                    }
                }

                if (activeTasks.isNotEmpty()) {
                    val anyDownloading = activeTasks.any { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                    item(key = "active") {
                        val avg = activeTasks.map {
                            val p = it.progress
                            if (p.isNaN() || !p.isFinite()) 0f else p.coerceIn(0f, 1f)
                        }.average().toFloat().takeIf { !it.isNaN() && it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        TaskGroupCard(
                            glass = glassOn,
                            title = if (anyDownloading) "Downloading (${activeTasks.size})" else "Paused (${activeTasks.size})",
                            icon = if (anyDownloading) Icons.Default.Downloading else Icons.Default.Pause,
                            accent = if (anyDownloading) Color.White else MonoSilver,
                            expanded = isDownloadingExpanded,
                            onToggle = { isDownloadingExpanded = !isDownloadingExpanded },
                            modifier = ItemPad,
                            collapsedHint = {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x22FFFFFF))
                                        .zenkaiFocus(shape = RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (anyDownloading) vm.pauseAllDownloads() else vm.resumeAllDownloads()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        if (anyDownloading) "Pause All" else "Resume All",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (anyDownloading) "Downloading queue" else "Queue paused",
                                    color = OttTextSecondary,
                                    fontSize = 11.5.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x22FFFFFF))
                                            .zenkaiFocus(shape = RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (anyDownloading) vm.pauseAllDownloads() else vm.resumeAllDownloads()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            if (anyDownloading) "Pause All" else "Resume All",
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(0.8.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                                            .zenkaiFocus(shape = RoundedCornerShape(8.dp))
                                            .clickable { vm.cancelAllDownloads() }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            "Cancel All",
                                            color = MonoMuted,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            activeTasks.forEach { task ->
                                ActiveDownloadTaskRow(
                                    task = task,
                                    onPause = { vm.pauseDownloadTask(task.type, task.itemId, task.chapterId) },
                                    onResume = { vm.resumeDownloadTask(task.type, task.itemId, task.chapterId) },
                                    onCancel = { vm.downloadManager.cancelTask(task.type, task.itemId, task.chapterId) }
                                )
                            }
                        }
                    }
                }

                if (failedTasks.isNotEmpty()) {
                    item(key = "failed") {
                        TaskGroupCard(
                            glass = glassOn,
                            title = "Failed Downloads (${failedTasks.size})",
                            icon = Icons.Default.ErrorOutline,
                            accent = DangerRed,
                            expanded = isFailedExpanded,
                            onToggle = { isFailedExpanded = !isFailedExpanded },
                            tint = if (glassOn) Color(0x14E57373) else Color(0xFF151012),
                            modifier = ItemPad
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x22FFFFFF))
                                        .zenkaiFocus(shape = RoundedCornerShape(8.dp))
                                        .clickable { vm.retryAllFailedDownloads() }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Retry All", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(0.8.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                                        .clickable { vm.clearFailedDownloads() }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Clear Failed", color = MonoMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            failedTasks.forEach { task ->
                                FailedDownloadTaskRow(
                                    task = task,
                                    onRetrySameServer = {
                                        vm.downloadManager.retryTask(task.type, task.itemId, task.chapterId)
                                    },
                                    onChangeServer = {
                                        if (task.type == DownloadType.ANIME) {
                                            val retryAnime = com.nyyrox.aniverse.data.Anime(
                                                id = task.itemId.toIntOrNull() ?: 0,
                                                title = task.itemTitle.ifBlank { task.title },
                                                cover = task.cover ?: ""
                                            )
                                            val ep = task.chapterId.toIntOrNull() ?: 1
                                            vm.downloadManager.cancelTask(task.type, task.itemId, task.chapterId)
                                            val dlQuality = task.quality ?: vm.getLastDownloadQuality() ?: "Auto HD"
                                            val dlAudio = task.audio ?: vm.getLastDownloadAudio() ?: "Default"
                                            vm.downloadAnimeEpisode(
                                                anime = retryAnime,
                                                episode = ep,
                                                episodeTitle = task.title,
                                                quality = dlQuality,
                                                audio = dlAudio
                                            )
                                            android.widget.Toast.makeText(context, "Retrying Ep $ep with best server...", android.widget.Toast.LENGTH_SHORT).show()
                                        } else if (task.type == DownloadType.MOVIE) {
                                            movieChangeServerTarget = task
                                        } else {
                                            vm.downloadManager.cancelTask(task.type, task.itemId, task.chapterId)
                                        }
                                    },
                                    onDismiss = { vm.downloadManager.cancelTask(task.type, task.itemId, task.chapterId) }
                                )
                            }
                        }
                    }
                }

                stickyHeader(key = "tabs") {
                    val tabItems = visibleCategoryTabs.map { tab ->
                        when (tab) {
                            DlCategoryTab.ANIME -> Triple(Icons.Default.Tv, "Anime", downloadedAnime.size)
                            DlCategoryTab.MOVIES -> Triple(Icons.Default.Movie, "Movies", downloadedMovies.size)
                            DlCategoryTab.MANGA -> Triple(Icons.Default.Book, "Manga", downloadedManga.size)
                            DlCategoryTab.NOVELS -> Triple(Icons.Default.MenuBook, "Novels", downloadedNovels.size)
                        }
                    }
                    val selectedTabIndex = visibleCategoryTabs.indexOf(selectedCategory).coerceAtLeast(0)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(MonoObsidian.copy(alpha = 0.96f), MonoObsidian.copy(alpha = 0.96f), Color.Transparent)))
                            .padding(top = 6.dp, bottom = 12.dp)
                    ) {
                        DownloadTabs(
                            glass = glassOn,
                            selected = selectedTabIndex,
                            tabs = tabItems,
                            onSelect = { idx ->
                                val picked = visibleCategoryTabs.getOrNull(idx) ?: DlCategoryTab.ANIME
                                if (picked != selectedCategory) com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                selectedCategory = picked
                            },
                            modifier = ItemPad
                        )
                    }
                }

                when (selectedCategory) {
                    DlCategoryTab.ANIME -> if (downloadedAnime.isEmpty()) {
                        item(key = "empty_anime") { EmptyDownloadsView("anime", glassOn) }
                    } else {
                        items(downloadedAnime, key = { "anime_${it.animeId}" }) { anime ->
                            DownloadedAnimeCard(
                                anime = anime,
                                vm = vm,
                                glass = glassOn,
                                onPlayEpisode = { ep -> onPlayAnimeEpisode(anime.animeId, ep) },
                                onDeleteRequest = { deleteConfirmation = it },
                                modifier = ItemPad
                            )
                        }
                    }
                    DlCategoryTab.MOVIES -> if (downloadedMovies.isEmpty()) {
                        item(key = "empty_movies") { EmptyDownloadsView("movies", glassOn) }
                    } else {
                        items(downloadedMovies, key = { "movie_${it.movieId}" }) { movie ->
                            DownloadedMovieCard(
                                movie = movie,
                                vm = vm,
                                glass = glassOn,
                                onPlayMovie = onPlayMovie,
                                onDeleteRequest = { deleteConfirmation = it },
                                modifier = ItemPad
                            )
                        }
                    }
                    DlCategoryTab.MANGA -> if (downloadedManga.isEmpty()) {
                        item(key = "empty_manga") { EmptyDownloadsView("manga", glassOn) }
                    } else {
                        items(downloadedManga, key = { "manga_${it.mangaId}" }) { manga ->
                            DownloadedMangaCard(
                                manga = manga,
                                vm = vm,
                                glass = glassOn,
                                onReadChapter = { chId -> onReadMangaChapter(manga.mangaId, chId) },
                                onDeleteRequest = { deleteConfirmation = it },
                                modifier = ItemPad
                            )
                        }
                    }
                    DlCategoryTab.NOVELS -> if (downloadedNovels.isEmpty()) {
                        item(key = "empty_novels") { EmptyDownloadsView("novels", glassOn) }
                    } else {
                        items(downloadedNovels, key = { "novel_${it.novelSlug}" }) { novel ->
                            DownloadedNovelCard(
                                novel = novel,
                                vm = vm,
                                glass = glassOn,
                                onReadChapter = { chSlug -> onReadNovelChapter(novel.novelSlug, chSlug) },
                                onDeleteRequest = { deleteConfirmation = it },
                                modifier = ItemPad
                            )
                        }
                    }
                }
            }
        }
    }



    deleteConfirmation?.let { target ->
        IosDeleteConfirmationDialog(target = target, onDismiss = { deleteConfirmation = null })
    }

    if (showDownloadSettingsSheet) {
        com.nyyrox.aniverse.ui.components.DownloadSettingsSheet(
            onDismiss = { showDownloadSettingsSheet = false }
        )
    }

    if (showWifiProxySheet) {
        com.nyyrox.aniverse.ui.components.CastAndProxySheet(
            onDismiss = { showWifiProxySheet = false }
        )
    }

    if (movieChangeServerTarget != null) {
        val target = movieChangeServerTarget!!
        val movieId = target.itemId.toIntOrNull() ?: 0
        val isTv = target.chapterId.contains("s") && target.chapterId.contains("e")
        val s = if (isTv) target.chapterId.substringAfter("s").substringBefore("_e").substringBefore(":").toIntOrNull() ?: 1 else 1
        val e = if (isTv) target.chapterId.substringAfter("_e").toIntOrNull() ?: 1 else 1
        var retryServerId by remember(target.itemId, target.chapterId) {
            mutableStateOf(target.providerId?.takeIf { it.isNotBlank() } ?: "moviebox")
        }

        val hintHolder = remember {
            object {
                var value: com.nyyrox.aniverse.data.download.DownloadStreamSelectionHint? = null
            }
        }
        com.nyyrox.aniverse.ui.components.DownloadMovieOptionsSheet(
            movieId = movieId,
            title = target.itemTitle.ifBlank { target.title },
            type = if (isTv) "tv" else "movie",
            season = s,
            episode = e,
            episodeTitle = target.title,
            poster = target.cover,
            initialQuality = target.quality,
            initialDubId = target.audio,
            initialServerId = retryServerId,
            onServerChange = { retryServerId = it },
            onDismiss = { movieChangeServerTarget = null },
            onSelectionHint = { hintHolder.value = it },
            onStartDownload = { quality, dubId, selectedSubLangs, exportTo ->
                val prev = movieChangeServerTarget
                val chosenServer = retryServerId
                movieChangeServerTarget = null
                if (prev != null) {
                    vm.downloadManager.cancelTask(prev.type, prev.itemId, prev.chapterId)
                    vm.downloadMovie(
                        id = movieId,
                        title = prev.itemTitle.ifBlank { prev.title },
                        poster = prev.cover,
                        type = if (isTv) "tv" else "movie",
                        season = s,
                        episode = e,
                        episodeTitle = prev.title,
                        quality = quality,
                        dubId = dubId,
                        selectedSubtitleLanguages = selectedSubLangs,
                        serverId = chosenServer,
                        exportTo = exportTo,
                        selectionHint = hintHolder.value
                    )
                    android.widget.Toast.makeText(context, "Retrying download on $chosenServer...", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

// ── Shared surfaces ─────────────────────────────────────────────────────────────

/** Glass on: faint translucent fill + lit rim. Glass off: solid Monochrome Obsidian card + flat hairline. */
private fun Modifier.surface(glass: Boolean, shape: Shape = OttCardShape, tint: Color? = null): Modifier = this
    .clip(shape)
    .background(tint ?: if (glass) Color(0x14FFFFFF) else MonoSurface)
    .border(
        1.dp,
        if (glass) Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0EFFFFFF))) else SolidColor(Color(0x20FFFFFF)),
        shape
    )

@Composable
private fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val safeP = if (progress.isNaN() || !progress.isFinite()) 0f else progress.coerceIn(0f, 1f)
    Box(modifier.height(5.dp).clip(CircleShape).background(Color(0x1AFFFFFF))) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(safeP)
                .background(Brush.horizontalGradient(listOf(MonoSilver, Color.White)))
        )
    }
}

@Composable
private fun BatteryOptimizationBanner(
    glass: Boolean,
    onEnable: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .surface(glass, tint = if (glass) Color(0x14FFFFFF) else MonoSurface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0x18FFFFFF))
                    .border(1.dp, Color(0x24FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Background Downloads Optimization",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Allow background activity so Android Battery Saver and Doze mode won't pause or interrupt downloads when the app is minimized or screen is locked.",
                    color = MonoSilver,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable(onClick = onEnable)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "Allow Background Activity",
                            color = Color.Black,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = MonoMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StorageCard(
    glass: Boolean,
    anime: Long,
    movies: Long,
    manga: Long,
    novels: Long,
    includeMovies: Boolean = true,
    modifier: Modifier = Modifier
) {
    val total = anime + (if (includeMovies) movies else 0L) + manga + novels
    val parts = listOfNotNull(
        Triple("Anime", anime, AnimeAccent),
        if (includeMovies) Triple("Movies", movies, MovieAccent) else null,
        Triple("Manga", manga, MangaAccent),
        Triple("Novels", novels, NovelAccent)
    )
    Column(modifier.fillMaxWidth().surface(glass).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("STORAGE USED", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MonoMuted)
                Text(formatBytes(total), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, Color(0x22FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Storage, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x1AFFFFFF)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            parts.forEach { (_, size, color) ->
                if (size > 0) Box(Modifier.weight(size.toFloat()).fillMaxHeight().background(color))
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.chunked(2).forEach { rowParts ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowParts.forEach { (label, size, color) ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "$label · ${formatBytes(size)}",
                                color = MonoSilver,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (rowParts.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Collapsible card for the Downloading / Failed groups. */
@Composable
private fun TaskGroupCard(
    glass: Boolean,
    title: String,
    icon: ImageVector,
    accent: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    collapsedHint: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxWidth().animateContentSize().surface(glass, tint = tint).padding(12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (!expanded) collapsedHint()
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Minimize" else "Expand",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

/** Segmented control with a sliding pill. */
@Composable
private fun DownloadTabs(
    glass: Boolean,
    selected: Int,
    tabs: List<Triple<ImageVector, String, Int>>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.8f, stiffness = 400f), label = "tabPos")
    Row(
        modifier
            .fillMaxWidth()
            .surface(glass, OttPillShape)
            .drawBehind {
                val pad = 4.dp.toPx()
                val w = (size.width - pad * 2) / tabs.size
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(pad + pos * w, pad),
                    size = Size(w, size.height - pad * 2),
                    cornerRadius = CornerRadius(size.height)
                )
            }
            .padding(4.dp)
    ) {
        tabs.forEachIndexed { i, (icon, label, count) ->
            val tint by animateColorAsState(if (i == selected) Color.Black else OttTextSecondary, tween(200), label = "tabTint")
            Row(
                Modifier
                    .weight(1f)
                    .clip(OttPillShape)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(17.dp))
                if (count > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$count",
                        color = tint,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ── Library cards (one layout, three data types) ───────────────────────────────

@Composable
private fun LibraryItemCard(
    glass: Boolean,
    cover: Any?,
    title: String,
    meta: String,
    badge: String,
    accent: Color,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    children: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val resolvedCover = remember(cover) {
        when (cover) {
            is java.io.File -> if (cover.exists() && cover.length() > 0) cover else null
            is String -> com.nyyrox.aniverse.data.download.DownloadManager.normalizeTmdbImageUrl(cover, isBackdrop = false)
            else -> cover
        }
    }
    var imageLoadFailed by remember(resolvedCover) { mutableStateOf(false) }

    Column(modifier.fillMaxWidth().surface(glass).padding(12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 54.dp, height = 76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x20FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                if (resolvedCover != null && !imageLoadFailed) {
                    AsyncImage(
                        model = resolvedCover,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onError = { imageLoadFailed = true }
                    )
                }
                if (resolvedCover == null || imageLoadFailed) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = title,
                        tint = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = OttTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(meta, color = OttTextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.clip(OttPillShape).background(accent.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(5.dp))
                    Text(badge, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = "Expand",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = DangerRed)
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x18FFFFFF)))
                Spacer(Modifier.height(8.dp))
                // Composed only while expanded, so children are read lazily; keyed by the parent's counts on the caller side.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), content = children)
            }
        }
    }
}

/** Episode / chapter row: tap anywhere to open, trash to delete. */
@Composable
private fun ChildRow(
    title: String,
    subtitle: String,
    action: String,
    actionIcon: ImageVector,
    thumbnail: String? = null,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x0EFFFFFF))
            .border(BorderStroke(1.dp, Color(0x12FFFFFF)), RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = thumbnail,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 56.dp, height = 36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x20FFFFFF))
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = OttTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier
                .padding(horizontal = 4.dp)
                .clip(OttPillShape)
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(actionIcon, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(action, color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = DangerRed, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun DownloadedAnimeCard(
    anime: DownloadedAnime,
    vm: MainViewModel,
    glass: Boolean,
    onPlayEpisode: (episode: Int) -> Unit,
    onDeleteRequest: (DeleteConfirmationTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LibraryItemCard(
        glass = glass,
        cover = anime.cover,
        title = anime.title,
        meta = "${anime.episodesCount} episodes • ${formatBytes(anime.totalSizeBytes)}",
        badge = "Offline video",
        accent = AnimeAccent,
        modifier = modifier,
        onDelete = {
            onDeleteRequest(
                DeleteConfirmationTarget(
                    title = "Delete ${anime.title}?",
                    subtitle = "This will permanently delete all ${anime.episodesCount} downloaded episode(s) and free up storage on your device.",
                    itemType = "Anime",
                    sizeFormatted = formatBytes(anime.totalSizeBytes),
                    onConfirm = {
                        vm.deleteDownloadedAnimeWithProgress(anime.animeId)
                        android.widget.Toast.makeText(context, "Deleting ${anime.title}...", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            )
        }
    ) {
        val episodes = remember(anime.animeId, anime.episodesCount, anime.totalSizeBytes) {
            vm.downloadManager.getDownloadedEpisodesForAnime(anime.animeId)
        }
        episodes.forEach { ep ->
            ChildRow(
                title = "Episode ${ep.episode}${if (!ep.episodeTitle.isNullOrBlank()) ": ${ep.episodeTitle}" else ""}",
                subtitle = "${formatBytes(ep.sizeBytes)}${if (ep.providerName.isNotBlank()) " • ${ep.providerName}" else ""}",
                action = "Play",
                actionIcon = Icons.Default.PlayArrow,
                thumbnail = ep.episodeStill,
                onOpen = { onPlayEpisode(ep.episode) },
                onDelete = {
                    onDeleteRequest(
                        DeleteConfirmationTarget(
                            title = "Delete Episode ${ep.episode}?",
                            subtitle = "Remove '${ep.episodeTitle?.ifBlank { "Episode ${ep.episode}" } ?: "Episode ${ep.episode}"}' from offline storage?",
                            itemType = "Episode",
                            sizeFormatted = formatBytes(ep.sizeBytes),
                            onConfirm = {
                                vm.downloadManager.deleteDownloadedAnimeEpisode(anime.animeId, ep.episode)
                                com.nyyrox.aniverse.data.download.DownloadNotificationHelper.cancelNotification(context, "${anime.animeId}:${ep.episode}")
                                android.widget.Toast.makeText(context, "Deleted Episode ${ep.episode}", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun DownloadedNovelCard(
    novel: DownloadedNovel,
    vm: MainViewModel,
    glass: Boolean,
    onReadChapter: (chapterSlug: String) -> Unit,
    onDeleteRequest: (DeleteConfirmationTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LibraryItemCard(
        glass = glass,
        cover = novel.cover,
        title = novel.title,
        meta = "${novel.chaptersCount} chapters • ${formatBytes(novel.totalSizeBytes)}",
        badge = novel.source.replaceFirstChar { it.uppercase() },
        accent = NovelAccent,
        modifier = modifier,
        onDelete = {
            onDeleteRequest(
                DeleteConfirmationTarget(
                    title = "Delete ${novel.title}?",
                    subtitle = "This will permanently remove all ${novel.chaptersCount} downloaded chapter(s) from offline storage.",
                    itemType = "Novel",
                    sizeFormatted = formatBytes(novel.totalSizeBytes),
                    onConfirm = {
                        vm.deleteDownloadedNovelWithProgress(novel.novelSlug)
                        android.widget.Toast.makeText(context, "Deleting ${novel.title}...", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            )
        }
    ) {
        val chapters = remember(novel.novelSlug, novel.chaptersCount, novel.totalSizeBytes) {
            vm.downloadManager.getDownloadedChaptersForNovel(novel.novelSlug)
        }
        chapters.forEach { ch ->
            ChildRow(
                title = ch.title,
                subtitle = formatBytes(ch.sizeBytes),
                action = "Read",
                actionIcon = Icons.Default.MenuBook,
                onOpen = { onReadChapter(ch.chapterSlug) },
                onDelete = {
                    onDeleteRequest(
                        DeleteConfirmationTarget(
                            title = "Delete Chapter?",
                            subtitle = "Remove '${ch.title}' from offline reading?",
                            itemType = "Chapter",
                            sizeFormatted = formatBytes(ch.sizeBytes),
                            onConfirm = { vm.downloadManager.deleteDownloadedNovelChapter(novel.novelSlug, ch.chapterSlug) }
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun DownloadedMangaCard(
    manga: DownloadedManga,
    vm: MainViewModel,
    glass: Boolean,
    onReadChapter: (chapterId: String) -> Unit,
    onDeleteRequest: (DeleteConfirmationTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LibraryItemCard(
        glass = glass,
        cover = manga.poster,
        title = manga.title,
        meta = "${manga.chaptersCount} chapters • ${formatBytes(manga.totalSizeBytes)}",
        badge = "Offline manga",
        accent = MangaAccent,
        modifier = modifier,
        onDelete = {
            onDeleteRequest(
                DeleteConfirmationTarget(
                    title = "Delete ${manga.title}?",
                    subtitle = "This will permanently remove all ${manga.chaptersCount} downloaded chapter(s) from offline storage.",
                    itemType = "Manga",
                    sizeFormatted = formatBytes(manga.totalSizeBytes),
                    onConfirm = {
                        vm.deleteDownloadedMangaWithProgress(manga.mangaId)
                        android.widget.Toast.makeText(context, "Deleting ${manga.title}...", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            )
        }
    ) {
        val chapters = remember(manga.mangaId, manga.chaptersCount, manga.totalSizeBytes) {
            vm.downloadManager.getDownloadedChaptersForManga(manga.mangaId)
        }
        chapters.forEach { ch ->
            ChildRow(
                title = "Chapter ${ch.chapterNumber}${if (!ch.chapterTitle.isNullOrBlank()) ": ${ch.chapterTitle}" else ""}",
                subtitle = "${ch.pageCount} pages • ${formatBytes(ch.sizeBytes)}",
                action = "Read",
                actionIcon = Icons.Default.MenuBook,
                onOpen = { onReadChapter(ch.chapterId) },
                onDelete = {
                    onDeleteRequest(
                        DeleteConfirmationTarget(
                            title = "Delete Chapter ${ch.chapterNumber}?",
                            subtitle = "Remove '${ch.chapterTitle?.ifBlank { "Chapter ${ch.chapterNumber}" } ?: "Chapter ${ch.chapterNumber}"}' from offline reading?",
                            itemType = "Chapter",
                            sizeFormatted = formatBytes(ch.sizeBytes),
                            onConfirm = { vm.downloadManager.deleteDownloadedMangaChapter(manga.mangaId, ch.chapterId) }
                        )
                    )
                }
            )
        }
    }
}

// ── Task rows ───────────────────────────────────────────────────────────────────

private val TaskRowShape = RoundedCornerShape(14.dp)

@Composable
private fun ActiveDownloadTaskRow(
    task: DownloadTaskInfo,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val rawP = task.progress
    val safeProg = if (rawP.isNaN() || !rawP.isFinite()) 0f else rawP.coerceIn(0f, 1f)
    val progress by animateFloatAsState(safeProg, tween(400), label = "dlProgress")
    val isPaused = task.status == DownloadStatus.PAUSED

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isPaused) MonoSurface else MonoRecessed)
            .border(1.dp, if (isPaused) Color(0x33FFFFFF) else Color(0x16FFFFFF), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!task.cover.isNullOrBlank()) {
                AsyncImage(
                    model = task.cover,
                    contentDescription = task.itemTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 38.dp, height = 50.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${if (task.itemTitle.isNotBlank()) "${task.itemTitle} • " else ""}${task.title}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaTags = listOfNotNull(
                    task.providerName?.takeIf { it.isNotBlank() },
                    task.quality?.takeIf { it.isNotBlank() },
                    task.audio?.takeIf { it.isNotBlank() }?.let {
                        com.nyyrox.aniverse.data.download.DownloadAudioInspector.formatDownloadAudioDisplay(it)
                    }
                )
                if (metaTags.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        metaTags.take(3).forEach { tag ->
                            Text(
                                text = tag,
                                color = MonoSilver,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x16FFFFFF))
                                    .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                val statusText = if (isPaused) {
                    "Download paused"
                } else if (task.type == DownloadType.ANIME || task.type == DownloadType.MOVIE) {
                    val sizeInfo = if (task.totalBytes > 0L) " • ${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}" else if (task.downloadedBytes > 0L) " • ${formatBytes(task.downloadedBytes)}" else ""
                    if (task.speed.isNotBlank()) "${task.speed}$sizeInfo" else "Downloading...$sizeInfo"
                } else if (task.type == DownloadType.MANGA && task.totalCount > 0) {
                    "${task.downloadedCount}/${task.totalCount} pages"
                } else if (task.status == DownloadStatus.QUEUED) {
                    "Queued..."
                } else {
                    "Downloading..."
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(statusText, color = if (isPaused) MonoSilver else MonoMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPaused) "PAUSED" else "${task.percentage}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(6.dp))
            if (isPaused) {
                IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            } else {
                IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause", tint = MonoSilver, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cancel", tint = MonoMuted, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(progress, Modifier.fillMaxWidth())
    }
}

@Composable
private fun FailedDownloadTaskRow(
    task: DownloadTaskInfo,
    onRetrySameServer: () -> Unit,
    onChangeServer: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(TaskRowShape)
            .background(MonoRecessed)
            .border(1.dp, Color(0x30E57373), TaskRowShape)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!task.cover.isNullOrBlank()) {
                AsyncImage(
                    model = task.cover,
                    contentDescription = task.itemTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 38.dp, height = 50.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${if (task.itemTitle.isNotBlank()) "${task.itemTitle} • " else ""}${task.title}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaTags = listOfNotNull(
                    task.providerName?.takeIf { it.isNotBlank() },
                    task.quality?.takeIf { it.isNotBlank() },
                    task.audio?.takeIf { it.isNotBlank() }?.let {
                        com.nyyrox.aniverse.data.download.DownloadAudioInspector.formatDownloadAudioDisplay(it)
                    }
                )
                if (metaTags.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        metaTags.take(3).forEach { tag ->
                            Text(
                                text = tag,
                                color = MonoSilver,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x16FFFFFF))
                                    .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = task.error ?: "Download stopped. Tap Retry to resume.",
                    color = DangerRed,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MonoMuted, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onChangeServer,
                modifier = Modifier.height(34.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Text("Change Server", color = MonoSilver, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = onRetrySameServer,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = OttPillShape,
                modifier = Modifier.height(34.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                Spacer(Modifier.width(6.dp))
                Text("Retry", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyDownloadsView(type: String, glass: Boolean) {
    val (icon, accent, hint) = when (type) {
        "anime" -> Triple(Icons.Default.Movie, AnimeAccent, "Episodes you save offline will appear here and play without an internet connection.")
        "movies" -> Triple(Icons.Default.Movie, MovieAccent, "Movies and series you save offline will appear here and play without an internet connection.")
        "manga" -> Triple(Icons.Default.Book, MangaAccent, "Chapters you save offline will appear here and open without an internet connection.")
        else -> Triple(Icons.Default.MenuBook, NovelAccent, "Chapters you save offline will appear here and read without an internet connection.")
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .fillMaxWidth()
            .surface(glass, RoundedCornerShape(24.dp))
            .padding(horizontal = 24.dp, vertical = 36.dp)
    ) {
        Box(
            Modifier.size(68.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)).border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
        }
        Text("No Downloaded ${type.replaceFirstChar { it.uppercase() }}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(hint, color = OttTextSecondary, fontSize = 12.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}

@Composable
fun IosDeleteConfirmationDialog(
    target: DeleteConfirmationTarget,
    onDismiss: () -> Unit
) {
    val dialogFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { dialogFocus.requestFocus() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x75000000))
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth(0.86f)
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
                    .iosGlass(
                        shape = RoundedCornerShape(22.dp),
                        backgroundColor = Color(0xF0111114),
                        borderWidth = 1.dp
                    )
                    .focusRequester(dialogFocus),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0x22FF453A))
                        .border(1.dp, Color(0x40FF453A), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF453A),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = target.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = target.subtitle,
                    fontSize = 13.sp,
                    color = Color(0xCCFFFFFF),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                if (!target.sizeFormatted.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MonoSilver,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Frees up ${target.sizeFormatted}",
                            color = MonoSilver,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Hairline Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(Color(0x28FFFFFF))
                )

                // iOS 2-action buttons row (Cancel & Delete)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color(0xEEFFFFFF),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(0.6.dp)
                            .fillMaxSize()
                            .background(Color(0x28FFFFFF))
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                onDismiss()
                                target.onConfirm()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete",
                            color = Color(0xFFFF453A),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}



@Composable
private fun DownloadedMovieCard(
    movie: com.nyyrox.aniverse.data.download.DownloadedMovie,
    vm: MainViewModel,
    glass: Boolean,
    onPlayMovie: (movieId: Int, type: String, season: Int, episode: Int) -> Unit,
    onDeleteRequest: (DeleteConfirmationTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTv = movie.type.equals("tv", ignoreCase = true)
    LibraryItemCard(
        glass = glass,
        cover = movie.poster ?: movie.backdrop,
        title = movie.title,
        meta = "${movie.episodesCount} ${if (isTv) "episode(s)" else "video"} • ${formatBytes(movie.totalSizeBytes)}",
        badge = if (isTv) "Offline Series" else "Offline Movie",
        accent = MovieAccent,
        modifier = modifier,
        onDelete = {
            onDeleteRequest(
                DeleteConfirmationTarget(
                    title = "Delete ${movie.title}?",
                    subtitle = "This will permanently delete the downloaded video and free up storage on your device.",
                    itemType = if (isTv) "Series" else "Movie",
                    sizeFormatted = formatBytes(movie.totalSizeBytes),
                    onConfirm = {
                        vm.deleteDownloadedMovie(movie.movieId)
                        android.widget.Toast.makeText(context, "Deleting ${movie.title}...", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            )
        }
    ) {
        val episodes = remember(movie.movieId, movie.episodesCount, movie.totalSizeBytes) {
            vm.downloadManager.getDownloadedEpisodesForMovie(movie.movieId)
        }
        episodes.forEach { ep ->
            ChildRow(
                title = if (isTv) "S${ep.season} E${ep.episode}: ${ep.episodeTitle}" else (ep.episodeTitle ?: movie.title),
                subtitle = "${formatBytes(ep.sizeBytes)} • ${ep.quality}${if (ep.filePath.startsWith("content://", ignoreCase = true)) " • Public Folder" else ""}",
                action = "Play",
                actionIcon = Icons.Default.PlayArrow,
                onOpen = { onPlayMovie(movie.movieId, movie.type, ep.season, ep.episode) },
                onDelete = {
                    onDeleteRequest(
                        DeleteConfirmationTarget(
                            title = "Delete ${ep.episodeTitle}?",
                            subtitle = "This will remove this downloaded file from your device.",
                            itemType = "Episode",
                            sizeFormatted = formatBytes(ep.sizeBytes),
                            onConfirm = {
                                vm.deleteDownloadedMovieEpisode(movie.movieId, ep.season, ep.episode)
                            }
                        )
                    )
                }
            )
        }
    }
}
