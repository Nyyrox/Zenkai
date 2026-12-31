package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.components.zenkaiPageFlipTransition
import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.foundation.layout.aspectRatio
import kotlinx.coroutines.isActive
import androidx.compose.foundation.gestures.scrollBy

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import com.nyyrox.aniverse.data.CurrentActivityMode
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nyyrox.aniverse.data.manga.MangaChapter
import com.nyyrox.aniverse.data.manga.MangaInfo
import com.nyyrox.aniverse.data.manga.MangaReaderMode
import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.ui.theme.OttAccentGold
import com.nyyrox.aniverse.ui.theme.OttBg
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.ui.theme.OttPrimary
import com.nyyrox.aniverse.ui.theme.OttSecondary
import com.nyyrox.aniverse.ui.theme.OttSurface
import com.nyyrox.aniverse.ui.theme.OttSurfaceElevated
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaReaderScreen(
    vm: MainViewModel,
    mangaId: String,
    chapterId: String,
    onBack: () -> Unit,
    onSelectChapter: (newChapterId: String) -> Unit
) {
    val context = LocalContext.current

    val cleanManga = remember(mangaId) { MangaRepository.cleanWeebId(mangaId) }
    val initialCached = remember(cleanManga, mangaId) {
        vm.mangaDetailCache[cleanManga] ?: vm.mangaDetailCache[mangaId]
    }

    var info by remember { mutableStateOf<MangaInfo?>(initialCached?.info) }
    var chapters by remember { mutableStateOf<List<MangaChapter>>(initialCached?.chapters ?: emptyList()) }
    var pages by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val cleanInputChapterId = remember(chapterId) { MangaRepository.cleanChapterId(chapterId) }
    var activeMangaId by remember(cleanManga) { mutableStateOf(cleanManga) }
    var activeChapterId by remember(cleanInputChapterId) { mutableStateOf(cleanInputChapterId) }

    fun getMangaHeadersForUrl(url: String): NetworkHeaders {
        val src = MangaRepository.getSourceForId(activeMangaId)
        val referer = when {
            url.contains("demoniclibs") || url.contains("demonicscans") || url.contains("mangareadon") || url.contains("readermc") || src == com.nyyrox.aniverse.data.manga.MangaSource.DEMONIC_SCANS -> "https://demonicscans.org/"
            url.contains("asura") || src == com.nyyrox.aniverse.data.manga.MangaSource.ASURA -> "https://asuracomic.net/"
            url.contains("comick") || url.contains("meo") || url.contains("planeptune") || url.contains("lastation") || src == com.nyyrox.aniverse.data.manga.MangaSource.COMICK || src == com.nyyrox.aniverse.data.manga.MangaSource.MANHUA -> "https://comick.art/"
            url.contains("mangadex") || src == com.nyyrox.aniverse.data.manga.MangaSource.MANGADEX -> "https://mangadex.org/"
            url.contains("compsci88") || url.contains("lowee") || url.contains("weebcentral") || src == com.nyyrox.aniverse.data.manga.MangaSource.WEEBCENTRAL -> "https://weebcentral.com/"
            url.contains("mfcdn") || url.contains("mangafire") || src == com.nyyrox.aniverse.data.manga.MangaSource.MANGAFIRE -> "https://mangafire.to/"
            else -> "https://demonicscans.org/"
        }
        val origin = referer.trimEnd('/')
        return NetworkHeaders.Builder()
            .set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
            .set("Referer", referer)
            .set("Origin", origin)
            .set("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
            .build()
    }

    LaunchedEffect(cleanInputChapterId) {
        if (cleanInputChapterId.isNotBlank()) {
            activeChapterId = cleanInputChapterId
        }
    }

    LaunchedEffect(cleanManga) {
        if (chapters.isEmpty()) {
            val dlChs = vm.downloadManager.getDownloadedChaptersForManga(cleanManga)
            if (dlChs.isNotEmpty()) {
                chapters = dlChs.map { dl ->
                    MangaChapter(
                        chapterId = dl.chapterId,
                        number = dl.chapterNumber,
                        title = dl.chapterTitle
                    )
                }
            }
        }
    }

    LaunchedEffect(info?.title, activeChapterId, chapters.size) {
        val title = info?.title
        if (!title.isNullOrBlank()) {
            val currentCh = chapters.find { it.chapterId == activeChapterId || MangaRepository.cleanChapterId(it.chapterId) == MangaRepository.cleanChapterId(activeChapterId) }
            val chNum = currentCh?.number ?: ""
            val statusText = if (chNum.isNotBlank()) "Reading $title Ch. $chNum" else "Reading $title"
            vm.updateCurrentActivity(statusText, "MANGA", cleanManga)
        }
    }

    var readMode by remember { mutableStateOf(MangaReaderMode.VERTICAL_WEBTOON) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var autoScrollSpeed by remember { mutableFloatStateOf(2.0f) }
    var autoFlipSeconds by remember { mutableIntStateOf(5) }


    var showHud by remember { mutableStateOf(true) }
    var showChapterSheet by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    // ── Reader Customizations & Persistence ───────────────────
    var bgColorIndex by remember { mutableIntStateOf(0) }
    val readerBgColor = remember(bgColorIndex) {
        listOf(Color.Black, Color(0xFF0C0E14), Color(0xFF2C1F0E), Color(0xFFF5F0E8))[bgColorIndex]
    }
    var pageGapIndex by remember { mutableIntStateOf(1) }
    val pageGapDp = remember(pageGapIndex) { listOf(0.dp, 2.dp, 8.dp)[pageGapIndex] }
    var pageFlipAnimation by remember { mutableStateOf(true) }
    var showPageNumber by remember { mutableStateOf(true) }
    var fullscreen by remember { mutableStateOf(true) }
    var keepScreenOn by remember { mutableStateOf(false) }
    var tapZoneMode by remember { mutableStateOf("DEFAULT") }
    var scaleType by remember { mutableStateOf("FIT_SCREEN") }
    var filterMode by remember { mutableStateOf("NONE") }
    var brightness by remember { mutableFloatStateOf(1.0f) }
    var isSavingPage by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val savedModeStr = com.nyyrox.aniverse.util.UserPreferences.getMangaReaderMode(context).first()
            val savedBg = com.nyyrox.aniverse.util.UserPreferences.getMangaBgColorIndex(context).first()
            val savedGap = com.nyyrox.aniverse.util.UserPreferences.getMangaPageGapIndex(context).first()
            pageFlipAnimation = com.nyyrox.aniverse.util.UserPreferences.getMangaPageFlipAnim(context).first()
            showPageNumber = com.nyyrox.aniverse.util.UserPreferences.getMangaShowPageNum(context).first()
            fullscreen = com.nyyrox.aniverse.util.UserPreferences.getMangaFullscreen(context).first()
            keepScreenOn = com.nyyrox.aniverse.util.UserPreferences.getMangaKeepScreenOn(context).first()
            tapZoneMode = com.nyyrox.aniverse.util.UserPreferences.getMangaTapZones(context).first()
            scaleType = com.nyyrox.aniverse.util.UserPreferences.getMangaScaleType(context).first()
            filterMode = com.nyyrox.aniverse.util.UserPreferences.getMangaFilterMode(context).first()
            brightness = com.nyyrox.aniverse.util.UserPreferences.getMangaBrightness(context).first()

            readMode = try {
                if (savedModeStr == "HORIZONTAL_PAGED") MangaReaderMode.HORIZONTAL_RTL
                else MangaReaderMode.valueOf(savedModeStr)
            } catch (_: Exception) { MangaReaderMode.VERTICAL_WEBTOON }
            bgColorIndex = savedBg.coerceIn(0, 3)
            pageGapIndex = savedGap.coerceIn(0, 2)
        } catch (_: Exception) {}
    }

    LaunchedEffect(readMode, bgColorIndex, pageGapIndex) {
        try {
            com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderSettings(
                context, readMode.name, bgColorIndex, pageGapIndex
            )
        } catch (_: Exception) {}
    }

    // Interactive Zoom State for Manga Pages
    var readerScale by remember { mutableFloatStateOf(1f) }
    var readerOffsetX by remember { mutableFloatStateOf(0f) }
    var readerOffsetY by remember { mutableFloatStateOf(0f) }

    val scope = rememberCoroutineScope()

    // Determine saved chapter page for initial state
    val initialSavedPage = remember(activeChapterId, mangaId) {
        val cleanM = MangaRepository.cleanWeebId(mangaId)
        val cleanCh = MangaRepository.cleanChapterId(activeChapterId)
        if (cleanCh.isNotBlank()) {
            vm.getMangaChapterPageProgress(cleanM, cleanCh)
        } else {
            val hist = vm.getMangaHistoryItem(cleanM) ?: vm.getMangaHistoryItem(mangaId)
            hist?.pageIndex ?: 0
        }
    }
    val verticalListState = remember(activeChapterId) { LazyListState(initialSavedPage, 0) }
    val pagerState = key(activeChapterId) {
        rememberPagerState(
            initialPage = initialSavedPage,
            pageCount = { pages.size }
        )
    }

    LaunchedEffect(isAutoScrolling, autoScrollSpeed, readMode) {
        if (isAutoScrolling && readMode == MangaReaderMode.VERTICAL_WEBTOON) {
            while (isAutoScrolling && isActive) {
                try {
                    verticalListState.scroll(androidx.compose.foundation.MutatePriority.Default) {
                        while (isAutoScrolling && this@LaunchedEffect.isActive) {
                            scrollBy(autoScrollSpeed * 2.5f)
                            kotlinx.coroutines.delay(16L)
                        }
                    }
                } catch (_: kotlinx.coroutines.CancellationException) {
                    if (!isAutoScrolling || !isActive) break
                    kotlinx.coroutines.delay(100L)
                } catch (_: Exception) {
                    kotlinx.coroutines.delay(100L)
                }
            }
        }
    }
    LaunchedEffect(isAutoScrolling, autoFlipSeconds, readMode) {
        if (isAutoScrolling && readMode != MangaReaderMode.VERTICAL_WEBTOON) {
            while (isAutoScrolling && isActive) {
                kotlinx.coroutines.delay(autoFlipSeconds * 1000L)
                if (!isAutoScrolling || !isActive) break
                val cur = pagerState.currentPage
                val total = pagerState.pageCount
                val next = cur + 1
                if (next < total) {
                    try {
                        pagerState.animateScrollToPage(next)
                    } catch (_: Exception) {}
                } else {
                    isAutoScrolling = false
                    break
                }
            }
        }
    }

    val currentChapterIndex = remember(chapters, activeChapterId) {
        chapters.indexOfFirst {
            it.chapterId == activeChapterId ||
            (activeChapterId.isNotBlank() && (
                MangaRepository.cleanChapterId(it.chapterId) == MangaRepository.cleanChapterId(activeChapterId) ||
                it.number == activeChapterId ||
                it.number == activeChapterId.substringAfterLast("__") ||
                it.chapterId.substringAfterLast("__") == activeChapterId.substringAfterLast("__")
            ))
        }
    }

    val currentChapter = remember(chapters, activeChapterId, currentChapterIndex) {
        if (currentChapterIndex in chapters.indices) chapters[currentChapterIndex]
        else chapters.find {
            it.chapterId == activeChapterId ||
            (activeChapterId.isNotBlank() && (
                MangaRepository.cleanChapterId(it.chapterId) == MangaRepository.cleanChapterId(activeChapterId) ||
                it.number == activeChapterId ||
                it.number == activeChapterId.substringAfterLast("__")
            ))
        }
    }

    val hasPreviousChapter = currentChapterIndex > 0
    val hasNextChapter = currentChapterIndex in 0 until (chapters.size - 1)

    var isChapterSettled by remember { mutableStateOf(false) }

    val saveCurrentProgress: () -> Unit = remember(activeMangaId, activeChapterId, chapters, pages, readMode, verticalListState, pagerState, info) {
        {
            if (activeChapterId.isNotBlank() && pages.isNotEmpty()) {
                val maxIdx = (pages.size - 1).coerceAtLeast(0)
                val targetPage = if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                    verticalListState.firstVisibleItemIndex.coerceIn(0, maxIdx)
                } else {
                    pagerState.currentPage.coerceIn(0, maxIdx)
                }
                val curCh = chapters.find {
                    it.chapterId == activeChapterId ||
                    MangaRepository.cleanChapterId(it.chapterId) == MangaRepository.cleanChapterId(activeChapterId)
                }
                val cleanM = activeMangaId.ifBlank { MangaRepository.cleanWeebId(mangaId) }
                val historyItem = vm.getMangaHistoryItem(cleanM) ?: vm.getMangaHistoryItem(mangaId)
                val bookmarkItem = vm.mangaBookmarks.firstOrNull {
                    it.mangaId == mangaId || MangaRepository.cleanWeebId(it.mangaId) == cleanM
                }
                val effectiveTitle = info?.title
                    ?: historyItem?.title
                    ?: bookmarkItem?.title
                    ?: MangaRepository.extractSlugTitle(mangaId)
                    ?: "Manga"
                val effectivePoster = info?.poster ?: historyItem?.poster ?: bookmarkItem?.poster
                val effectiveType = info?.type ?: historyItem?.type ?: "Manga"
                val effectiveChNum = curCh?.number ?: historyItem?.chapterNumber ?: "1"
                val effectiveChTitle = curCh?.title ?: historyItem?.chapterTitle

                vm.recordMangaProgress(
                    mangaId = cleanM,
                    title = effectiveTitle,
                    poster = effectivePoster,
                    type = effectiveType,
                    chapterId = activeChapterId,
                    chapterNumber = effectiveChNum,
                    chapterTitle = effectiveChTitle,
                    pageIndex = targetPage,
                    pageCount = pages.size
                )
            }
        }
    }


    DisposableEffect(Unit) {
        vm.setActivityMode(CurrentActivityMode.READING_MANGA)
        onDispose {
            saveCurrentProgress()
            vm.setActivityMode(CurrentActivityMode.EXPLORING_APP)
            vm.updateCurrentActivity(null, null, null)
            vm.syncTimeSpentAndReadingToCloud()
        }
    }

    LaunchedEffect(chapterId, readMode) {
        readerScale = 1f
        readerOffsetX = 0f
        readerOffsetY = 0f
    }

    LaunchedEffect(mangaId, chapterId, activeChapterId, retryKey) {
        isChapterSettled = false
        loading = true
        pages = emptyList()
        error = null
        readerScale = 1f
        readerOffsetX = 0f
        readerOffsetY = 0f

        val cleanM = MangaRepository.cleanWeebId(mangaId)
        val rawCh = MangaRepository.cleanChapterId(chapterId)
        activeMangaId = cleanM

        val historyItem = vm.getMangaHistoryItem(cleanM) ?: vm.getMangaHistoryItem(mangaId)
        val bookmarkItem = vm.mangaBookmarks.firstOrNull {
            it.mangaId == mangaId || MangaRepository.cleanWeebId(it.mangaId) == cleanM
        }
        val titleFallback = historyItem?.title ?: bookmarkItem?.title ?: MangaRepository.extractSlugTitle(mangaId)

        // 1. Resolve exact target chapter ID (prioritizing activeChapterId selected by user navigation)
        var chToFetch = if (activeChapterId.isNotBlank()) activeChapterId else rawCh.ifBlank { null }

        // If chapters list is currently empty, try cache or downloads
        if (chapters.isEmpty()) {
            val cached = vm.mangaDetailCache[cleanM] ?: vm.mangaDetailCache[mangaId]
            if (cached != null && cached.chapters.isNotEmpty()) {
                if (info == null) info = cached.info
                chapters = cached.chapters
            } else {
                val dlChs = vm.downloadManager.getDownloadedChaptersForManga(cleanM)
                if (dlChs.isNotEmpty()) {
                    chapters = dlChs.map { dl ->
                        MangaChapter(
                            chapterId = dl.chapterId,
                            number = dl.chapterNumber,
                            title = dl.chapterTitle
                        )
                    }
                }
            }
        }

        // If chToFetch is not a 26-char ULID (e.g. "1" or slug or empty)
        val isUlid = chToFetch != null && chToFetch.length == 26 && chToFetch.all { it in "0123456789ABCDEFGHJKMNPQRSTVWXYZabcdefghjkmnpqrstvwxyz" }
        if (!isUlid) {
            val match = if (!chToFetch.isNullOrBlank()) {
                chapters.find { 
                    it.chapterId == chToFetch || 
                    it.number == chToFetch || 
                    MangaRepository.cleanChapterId(it.chapterId) == chToFetch ||
                    it.number == chToFetch.substringAfterLast("__")
                }
            } else null

            chToFetch = match?.chapterId
                ?: chToFetch
                ?: historyItem?.chapterId?.let { MangaRepository.cleanChapterId(it) }
                ?: chapters.firstOrNull { it.number == "1" || it.number == "1.0" }?.chapterId
                ?: chapters.firstOrNull()?.chapterId
        }

        // 2. Direct fast fetch for known source prefixes, otherwise resolve
        if (info == null || chapters.isEmpty()) {
            launch(Dispatchers.IO) {
                try {
                    val hasPrefix = cleanM.startsWith("as_") || cleanM.startsWith("ck_") ||
                            cleanM.startsWith("mh_") || cleanM.startsWith("md_") || cleanM.startsWith("wc_")

                    if (hasPrefix) {
                        if (chapters.isEmpty()) {
                            val directChapters = MangaRepository.getChapters(cleanM)
                            if (directChapters.isNotEmpty()) {
                                chapters = directChapters
                            }
                        }
                        if (info == null) {
                            val directInfo = MangaRepository.getInfo(cleanM)
                            if (directInfo != null) {
                                info = directInfo
                            }
                        }
                    }

                    if (info == null || chapters.isEmpty()) {
                        val (_, resInfo, resChapters) = MangaRepository.resolveMangaDetails(cleanM, titleFallback)
                        if (resInfo != null && info == null) info = resInfo
                        if (resChapters.isNotEmpty() && chapters.isEmpty()) chapters = resChapters
                    }
                } catch (e: Exception) {
                    Log.w("MangaReaderScreen", "Background metadata resolution: ${e.message}")
                }
            }
        }

        // 3. If chToFetch is STILL blank (e.g. cold start with no cache and no downloads)
        if (chToFetch.isNullOrBlank()) {
            try {
                val (_, resInfo, resChapters) = MangaRepository.resolveMangaDetails(cleanM, titleFallback)
                if (resInfo != null) info = resInfo
                if (resChapters.isNotEmpty()) {
                    chapters = resChapters
                    chToFetch = resChapters.firstOrNull { it.number == "1" || it.number == "1.0" }?.chapterId
                        ?: resChapters.firstOrNull()?.chapterId
                }
            } catch (e: Exception) {
                Log.e("MangaReaderScreen", "Cold start chapter resolve failed: ${e.message}")
            }
        }

        if (chToFetch.isNullOrBlank()) {
            error = "Chapter not found. Please select a chapter."
            loading = false
            return@LaunchedEffect
        }

        val cleanChId = MangaRepository.cleanChapterId(chToFetch)
        activeChapterId = cleanChId

        // 4. Fetch pages (Local downloads first in 0ms, then Worker network)
        var fetchedPages = emptyList<String>()
        val localPages = vm.downloadManager.getDownloadedMangaPages(cleanM, cleanChId)
        if (localPages.isNotEmpty()) {
            Log.d("MangaReaderScreen", "Found ${localPages.size} downloaded pages for $cleanM/$cleanChId")
            fetchedPages = localPages
        } else {
            Log.d("MangaReaderScreen", "Fetching remote pages for chapter $cleanChId")
            fetchedPages = MangaRepository.getPages(cleanChId)
        }

        if (fetchedPages.isEmpty()) {
            // Auto-retry once with short delay
            kotlinx.coroutines.delay(1000)
            fetchedPages = MangaRepository.getPages(cleanChId)
        }

        if (fetchedPages.isEmpty()) {
            error = "Could not load chapter pages. Tap to retry."
            loading = false
        } else {
            // Determine starting page:
            val savedChapterPage = vm.getMangaChapterPageProgress(cleanM, cleanChId)
            val isExactHistoryChapter = historyItem != null && (
                historyItem.chapterId == cleanChId ||
                MangaRepository.cleanChapterId(historyItem.chapterId) == cleanChId
            )
            val targetStartPage = when {
                savedChapterPage in fetchedPages.indices -> savedChapterPage
                isExactHistoryChapter && historyItem != null && historyItem.pageIndex in fetchedPages.indices -> historyItem.pageIndex
                else -> 0
            }

            pages = fetchedPages
            loading = false

            if (targetStartPage > 0) {
                try {
                    verticalListState.scrollToItem(targetStartPage)
                    pagerState.scrollToPage(targetStartPage)
                } catch (_: Exception) {}

                kotlinx.coroutines.delay(40)
                try {
                    verticalListState.scrollToItem(targetStartPage)
                    pagerState.scrollToPage(targetStartPage)
                } catch (_: Exception) {}
            }

            val currentCh = chapters.find { 
                it.chapterId == cleanChId || 
                MangaRepository.cleanChapterId(it.chapterId) == cleanChId 
            }
            vm.recordMangaProgress(
                mangaId = activeMangaId,
                title = info?.title ?: historyItem?.title ?: titleFallback ?: "Manga",
                poster = info?.poster ?: historyItem?.poster ?: bookmarkItem?.poster,
                type = info?.type ?: historyItem?.type ?: "Manga",
                chapterId = cleanChId,
                chapterNumber = currentCh?.number ?: historyItem?.chapterNumber ?: "1",
                chapterTitle = currentCh?.title ?: historyItem?.chapterTitle,
                pageIndex = targetStartPage,
                pageCount = fetchedPages.size
            )
            kotlinx.coroutines.delay(60)
            isChapterSettled = true
        }
    }

    // Track current page for HUD and progress saving
    val currentPageIndex by remember(activeChapterId, readMode, verticalListState, pagerState, pages.size) {
        derivedStateOf {
            val maxIdx = (pages.size - 1).coerceAtLeast(0)
            if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                verticalListState.firstVisibleItemIndex.coerceIn(0, maxIdx)
            } else {
                pagerState.currentPage.coerceIn(0, maxIdx)
            }
        }
    }

    val bookmarkedPageIndices = remember(activeMangaId, activeChapterId, vm.mangaBookmarks) {
        vm.mangaBookmarks.filter { bm ->
            bm.mangaId == activeMangaId &&
            bm.bookmarkType == com.nyyrox.aniverse.data.manga.MangaBookmarkType.PAGE &&
            (bm.chapterId == activeChapterId || (activeChapterId.isNotBlank() && com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(bm.chapterId.orEmpty()) == com.nyyrox.aniverse.data.manga.MangaRepository.cleanChapterId(activeChapterId)))
        }.mapNotNull { it.pageIndex }.toSet()
    }

    // Save reading progress continuously as page advances
    LaunchedEffect(currentPageIndex, pages.size, isChapterSettled) {
        if (isChapterSettled && pages.isNotEmpty()) {
            saveCurrentProgress()
        }
    }

    // Auto-hide HUD after 5 seconds of inactivity
    LaunchedEffect(showHud) {
        if (showHud) {
            kotlinx.coroutines.delay(5000)
            showHud = false
        }
    }

    BackHandler(enabled = true) {
        when {
            showSettingsSheet -> showSettingsSheet = false
            showChapterSheet -> showChapterSheet = false
            else -> {
                saveCurrentProgress()
                onBack()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerBgColor)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || showChapterSheet || showSettingsSheet) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.Menu -> {
                        if (!showHud) {
                            showHud = true
                            true
                        } else false
                    }
                    Key.DirectionLeft, Key.PageUp -> {
                        if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                            scope.launch { verticalListState.animateScrollBy(-800f) }
                        } else {
                            val target = if (readMode.isRtl) {
                                (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                            } else {
                                (pagerState.currentPage - 1).coerceAtLeast(0)
                            }
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                        true
                    }
                    Key.DirectionRight, Key.PageDown -> {
                        if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                            scope.launch { verticalListState.animateScrollBy(800f) }
                        } else {
                            val target = if (readMode.isRtl) {
                                (pagerState.currentPage - 1).coerceAtLeast(0)
                            } else {
                                (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                            }
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                        true
                    }
                    Key.DirectionUp -> {
                        if (!showHud && readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                            scope.launch { verticalListState.animateScrollBy(-550f) }
                            true
                        } else false
                    }
                    Key.DirectionDown -> {
                        if (!showHud && readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                            scope.launch { verticalListState.animateScrollBy(550f) }
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .pointerInput(readMode, pages.size) {
                detectTapGestures(
                    onTap = { offset ->
                        val screenWidth = size.width.toFloat()
                        if (screenWidth > 0f) {
                            val leftThreshold = screenWidth * 0.30f
                            val rightThreshold = screenWidth * 0.70f
                            when {
                                offset.x < leftThreshold -> {
                                    if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                                        scope.launch {
                                            verticalListState.animateScrollBy(-800f)
                                        }
                                    } else if (readMode.isRtl) {
                                        // In RTL Manga, tapping left advances forward
                                        scope.launch {
                                            val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                            pagerState.animateScrollToPage(next)
                                        }
                                    } else {
                                        // In LTR Paged, tapping left goes backward
                                        scope.launch {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            pagerState.animateScrollToPage(prev)
                                        }
                                    }
                                }
                                offset.x > rightThreshold -> {
                                    if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                                        scope.launch {
                                            verticalListState.animateScrollBy(800f)
                                        }
                                    } else if (readMode.isRtl) {
                                        // In RTL Manga, tapping right goes backward
                                        scope.launch {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            pagerState.animateScrollToPage(prev)
                                        }
                                    } else {
                                        // In LTR Paged, tapping right advances forward
                                        scope.launch {
                                            val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                            pagerState.animateScrollToPage(next)
                                        }
                                    }
                                }
                                else -> {
                                    showHud = !showHud
                                }
                            }
                        } else {
                            showHud = !showHud
                        }
                    }
                )
            }
    ) {
        if (loading) {
            val cachedPoster = info?.poster?.takeIf { it.isNotBlank() }
                ?: vm.pendingMangaPosterHint?.takeIf { it.isNotBlank() }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF141416)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!cachedPoster.isNullOrBlank()) {
                            AsyncImage(
                                model = cachedPoster,
                                contentDescription = info?.title ?: vm.pendingMangaTitleHint ?: "Manga",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .clip(CircleShape),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.16f)
                    )
                    Text(
                        text = "Loading pages…",
                        color = Color(0xFF9A9AA0),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else if (pages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = error ?: "No pages available", color = Color.White, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(OttPillShape)
                                .background(Color(0x33FFFFFF))
                                .zenkaiFocus(shape = OttPillShape)
                                .mochyPress {
                                    saveCurrentProgress()
                                    onBack()
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(text = "Go Back", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .zenkaiFocus(shape = CircleShape)
                                .mochyPress { retryKey++ }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(text = "Retry", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // ÔöÇÔöÇ Manga Page Display with Interactive Pinch-to-Zoom ÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇ
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (readerScale * zoom).coerceIn(1f, 4.5f)
                            readerScale = newScale
                            if (newScale > 1.05f) {
                                val maxOffsetX = 1200f * (newScale - 1f)
                                val maxOffsetY = 1800f * (newScale - 1f)
                                readerOffsetX = (readerOffsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                readerOffsetY = (readerOffsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                            } else {
                                readerOffsetX = 0f
                                readerOffsetY = 0f
                            }
                        }
                    }
                    .pointerInput(readMode, pages.size) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (readerScale > 1.1f) {
                                    readerScale = 1f
                                    readerOffsetX = 0f
                                    readerOffsetY = 0f
                                } else {
                                    readerScale = 2.2f
                                }
                            },
                            onTap = { offset ->
                                val screenWidth = size.width.toFloat()
                                if (screenWidth > 0f) {
                                    val leftThreshold = screenWidth * 0.25f
                                    val rightThreshold = screenWidth * 0.75f
                                    when {
                                        offset.x < leftThreshold -> {
                                            if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                                                scope.launch {
                                                    verticalListState.animateScrollBy(-800f)
                                                }
                                            } else if (readMode.isRtl) {
                                                // In RTL Manga, tapping left advances forward
                                                scope.launch {
                                                    val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                                    pagerState.animateScrollToPage(next)
                                                }
                                            } else {
                                                // In LTR Paged, tapping left goes backward
                                                scope.launch {
                                                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                                    pagerState.animateScrollToPage(prev)
                                                }
                                            }
                                        }
                                        offset.x > rightThreshold -> {
                                            if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                                                scope.launch {
                                                    verticalListState.animateScrollBy(800f)
                                                }
                                            } else if (readMode.isRtl) {
                                                // In RTL Manga, tapping right goes backward
                                                scope.launch {
                                                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                                    pagerState.animateScrollToPage(prev)
                                                }
                                            } else {
                                                // In LTR Paged, tapping right advances forward
                                                scope.launch {
                                                    val next = (pagerState.currentPage + 1).coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                                    pagerState.animateScrollToPage(next)
                                                }
                                            }
                                        }
                                        else -> {
                                            showHud = !showHud
                                        }
                                    }
                                } else {
                                    showHud = !showHud
                                }
                            }
                        )
                    }
                    .graphicsLayer(
                        scaleX = readerScale,
                        scaleY = readerScale,
                        translationX = readerOffsetX,
                        translationY = readerOffsetY
                    )
            ) {
                key(activeChapterId) {
                    if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                        // Mode 1: Vertical Continuous Webtoon Scroll
                        LazyColumn(
                            state = verticalListState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = pages,
                                key = { index, url -> "$activeChapterId-$index-$url" }
                            ) { index, pageUrl ->
                                MangaPageItem(
                                    pageUrl = pageUrl,
                                    pageIndex = index,
                                    context = context,
                                    headers = getMangaHeadersForUrl(pageUrl),
                                    isWebtoon = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(readerBgColor)
                                        .padding(vertical = pageGapDp)
                                )
                            }

                            // Next chapter trigger at the bottom of the column
                            if (hasNextChapter) {
                                item(key = "next_chapter_trigger_$activeChapterId") {
                                    val nextChapter = chapters[currentChapterIndex + 1]
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp, horizontal = 24.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(OttSurfaceElevated)
                                            
                                            .clickable {
                                                saveCurrentProgress()
                                                val cleanNextId = MangaRepository.cleanChapterId(nextChapter.chapterId)
                                                activeChapterId = cleanNextId
                                                onSelectChapter(cleanNextId)
                                            }
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Next: Chapter ${nextChapter.number}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OttPrimary
                                            )
                                            Icon(
                                                Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = OttPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Mode 2: Horizontal Paginated Swipe — 3D page flip (RTL/LTR) when enabled
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize().background(readerBgColor),
                            pageSpacing = pageGapDp,
                            reverseLayout = readMode.isRtl,
                            key = { pageIndex -> "$activeChapterId-$pageIndex-${pages.getOrNull(pageIndex).orEmpty()}" }
                        ) { pageIndex ->
                            val pageUrl = pages.getOrNull(pageIndex).orEmpty()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zenkaiPageFlipTransition(
                                        pagerState = pagerState,
                                        page = pageIndex,
                                        isRtl = readMode.isRtl,
                                        enabled = pageFlipAnimation
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                MangaPageItem(
                                    pageUrl = pageUrl,
                                    pageIndex = pageIndex,
                                    context = context,
                                    headers = getMangaHeadersForUrl(pageUrl),
                                    isWebtoon = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            } // Close Zoom Box

            // ÔöÇÔöÇ Top Header HUD ÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇÔöÇ
            AnimatedVisibility(
                visible = showHud,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF2070A0F),
                                    Color(0xCC070A0F),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = {
                                    saveCurrentProgress()
                                    onBack()
                                },
                                modifier = Modifier.zenkaiFocus(CircleShape)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info?.title ?: "Manga",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Chapter ${currentChapter?.number ?: ""} • Page ${currentPageIndex + 1}/${pages.size}",
                                    fontSize = 11.sp,
                                    color = OttPrimary,
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Right actions: Bookmark, Download & Save Menu, Chapters, Settings
                        val downloadTasks by vm.downloadManager.tasks.collectAsState()
                        val isChapterDownloaded = remember(downloadTasks, activeChapterId) {
                            vm.downloadManager.isMangaChapterDownloaded(activeMangaId, activeChapterId)
                        }
                        val isChapterDownloading = remember(downloadTasks, activeChapterId) {
                            downloadTasks.any { it.itemId == activeMangaId && it.chapterId == activeChapterId && it.status == com.nyyrox.aniverse.data.download.DownloadStatus.DOWNLOADING }
                        }
                        var showDownloadMenu by remember { mutableStateOf(false) }
                        var showBookmarkMenu by remember { mutableStateOf(false) }

                        val isPageBookmarked = remember(activeMangaId, activeChapterId, currentPageIndex, vm.mangaBookmarks) {
                            vm.isPageBookmarked(activeMangaId, activeChapterId, currentPageIndex)
                        }
                        val isChapterBookmarked = remember(activeMangaId, activeChapterId, vm.mangaBookmarks) {
                            vm.isChapterBookmarked(activeMangaId, activeChapterId)
                        }
                        val isSeriesBookmarked = remember(activeMangaId, vm.mangaBookmarks) {
                            vm.isMangaBookmarked(activeMangaId)
                        }
                        val hasAnyBookmark = isPageBookmarked || isChapterBookmarked || isSeriesBookmarked

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // 1. 3-Tier Bookmark Dropdown Button (Page, Chapter, Series)
                            Box {
                                IconButton(onClick = { showBookmarkMenu = true }) {
                                    Icon(
                                        imageVector = if (hasAnyBookmark) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Bookmark Options",
                                        tint = when {
                                            isPageBookmarked -> Color(0xFF4FC3F7)
                                            isChapterBookmarked -> OttAccentGold
                                            isSeriesBookmarked -> OttPrimary
                                            else -> Color.White
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showBookmarkMenu,
                                    onDismissRequest = { showBookmarkMenu = false },
                                    modifier = Modifier
                                        .background(Color(0xFF161B26))
                                        
                                ) {
                                    // Option 1: Bookmark Current Page
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = if (isPageBookmarked) "Remove Page Bookmark" else "Bookmark Current Page",
                                                    color = if (isPageBookmarked) Color(0xFF4FC3F7) else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "Ch. ${currentChapter?.number ?: ""} • Pg ${currentPageIndex + 1}",
                                                    color = OttSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = null,
                                                tint = Color(0xFF4FC3F7),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showBookmarkMenu = false
                                            vm.toggleMangaBookmark(
                                                mangaId = activeMangaId,
                                                title = info?.title ?: "Manga",
                                                poster = info?.poster,
                                                type = info?.type ?: "Manga",
                                                bookmarkType = com.nyyrox.aniverse.data.manga.MangaBookmarkType.PAGE,
                                                chapterId = activeChapterId,
                                                chapterNumber = currentChapter?.number ?: "",
                                                pageIndex = currentPageIndex,
                                                pageCount = pages.size,
                                                latestChapter = "Ch ${currentChapter?.number ?: ""} • Pg ${currentPageIndex + 1}"
                                            )
                                        }
                                    )

                                    // Option 2: Bookmark Current Chapter
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = if (isChapterBookmarked) "Remove Chapter Bookmark" else "Bookmark Chapter",
                                                    color = if (isChapterBookmarked) OttAccentGold else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "Chapter ${currentChapter?.number ?: ""}",
                                                    color = OttSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isChapterBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = null,
                                                tint = OttAccentGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showBookmarkMenu = false
                                            vm.toggleMangaBookmark(
                                                mangaId = activeMangaId,
                                                title = info?.title ?: "Manga",
                                                poster = info?.poster,
                                                type = info?.type ?: "Manga",
                                                bookmarkType = com.nyyrox.aniverse.data.manga.MangaBookmarkType.CHAPTER,
                                                chapterId = activeChapterId,
                                                chapterNumber = currentChapter?.number ?: "",
                                                latestChapter = "Chapter ${currentChapter?.number ?: ""}"
                                            )
                                        }
                                    )

                                    // Option 3: Bookmark Entire Manga Series
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = if (isSeriesBookmarked) "Remove Series Bookmark" else "Bookmark Manga Series",
                                                    color = if (isSeriesBookmarked) OttPrimary else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = info?.title ?: "Series",
                                                    color = OttSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isSeriesBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = null,
                                                tint = OttPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showBookmarkMenu = false
                                            vm.toggleMangaBookmark(
                                                mangaId = activeMangaId,
                                                title = info?.title ?: "Manga",
                                                poster = info?.poster,
                                                type = info?.type ?: "Manga",
                                                bookmarkType = com.nyyrox.aniverse.data.manga.MangaBookmarkType.SERIES,
                                                latestChapter = "Ch ${currentChapter?.number ?: ""}"
                                            )
                                        }
                                    )
                                }
                            }

                            // 2. Download / Save Dropdown Menu
                            Box {
                                IconButton(onClick = { showDownloadMenu = true }) {
                                    if (isSavingPage || isChapterDownloading) {
                                        CircularProgressIndicator(
                                            color = if (isSavingPage) Color(0xFF4FC3F7) else OttAccentGold,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp).padding(2.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isChapterDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                            contentDescription = "Save & Download Options",
                                            tint = if (isChapterDownloaded) OttAccentGold else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showDownloadMenu,
                                    onDismissRequest = { showDownloadMenu = false },
                                    modifier = Modifier
                                        .background(Color(0xFF161B26))
                                        
                                ) {
                                    // Save Current Page Option
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = "Save Current Page",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "Page ${currentPageIndex + 1} to Gallery",
                                                    color = OttSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Image,
                                                contentDescription = null,
                                                tint = Color(0xFF4FC3F7),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showDownloadMenu = false
                                            val url = pages.getOrNull(currentPageIndex)
                                            if (!url.isNullOrBlank() && !isSavingPage) {
                                                isSavingPage = true
                                                scope.launch {
                                                    saveMangaPageToGallery(
                                                        context = context,
                                                        pageUrl = url,
                                                        mangaTitle = info?.title ?: "Manga",
                                                        pageIndex = currentPageIndex,
                                                        headers = if (!url.startsWith("file://") && !url.startsWith("/"))
                                                            mapOf("User-Agent" to "Mozilla/5.0", "Referer" to "https://weebcentral.com/")
                                                        else emptyMap()
                                                    )
                                                    isSavingPage = false
                                                }
                                            }
                                        }
                                    )

                                    // Save / Download Chapter Option
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = if (isChapterDownloaded) "Chapter Downloaded" else if (isChapterDownloading) "Downloading Chapter..." else "Save Chapter Offline",
                                                    color = if (isChapterDownloaded) OttAccentGold else Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "Chapter ${currentChapter?.number ?: ""}",
                                                    color = OttSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isChapterDownloaded) Icons.Default.CheckCircle else Icons.Default.FileDownload,
                                                contentDescription = null,
                                                tint = if (isChapterDownloaded) OttAccentGold else Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showDownloadMenu = false
                                            if (!isChapterDownloaded && !isChapterDownloading) {
                                                vm.downloadMangaChapter(
                                                    activeMangaId,
                                                    info?.title ?: activeMangaId,
                                                    info?.poster ?: "",
                                                    activeChapterId,
                                                    "Chapter ${currentChapter?.number ?: ""}"
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            // 3. Chapters Drawer Button
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x2EFFFFFF))
                                    .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                    .mochyPress { showChapterSheet = true }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Menu,
                                        contentDescription = "Chapters",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Chapters",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // 4. Reader Settings Button
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.zenkaiFocus(CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ── Bottom Footer HUD ──────────────────────────────────────
            AnimatedVisibility(
                visible = showHud,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xCC070A0F),
                                    Color(0xF2070A0F)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Highlighted Continuous Page Progress Line
                        if (pages.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(Color(0x26FFFFFF))
                            ) {
                                val progress = ((currentPageIndex + 1).toFloat() / pages.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(1.5.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    OttPrimary.copy(alpha = 0.7f),
                                                    OttPrimary
                                                )
                                            )
                                        )
                                )
                            }
                        }

                        // Slider + Prominently Highlighted Page Number Badges
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isCurPageBookmarked = currentPageIndex in bookmarkedPageIndices

                            // Active Page Highlight Badge (turns sky blue with bookmark icon if current page is bookmarked)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isCurPageBookmarked) Color(0xFF232326) else Color(0xFF1C1C1F))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (isCurPageBookmarked) {
                                        Icon(
                                            Icons.Default.Bookmark,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = "${currentPageIndex + 1}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            BoxWithConstraints(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                val totalWidth = maxWidth
                                val maxPageIdx = (pages.size - 1).coerceAtLeast(1)

                                Slider(
                                    value = currentPageIndex.toFloat(),
                                    onValueChange = { targetPage ->
                                        val page = targetPage.toInt()
                                        scope.launch {
                                            if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                                                verticalListState.scrollToItem(page)
                                            } else {
                                                pagerState.scrollToPage(page)
                                            }
                                        }
                                    },
                                    valueRange = 0f..maxPageIdx.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Highlight bookmarks on slider track
                                if (pages.size > 1 && bookmarkedPageIndices.isNotEmpty()) {
                                    val thumbPadding = 10.dp
                                    val trackUsableWidth = totalWidth - (thumbPadding * 2)
                                    bookmarkedPageIndices.forEach { bmPageIdx ->
                                        val fraction = (bmPageIdx.toFloat() / maxPageIdx.toFloat()).coerceIn(0f, 1f)
                                        val markerOffset = thumbPadding + (trackUsableWidth * fraction)
                                        Box(
                                            modifier = Modifier
                                                .offset(x = markerOffset - 2.dp)
                                                .size(width = 4.dp, height = 14.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(0xFF38BDF8))
                                        )
                                    }
                                }
                            }

                            // Total Pages Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x18FFFFFF))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${pages.size}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OttSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Navigation: Previous Chapter & Next Chapter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Prev Chapter
                            Box(
                                modifier = Modifier
                                    .clip(OttPillShape)
                                    .background(if (hasPreviousChapter) OttSurfaceElevated else Color.Transparent)
                                    .zenkaiFocus(shape = OttPillShape)
                                    .clickable(enabled = hasPreviousChapter) {
                                        val prev = chapters.getOrNull(currentChapterIndex - 1)
                                        if (prev != null) {
                                            saveCurrentProgress()
                                            val cleanPrev = MangaRepository.cleanChapterId(prev.chapterId)
                                            activeChapterId = cleanPrev
                                            onSelectChapter(cleanPrev)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.ChevronLeft,
                                        contentDescription = null,
                                        tint = if (hasPreviousChapter) Color.White else Color.Gray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Prev Chapter",
                                        fontSize = 11.sp,
                                        color = if (hasPreviousChapter) Color.White else Color.Gray,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Auto-Scroll Pill Toggle
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isAutoScrolling) OttPrimary else Color(0x28FFFFFF))
                                    .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                                    .mochyPress { isAutoScrolling = !isAutoScrolling }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(
                                        imageVector = if (isAutoScrolling) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                        contentDescription = "Auto Scroll",
                                        tint = if (isAutoScrolling) Color.Black else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isAutoScrolling) "Auto On" else "Auto Scroll",
                                        color = if (isAutoScrolling) Color.Black else Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            // Next Chapter
                            Box(
                                modifier = Modifier
                                    .clip(OttPillShape)
                                    .background(if (hasNextChapter) OttSurfaceElevated else Color.Transparent)
                                    .zenkaiFocus(shape = OttPillShape)
                                    .clickable(enabled = hasNextChapter) {
                                        val next = chapters.getOrNull(currentChapterIndex + 1)
                                        if (next != null) {
                                            saveCurrentProgress()
                                            val cleanNext = MangaRepository.cleanChapterId(next.chapterId)
                                            activeChapterId = cleanNext
                                            onSelectChapter(cleanNext)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Next Chapter",
                                        fontSize = 11.sp,
                                        color = if (hasNextChapter) Color.White else Color.Gray,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = if (hasNextChapter) Color.White else Color.Gray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

            // Floating Auto-Scroll Speed & Timer Control Pill
            AnimatedVisibility(
                visible = isAutoScrolling,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showHud) 112.dp else 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xF0181316))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .mochyPress { isAutoScrolling = !isAutoScrolling }
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            ,
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAutoScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "-",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { autoScrollSpeed = (autoScrollSpeed - 0.5f).coerceAtLeast(0.5f) }
                                    .padding(horizontal = 4.dp)
                            )
                            Text(
                                text = "%.1fx".format(java.util.Locale.US, autoScrollSpeed),
                                color = OttPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "+",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { autoScrollSpeed = (autoScrollSpeed + 0.5f).coerceAtMost(6.0f) }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "-",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { autoFlipSeconds = (autoFlipSeconds - 1).coerceAtLeast(2) }
                                    .padding(horizontal = 4.dp)
                            )
                            Text(
                                text = "${autoFlipSeconds}s",
                                color = OttPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "+",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { autoFlipSeconds = (autoFlipSeconds + 1).coerceAtMost(30) }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .mochyPress { isAutoScrolling = false }
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            ,
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Stop",
                            tint = Color.LightGray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        // ── Chapter Selector Modal Bottom Sheet (Liquid Glass Styling) ────
        if (showChapterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showChapterSheet = false },
                sheetState = rememberModalBottomSheetState(),
                containerColor = Color(0xFF141416),
                scrimColor = Color(0x80000000),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, bottom = 6.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x40FFFFFF))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Chapters",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .clip(OttPillShape)
                                .background(Color(0x22FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${chapters.size} available",
                                fontSize = 11.sp,
                                color = OttSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(chapters) { index, ch ->
                            val isSelected = MangaRepository.cleanChapterId(ch.chapterId) == activeChapterId
                            val isChBookmarked = vm.isChapterBookmarked(activeMangaId, ch.chapterId) || vm.isChapterBookmarked(activeMangaId, MangaRepository.cleanChapterId(ch.chapterId))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isSelected -> Color(0x3338BDF8)
                                            isChBookmarked -> Color(0x280284C7)
                                            else -> Color(0x1AFFFFFF)
                                        }
                                    )
                                    .clickable {
                                        saveCurrentProgress()
                                        showChapterSheet = false
                                        val cleanChId = MangaRepository.cleanChapterId(ch.chapterId)
                                        activeChapterId = cleanChId
                                        onSelectChapter(cleanChId)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isChBookmarked) {
                                            Icon(
                                                Icons.Default.Bookmark,
                                                contentDescription = "Bookmarked",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "Chapter ${ch.number}",
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected || isChBookmarked) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected || isChBookmarked) Color.White else Color(0xFF9A9AA0),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                vm.toggleMangaBookmark(
                                                    mangaId = activeMangaId,
                                                    title = info?.title ?: "Manga",
                                                    poster = info?.poster,
                                                    type = info?.type ?: "Manga",
                                                    bookmarkType = com.nyyrox.aniverse.data.manga.MangaBookmarkType.CHAPTER,
                                                    chapterId = ch.chapterId,
                                                    chapterNumber = ch.number,
                                                    latestChapter = "Chapter ${ch.number}"
                                                )
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isChBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Bookmark Chapter",
                                                tint = if (isChBookmarked) Color(0xFF38BDF8) else Color(0x66FFFFFF),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        if (isChBookmarked && !isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(OttPillShape)
                                                    .background(Color(0xFF38BDF8))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "BOOKMARKED",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.Black
                                                )
                                            }
                                        }

                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(OttPillShape)
                                                    .background(OttPrimary)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "READING",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.Black
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Unified Material 3 Reader Settings Sheet ──────────────────────────────────
    if (showSettingsSheet) {
        com.nyyrox.aniverse.ui.components.ZenkaiUnifiedReaderSettingsSheet(
            title = "Reader Settings",
            isNovel = false,
            readingModeOptions = listOf(
                MangaReaderMode.VERTICAL_WEBTOON.name to "Long strip",
                MangaReaderMode.HORIZONTAL_RTL.name to "Paged (RTL)",
                MangaReaderMode.HORIZONTAL_LTR.name to "Paged (LTR)"
            ),
            selectedReadingMode = if (readMode == MangaReaderMode.HORIZONTAL_PAGED) MangaReaderMode.HORIZONTAL_RTL.name else readMode.name,
            onSelectReadingMode = { key ->
                readMode = runCatching { MangaReaderMode.valueOf(key) }.getOrDefault(MangaReaderMode.VERTICAL_WEBTOON)
            },
            tapZoneMode = tapZoneMode,
            onSelectTapZoneMode = { mode ->
                tapZoneMode = mode
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, tapZones = mode)
                }
            },
            scaleOptions = listOf(
                "FIT_SCREEN" to "Fit screen",
                "FIT_WIDTH" to "Fit width",
                "FIT_HEIGHT" to "Fit height"
            ),
            selectedScale = scaleType,
            onSelectScale = { sc ->
                scaleType = sc
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, scaleType = sc)
                }
            },
            gapOptions = listOf(0 to "None", 1 to "Small", 2 to "Medium"),
            selectedGapIdx = pageGapIndex,
            onSelectGapIdx = { pageGapIndex = it },
            bgOptions = listOf(
                "Black" to Color.Black,
                "Dark" to Color(0xFF0C0E14),
                "Sepia" to Color(0xFF2C1F0E),
                "White" to Color(0xFFF5F0E8)
            ),
            selectedBgIndex = bgColorIndex,
            onSelectBgIndex = { bgColorIndex = it },
            pageFlipAnimation = pageFlipAnimation,
            onTogglePageFlipAnimation = { en ->
                pageFlipAnimation = en
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, pageFlipAnim = en)
                }
            },
            showPageNumber = showPageNumber,
            onToggleShowPageNumber = { en ->
                showPageNumber = en
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, showPageNum = en)
                }
            },
            fullscreen = fullscreen,
            onToggleFullscreen = { en ->
                fullscreen = en
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, fullscreen = en)
                }
            },
            keepScreenOn = keepScreenOn,
            onToggleKeepScreenOn = { en ->
                keepScreenOn = en
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, keepScreenOn = en)
                }
            },
            brightness = brightness,
            onBrightnessChange = { b ->
                brightness = b
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, brightness = b)
                }
            },
            filterOptions = listOf(
                "NONE" to "Original",
                "GRAYSCALE" to "Grayscale",
                "INVERTED" to "Inverted"
            ),
            selectedFilter = filterMode,
            onSelectFilter = { fm ->
                filterMode = fm
                scope.launch {
                    com.nyyrox.aniverse.util.UserPreferences.saveMangaReaderExtras(context, filterMode = fm)
                }
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MangaReaderSettingsSheet(
    bgColorIndex: Int,
    onBgColorChange: (Int) -> Unit,
    pageGapIndex: Int,
    onPageGapChange: (Int) -> Unit,
    readMode: MangaReaderMode,
    onSelectReadMode: (MangaReaderMode) -> Unit,
    autoScrollSpeed: Float,
    onAutoScrollSpeedChange: (Float) -> Unit,
    autoFlipSeconds: Int,
    onAutoFlipSecondsChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF141416),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text("Reader Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)

            // 1. Reading Mode & Direction Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Reading Mode & Direction", fontSize = 12.sp, color = Color(0xFF9A9AA0))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isWebtoon = readMode == MangaReaderMode.VERTICAL_WEBTOON
                    val isRtl = readMode == MangaReaderMode.HORIZONTAL_RTL || readMode == MangaReaderMode.HORIZONTAL_PAGED
                    val isLtr = readMode == MangaReaderMode.HORIZONTAL_LTR

                    // 1. Webtoon Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .mochyPress { onSelectReadMode(MangaReaderMode.VERTICAL_WEBTOON) }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isWebtoon) Color.White else Color(0xFF1C1C1F))
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = if (isWebtoon) Color.Black else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Webtoon",
                                fontSize = 11.5.sp,
                                fontWeight = if (isWebtoon) FontWeight.Bold else FontWeight.Medium,
                                color = if (isWebtoon) Color.Black else Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "Vertical",
                                fontSize = 9.5.sp,
                                color = if (isWebtoon) Color.Black.copy(alpha = 0.65f) else Color(0xFF9A9AA0),
                                maxLines = 1
                            )
                        }
                    }

                    // 2. Right to Left (Manga RTL) Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .mochyPress { onSelectReadMode(MangaReaderMode.HORIZONTAL_RTL) }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isRtl) Color.White else Color(0xFF1C1C1F))
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = if (isRtl) Color.Black else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Manga (RTL)",
                                fontSize = 11.5.sp,
                                fontWeight = if (isRtl) FontWeight.Bold else FontWeight.Medium,
                                color = if (isRtl) Color.Black else Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "Right to Left",
                                fontSize = 9.5.sp,
                                color = if (isRtl) Color.Black.copy(alpha = 0.65f) else Color(0xFF9A9AA0),
                                maxLines = 1
                            )
                        }
                    }

                    // 3. Left to Right (Paged LTR) Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .mochyPress { onSelectReadMode(MangaReaderMode.HORIZONTAL_LTR) }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isLtr) Color.White else Color(0xFF1C1C1F))
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = if (isLtr) Color.Black else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Paged (LTR)",
                                fontSize = 11.5.sp,
                                fontWeight = if (isLtr) FontWeight.Bold else FontWeight.Medium,
                                color = if (isLtr) Color.Black else Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "Left to Right",
                                fontSize = 9.5.sp,
                                color = if (isLtr) Color.Black.copy(alpha = 0.65f) else Color(0xFF9A9AA0),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Auto-Scroll Settings
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (readMode == MangaReaderMode.VERTICAL_WEBTOON) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto Scroll Speed", fontSize = 12.sp, color = Color(0xFF9A9AA0))
                        Text(
                            "%.1fx".format(java.util.Locale.US, autoScrollSpeed),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Slider(
                        value = autoScrollSpeed,
                        onValueChange = onAutoScrollSpeedChange,
                        valueRange = 0.5f..6.0f,
                        steps = 10,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                        )
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Page Flip Interval", fontSize = 12.sp, color = Color(0xFF9A9AA0))
                        Text(
                            "${autoFlipSeconds}s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Slider(
                        value = autoFlipSeconds.toFloat(),
                        onValueChange = { onAutoFlipSecondsChange(it.toInt()) },
                        valueRange = 2f..20f,
                        steps = 8,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                        )
                    )
                }
            }

            // 2. Background Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Background", fontSize = 12.sp, color = Color(0xFF9A9AA0))
                val bgLabels = listOf("Black", "Dark", "Sepia", "White")
                val bgSwatches = listOf(Color.Black, Color(0xFF141416), Color(0xFF2C1F0E), Color(0xFFF5F0E8))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bgLabels.forEachIndexed { i, label ->
                        val sel = bgColorIndex == i
                        Box(
                            modifier = Modifier
                                .mochyPress { onBgColorChange(i) }
                                .clip(CircleShape)
                                .background(bgSwatches[i])
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (i >= 3) Color(0xFF1A1A1A) else Color.White
                            )
                        }
                    }
                }
            }

            // 3. Page Gap Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Page Gap", fontSize = 12.sp, color = Color(0xFF9A9AA0))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("None", "Small", "Medium").forEachIndexed { i, label ->
                        val sel = pageGapIndex == i
                        Box(
                            modifier = Modifier
                                .mochyPress { onPageGapChange(i) }
                                .clip(CircleShape)
                                .background(if (sel) Color.White else Color(0xFF1C1C1F))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) Color.Black else Color(0xFF9A9AA0)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MangaPageItem(
    pageUrl: String,
    pageIndex: Int,
    context: android.content.Context,
    headers: NetworkHeaders,
    isWebtoon: Boolean,
    modifier: Modifier = Modifier
) {
    var attempt by remember(pageUrl) { mutableIntStateOf(0) }
    var userRetryNonce by remember(pageUrl) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val sanitizedUrl = remember(pageUrl, attempt, userRetryNonce) {
        val trimmed = pageUrl.trim().replace(" ", "%20")
        val lower = trimmed.lowercase()
        when {
            attempt == 0 && userRetryNonce == 0 -> {
                if (lower.contains("demonic") || lower.contains("readermc") || lower.contains("mangareadon") || lower.contains("comick")) {
                    MangaRepository.proxyImageUrl(trimmed)
                } else {
                    trimmed
                }
            }
            attempt == 1 && userRetryNonce == 0 -> MangaRepository.proxyImageUrl(trimmed)
            else -> {
                val proxied = MangaRepository.proxyImageUrl(trimmed)
                val sep = if (proxied.contains("?")) "&" else "?"
                "$proxied${sep}retry=${attempt}_${userRetryNonce}"
            }
        }
    }

    val pageRequest = remember(sanitizedUrl) {
        val builder = ImageRequest.Builder(context)
        if (sanitizedUrl.startsWith("http://") || sanitizedUrl.startsWith("https://")) {
            builder.data(sanitizedUrl)
            builder.httpHeaders(headers)
        } else {
            val cleanPath = sanitizedUrl.removePrefix("file://")
            builder.data(java.io.File(cleanPath))
        }
        builder.crossfade(true).build()
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = pageRequest,
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = if (isWebtoon) ContentScale.FillWidth else ContentScale.Fit,
            modifier = if (isWebtoon) Modifier.fillMaxWidth().wrapContentHeight() else Modifier.fillMaxSize(),
            loading = {
                Box(
                    modifier = if (isWebtoon) Modifier.fillMaxWidth().height(260.dp) else Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
                }
            },
            onError = {
                if (attempt < 3) {
                    scope.launch {
                        kotlinx.coroutines.delay(500L * (attempt + 1))
                        attempt++
                    }
                }
            },
            error = {
                Box(
                    modifier = (if (isWebtoon) Modifier.fillMaxWidth().height(240.dp) else Modifier.fillMaxSize())
                        .clickable {
                            userRetryNonce++
                            attempt = 1
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1C1C1F))
                            .padding(horizontal = 24.dp, vertical = 18.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Retry",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Page ${pageIndex + 1} failed to load",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(OttPrimary)
                                .clickable {
                                    userRetryNonce++
                                    attempt = 1
                                }
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tap to Retry",
                                color = Color.Black,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        )
    }
}

private suspend fun saveMangaPageToGallery(
    context: android.content.Context,
    pageUrl: String,
    mangaTitle: String,
    pageIndex: Int,
    headers: Map<String, String>
) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    try {
        val bytes: ByteArray = if (pageUrl.startsWith("file://") || pageUrl.startsWith("/")) {
            java.io.File(pageUrl.removePrefix("file://")).readBytes()
        } else {
            val client = okhttp3.OkHttpClient()
            val req = okhttp3.Request.Builder().url(pageUrl)
                .apply { headers.forEach { (k, v) -> addHeader(k, v) } }.build()
            client.newCall(req).execute().body?.bytes() ?: return@withContext
        }
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return@withContext
        val safe = mangaTitle.replace("[^\\w\\s-]".toRegex(), "").replace("\\s+".toRegex(), "_")
        val fileName = "${safe}_page${pageIndex + 1}.jpg"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                    "${android.os.Environment.DIRECTORY_PICTURES}/Zenkai")
                put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv
            ) ?: return@withContext
            context.contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
            }
            cv.clear()
            cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, cv, null, null)
        } else {
            val dir = java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_PICTURES), "Zenkai"
            ).apply { mkdirs() }
            java.io.File(dir, fileName).outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
            }
        }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            android.widget.Toast.makeText(context, "Page saved to Pictures/Zenkai",
                android.widget.Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            android.widget.Toast.makeText(context, "Failed to save page",
                android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}
