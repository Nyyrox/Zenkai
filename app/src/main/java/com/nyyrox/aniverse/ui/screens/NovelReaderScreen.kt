package com.nyyrox.aniverse.ui.screens
import com.nyyrox.aniverse.ui.theme.mochyPress
import kotlinx.coroutines.isActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
import com.nyyrox.aniverse.data.CurrentActivityMode
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectTapGestures
import com.nyyrox.aniverse.data.novel.NovelChapter
import com.nyyrox.aniverse.data.novel.NovelFontFamily
import com.nyyrox.aniverse.data.novel.NovelPageStyle
import com.nyyrox.aniverse.data.novel.NovelReaderSettings
import com.nyyrox.aniverse.data.novel.NovelReaderTheme
import com.nyyrox.aniverse.data.novel.NovelTextColor
import com.nyyrox.aniverse.data.novel.NovelTtsController
import com.nyyrox.aniverse.ui.theme.OttAccentGold
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.ui.theme.OttPrimary
import com.nyyrox.aniverse.ui.theme.OttTextPrimary
import com.nyyrox.aniverse.ui.theme.OttTextSecondary
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import androidx.compose.foundation.gestures.scrollBy

@Composable
fun NovelPaperBackground(
    pageStyle: NovelPageStyle,
    theme: NovelReaderTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (pageStyle) {
            NovelPageStyle.PLAIN -> {
                // Subtle warm gradient vignette around perimeter for organic depth
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.04f)),
                        center = Offset(w / 2f, h / 2f),
                        radius = (w.coerceAtLeast(h)) * 0.75f
                    ),
                    size = size
                )
            }
            NovelPageStyle.LINED -> {
                // 1. Notebook horizontal ruled lines
                val lineSpacing = 34.dp.toPx()
                val startY = 85.dp.toPx()
                val lineColor = theme.lineOrCrackColor.copy(alpha = 0.42f)
                var y = startY
                while (y < h - 40.dp.toPx()) {
                    drawLine(
                        color = lineColor,
                        start = Offset(16.dp.toPx(), y),
                        end = Offset(w - 16.dp.toPx(), y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += lineSpacing
                }

                // 2. Notebook red/accent left margin rule line
                val marginX = 46.dp.toPx()
                val marginColor = if (theme == NovelReaderTheme.LINED_NOTEBOOK) {
                    Color(0x66E53935)
                } else {
                    theme.accentColor.copy(alpha = 0.38f)
                }
                drawLine(
                    color = marginColor,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, h),
                    strokeWidth = 1.5.dp.toPx()
                )

                // 3. Notebook binder punch holes along the far left edge
                val holeX = 14.dp.toPx()
                val holeRadius = 4.5.dp.toPx()
                val holeColor = Color.Black.copy(alpha = 0.12f)
                val holeInnerShadow = Color.Black.copy(alpha = 0.22f)
                listOf(0.12f, 0.50f, 0.88f).forEach { frac ->
                    val holeY = h * frac
                    drawCircle(
                        color = holeInnerShadow,
                        radius = holeRadius,
                        center = Offset(holeX, holeY)
                    )
                    drawCircle(
                        color = holeColor,
                        radius = holeRadius - 1.dp.toPx(),
                        center = Offset(holeX, holeY)
                    )
                }
            }
            NovelPageStyle.CRACKED -> {
                // Antique parchment texture with hairline fissures and corner aged patina
                val crackColor = theme.lineOrCrackColor.copy(alpha = 0.55f)

                // Aged border burn / vignette
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x332B1808)),
                        center = Offset(w / 2f, h / 2f),
                        radius = (w.coerceAtLeast(h)) * 0.72f
                    ),
                    size = size
                )

                // Fissure 1: Top-Right aged branch
                val crack1 = Path().apply {
                    moveTo(w * 0.96f, 0f)
                    lineTo(w * 0.90f, h * 0.05f)
                    lineTo(w * 0.84f, h * 0.09f)
                    lineTo(w * 0.87f, h * 0.14f)
                    lineTo(w * 0.81f, h * 0.20f)
                    lineTo(w * 0.85f, h * 0.26f)
                }
                drawPath(crack1, crackColor, style = Stroke(width = 1.3f, cap = StrokeCap.Round))

                val subCrack1 = Path().apply {
                    moveTo(w * 0.90f, h * 0.05f)
                    lineTo(w * 0.98f, h * 0.08f)
                    moveTo(w * 0.84f, h * 0.09f)
                    lineTo(w * 0.76f, h * 0.11f)
                    lineTo(w * 0.73f, h * 0.15f)
                }
                drawPath(subCrack1, crackColor.copy(alpha = 0.38f), style = Stroke(width = 0.9f, cap = StrokeCap.Round))

                // Fissure 2: Bottom-Left aged branch
                val crack2 = Path().apply {
                    moveTo(0f, h * 0.86f)
                    lineTo(w * 0.08f, h * 0.83f)
                    lineTo(w * 0.14f, h * 0.87f)
                    lineTo(w * 0.22f, h * 0.82f)
                    lineTo(w * 0.29f, h * 0.85f)
                }
                drawPath(crack2, crackColor, style = Stroke(width = 1.3f, cap = StrokeCap.Round))

                val subCrack2 = Path().apply {
                    moveTo(w * 0.14f, h * 0.87f)
                    lineTo(w * 0.18f, h * 0.94f)
                    moveTo(w * 0.22f, h * 0.82f)
                    lineTo(w * 0.25f, h * 0.76f)
                }
                drawPath(subCrack2, crackColor.copy(alpha = 0.38f), style = Stroke(width = 0.9f, cap = StrokeCap.Round))

                // Fissure 3: Top-Left small hairline fracture
                val crack3 = Path().apply {
                    moveTo(w * 0.06f, 0f)
                    lineTo(w * 0.09f, h * 0.06f)
                    lineTo(w * 0.05f, h * 0.12f)
                    lineTo(w * 0.11f, h * 0.17f)
                }
                drawPath(crack3, crackColor.copy(alpha = 0.45f), style = Stroke(width = 1.1f, cap = StrokeCap.Round))

                // Fissure 4: Bottom-Right edge fracture
                val crack4 = Path().apply {
                    moveTo(w, h * 0.91f)
                    lineTo(w * 0.91f, h * 0.89f)
                    lineTo(w * 0.85f, h * 0.93f)
                    lineTo(w * 0.77f, h * 0.89f)
                }
                drawPath(crack4, crackColor.copy(alpha = 0.45f), style = Stroke(width = 1.1f, cap = StrokeCap.Round))
            }
            NovelPageStyle.DECKLED -> {
                // Vintage bound book styling: Spine curve shadow + double border rule
                // 1. Left spine vertical gradient
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.22f),
                            Color.Black.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        startX = 0f,
                        endX = 36.dp.toPx()
                    ),
                    size = size
                )

                // Right page leaf shadow
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.08f)
                        ),
                        startX = w - 16.dp.toPx(),
                        endX = w
                    ),
                    size = size
                )

                // 2. Elegant double folio borders
                val outerInset = 10.dp.toPx()
                val innerInset = 14.dp.toPx()
                val folioBorderColor = theme.lineOrCrackColor.copy(alpha = 0.45f)

                drawRect(
                    color = folioBorderColor,
                    topLeft = Offset(outerInset, outerInset),
                    size = Size(w - 2 * outerInset, h - 2 * outerInset),
                    style = Stroke(width = 1.dp.toPx())
                )

                drawRect(
                    color = folioBorderColor.copy(alpha = 0.30f),
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(w - 2 * innerInset, h - 2 * innerInset),
                    style = Stroke(width = 0.75.dp.toPx())
                )

                // Corner decorative diamond marks
                val cornerOffset = 12.dp.toPx()
                listOf(
                    Offset(cornerOffset, cornerOffset),
                    Offset(w - cornerOffset, cornerOffset),
                    Offset(cornerOffset, h - cornerOffset),
                    Offset(w - cornerOffset, h - cornerOffset)
                ).forEach { pt ->
                    drawCircle(
                        color = theme.accentColor.copy(alpha = 0.4f),
                        radius = 2.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelReaderScreen(
    vm: MainViewModel,
    novelSlug: String,
    chapterSlug: String,
    onBack: () -> Unit,
    onSelectChapter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        vm.setActivityMode(CurrentActivityMode.READING_NOVEL)
        onDispose {
            vm.setActivityMode(CurrentActivityMode.EXPLORING_APP)
            vm.updateCurrentActivity(null, null, null)
            vm.syncTimeSpentAndReadingToCloud()
        }
    }

    LaunchedEffect(novelSlug, chapterSlug) {
        vm.loadNovelChapter(novelSlug, chapterSlug)
    }

    val content = vm.activeChapterContent
    val settings = vm.novelReaderSettings
    val downloadTasks by vm.downloadManager.tasks.collectAsState()

    LaunchedEffect(content?.title, chapterSlug, novelSlug) {
        val novelName = novelSlug.replace("-", " ").split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
        val chName = content?.title?.ifBlank { null } ?: chapterSlug.replace("-", " ")
        val statusText = "Reading $novelName - $chName"
        vm.updateCurrentActivity(statusText, "NOVEL", novelSlug)
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showChapterDrawer by remember { mutableStateOf(false) }
    var showTtsSheet by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }

    val paragraphCount = content?.paragraphs?.size ?: 0
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { paragraphCount })
    var isAutoScrolling by remember { mutableStateOf(false) }
    var autoScrollSpeed by remember { mutableFloatStateOf(2.0f) }
    var autoFlipSeconds by remember { mutableIntStateOf(5) }

    val latestOnSelectChapter by rememberUpdatedState(onSelectChapter)
    val ttsController = remember {
        NovelTtsController(
            context = context,
            onAutoAdvanceChapter = { nextSlug -> latestOnSelectChapter(nextSlug) }
        )
    }
    DisposableEffect(ttsController) {
        onDispose { ttsController.release() }
    }
    val ttsState by ttsController.state.collectAsState()

    LaunchedEffect(
        settings.ttsSpeed,
        settings.ttsPitch,
        settings.ttsVoiceName,
        settings.ttsAutoNextChapter,
        settings.ttsSpeakChapterTitle
    ) {
        ttsController.updateSettings(
            speed = settings.ttsSpeed,
            pitch = settings.ttsPitch,
            voiceName = settings.ttsVoiceName,
            autoNextChapter = settings.ttsAutoNextChapter,
            speakChapterTitle = settings.ttsSpeakChapterTitle
        )
    }

    LaunchedEffect(content?.chapterSlug, content) {
        if (content != null) {
            ttsController.bindChapter(
                chapterSlug = content.chapterSlug,
                title = content.title,
                paragraphs = content.paragraphs,
                nextChapterSlug = content.nextChapterSlug
            )
        }
    }

    LaunchedEffect(showTtsSheet) {
        if (showTtsSheet) ttsController.ensureInitialized()
    }

    LaunchedEffect(ttsState.isActive) {
        if (ttsState.isActive) isAutoScrolling = false
    }

    LaunchedEffect(isAutoScrolling) {
        if (isAutoScrolling && ttsState.isSpeaking) {
            ttsController.pause()
        }
    }

    LaunchedEffect(ttsState.activeParagraphIndex, ttsState.isActive, settings.isContinuousScroll) {
        val activeIdx = ttsState.activeParagraphIndex ?: return@LaunchedEffect
        if (!ttsState.isActive) return@LaunchedEffect
        if (settings.isContinuousScroll) {
            val targetLazyIdx = activeIdx + 1
            val layoutInfo = listState.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetLazyIdx }
            val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
            val outOfComfortZone = visibleItem == null ||
                visibleItem.offset < layoutInfo.viewportStartOffset + 60 ||
                visibleItem.offset > layoutInfo.viewportStartOffset + (viewportHeight * 0.65f).toInt()
            if (outOfComfortZone) {
                try {
                    listState.animateScrollToItem(targetLazyIdx, scrollOffset = -120)
                } catch (_: Exception) {}
            }
        } else {
            val total = pagerState.pageCount
            if (activeIdx in 0 until total && pagerState.currentPage != activeIdx) {
                try {
                    pagerState.animateScrollToPage(activeIdx)
                } catch (_: Exception) {}
            }
        }
    }

    val toggleOrStartTts = {
        if (ttsState.isActive) {
            ttsController.togglePlayPause()
        } else {
            val startPara = if (settings.isContinuousScroll) {
                (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
            } else {
                pagerState.currentPage.coerceAtLeast(0)
            }
            ttsController.startFromParagraph(
                requestedIndex = startPara,
                speakTitlePrefix = startPara == 0 && settings.ttsSpeakChapterTitle
            )
        }
    }

    LaunchedEffect(isAutoScrolling, autoScrollSpeed, settings.isContinuousScroll) {
        if (isAutoScrolling && settings.isContinuousScroll) {
            while (isAutoScrolling && isActive) {
                try {
                    listState.scroll(androidx.compose.foundation.MutatePriority.Default) {
                        while (isAutoScrolling && this@LaunchedEffect.isActive) {
                            scrollBy(autoScrollSpeed * 2.2f)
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

    LaunchedEffect(isAutoScrolling, autoFlipSeconds, settings.isContinuousScroll) {
        if (isAutoScrolling && !settings.isContinuousScroll) {
            while (isAutoScrolling) {
                kotlinx.coroutines.delay(autoFlipSeconds * 1000L)
                if (!isAutoScrolling) break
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

    androidx.activity.compose.BackHandler(enabled = true) {
        when {
            showTtsSheet -> showTtsSheet = false
            showSettingsSheet -> showSettingsSheet = false
            showChapterDrawer -> showChapterDrawer = false
            !settings.isContinuousScroll && pagerState.currentPage > 0 -> {
                scope.launch {
                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                }
            }
            settings.isContinuousScroll && listState.firstVisibleItemIndex > 0 -> {
                scope.launch {
                    listState.animateScrollToItem((listState.firstVisibleItemIndex - 3).coerceAtLeast(0))
                }
            }
            else -> onBack()
        }
    }

    LaunchedEffect(chapterSlug) {
        listState.scrollToItem(0)
        pagerState.scrollToPage(0)
    }

    val effectiveTextColor = if (settings.customTextColor.color != Color.Unspecified) {
        settings.customTextColor.color
    } else {
        settings.theme.textColor
    }

    val effectiveSecondaryColor = if (settings.customTextColor.color != Color.Unspecified) {
        settings.customTextColor.color.copy(alpha = 0.65f)
    } else {
        settings.theme.secondaryColor
    }

    // Scroll progress calculation
    val readingProgress by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else {
                val current = listState.firstVisibleItemIndex
                (current.toFloat() / (total - 1).toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(settings.theme.backgroundColor)
    ) {
        if (vm.chapterContentLoading && content == null) {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0x60000000))
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                CircularProgressIndicator(
                    color = settings.theme.accentColor,
                    modifier = Modifier.size(36.dp).align(Alignment.Center)
                )
            }
            return@Box
        }

        if (vm.chapterContentError != null && content == null) {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0x60000000))
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Failed to Load Chapter", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = effectiveTextColor)
                        Spacer(Modifier.height(6.dp))
                        Text(vm.chapterContentError ?: "Unable to fetch chapter text", fontSize = 12.sp, color = effectiveSecondaryColor, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { vm.loadNovelChapter(novelSlug, chapterSlug) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                shape = OttPillShape
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { showChapterDrawer = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0x22FFFFFF), contentColor = Color.White),
                                shape = OttPillShape
                            ) {
                                Icon(Icons.Default.List, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("Chapters", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (content != null) {
            // Background Canvas for authentic page themes (lined notebook, cracked parchment, deckled book)
            NovelPaperBackground(
                pageStyle = settings.pageStyle,
                theme = settings.theme
            )

            // Reader Content Area (Tap or TV Center key to toggle HUD, centered readable width on Tablet/TV)
            val profile = LocalZenkaiDeviceProfile.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown || showChapterDrawer || showSettingsSheet || showTtsSheet) return@onPreviewKeyEvent false
                        when (ev.key) {
                            Key.DirectionCenter, Key.Enter, Key.Menu -> {
                                if (!hudVisible) {
                                    hudVisible = true
                                    true
                                } else false
                            }
                            Key.DirectionLeft, Key.PageUp -> {
                                if (!settings.isContinuousScroll && pagerState.currentPage > 0) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    true
                                } else false
                            }
                            Key.DirectionRight, Key.PageDown -> {
                                if (!settings.isContinuousScroll && pagerState.currentPage < paragraphCount - 1) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    true
                                } else false
                            }
                            else -> false
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        hudVisible = !hudVisible
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                if (settings.isContinuousScroll) {
                    val startPad = if (settings.pageStyle == NovelPageStyle.LINED) 54.dp else profile.horizontalPadding

                    // Continuous Scroll Mode
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = if (profile.isCompactPhone) androidx.compose.ui.unit.Dp.Unspecified else 760.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = startPad,
                            end = profile.horizontalPadding,
                            top = 70.dp,
                            bottom = 90.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy((settings.fontSize * 0.7f).dp)
                    ) {
                        // Chapter Title Header
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = content.title,
                                    fontSize = (settings.fontSize * 1.35f).sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = settings.fontFamily.fontFamily,
                                    color = effectiveTextColor,
                                    textAlign = TextAlign.Center,
                                    lineHeight = (settings.fontSize * 1.6f).sp
                                )
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .width(40.dp)
                                        .height(2.dp)
                                        .background(settings.theme.accentColor.copy(alpha = 0.6f))
                                )
                            }
                        }

                        // Paragraphs or inline chapter illustrations
                        itemsIndexed(content.paragraphs) { idx, paragraph ->
                            if (paragraph.startsWith("[img]") && paragraph.endsWith("[/img]")) {
                                val imgUrl = paragraph.removeSurrounding("[img]", "[/img]")
                                AsyncImage(
                                    model = rememberNovelImageRequest(imgUrl),
                                    contentDescription = "Chapter illustration",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.FillWidth
                                )
                            } else {
                                val isSpokenParagraph = ttsState.isActive && ttsState.activeParagraphIndex == idx
                                val accentTint = settings.theme.accentColor
                                val textToDisplay = if (settings.indentParagraphs) "    $paragraph" else paragraph
                                Text(
                                    text = textToDisplay,
                                    fontSize = settings.fontSize.sp,
                                    fontFamily = settings.fontFamily.fontFamily,
                                    lineHeight = (settings.fontSize * settings.lineHeight).sp,
                                    color = effectiveTextColor,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isSpokenParagraph) {
                                                Modifier.drawBehind {
                                                    drawRoundRect(
                                                        color = accentTint.copy(alpha = 0.14f),
                                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                                    )
                                                    drawRect(
                                                        color = accentTint,
                                                        size = Size(3.dp.toPx(), size.height)
                                                    )
                                                }
                                            } else Modifier
                                        )
                                        .pointerInput(idx) {
                                            detectTapGestures(
                                                onTap = { hudVisible = !hudVisible },
                                                onLongPress = { ttsController.startFromParagraph(idx) }
                                            )
                                        }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }

                        // Bottom Navigation Footer
                        item {
                            Spacer(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                content.prevChapterSlug?.let { prev ->
                                    Button(
                                        onClick = { onSelectChapter(prev) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0x20FFFFFF),
                                            contentColor = effectiveTextColor
                                        ),
                                        shape = OttPillShape
                                    ) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Prev Chapter", fontSize = 12.sp)
                                    }
                                } ?: Spacer(Modifier.width(10.dp))

                                content.nextChapterSlug?.let { next ->
                                    Button(
                                        onClick = { onSelectChapter(next) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = settings.theme.accentColor,
                                            contentColor = Color.White
                                        ),
                                        shape = OttPillShape
                                    ) {
                                        Text("Next Chapter", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                } ?: Spacer(Modifier.width(10.dp))
                            }
                        }
                    }
                } else {
                    // Paged Mode (Horizontal swipe / tap)
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = 22.dp,
                                end = 22.dp,
                                top = 80.dp,
                                bottom = 90.dp
                            )
                    ) { pageIndex ->
                        val para = content.paragraphs.getOrNull(pageIndex).orEmpty()
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (para.startsWith("[img]") && para.endsWith("[/img]")) {
                                val imgUrl = para.removeSurrounding("[img]", "[/img]")
                                AsyncImage(
                                    model = rememberNovelImageRequest(imgUrl),
                                    contentDescription = "Chapter illustration",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                val isSpokenParagraph = ttsState.isActive && ttsState.activeParagraphIndex == pageIndex
                                val accentTint = settings.theme.accentColor
                                Text(
                                    text = if (settings.indentParagraphs) "    $para" else para,
                                    fontSize = (settings.fontSize * 1.1f).sp,
                                    fontFamily = settings.fontFamily.fontFamily,
                                    lineHeight = (settings.fontSize * settings.lineHeight * 1.15f).sp,
                                    color = effectiveTextColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isSpokenParagraph) {
                                                Modifier.drawBehind {
                                                    drawRoundRect(
                                                        color = accentTint.copy(alpha = 0.14f),
                                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                                    )
                                                }
                                            } else Modifier
                                        )
                                        .pointerInput(pageIndex) {
                                            detectTapGestures(
                                                onTap = { hudVisible = !hudVisible },
                                                onLongPress = { ttsController.startFromParagraph(pageIndex) }
                                            )
                                        }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // In-App Brightness Scrim Overlay (if brightness < 1.0f)
            if (settings.brightness < 1.0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (1.0f - settings.brightness) * 0.75f))
                )
            }

            // Top Bar Overlay
            AnimatedVisibility(
                visible = hudVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xE6000000))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.zenkaiFocus(CircleShape)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Spacer(Modifier.width(4.dp))

                        Column {
                            Text(
                                text = content.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = novelSlug.replace("-", " "),
                                fontSize = 10.sp,
                                color = OttTextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Google Built-in TTS Read-Aloud Button
                        IconButton(
                            onClick = toggleOrStartTts,
                            modifier = Modifier.zenkaiFocus(CircleShape)
                        ) {
                            Icon(
                                imageVector = if (ttsState.isSpeaking) Icons.Default.GraphicEq else Icons.Default.RecordVoiceOver,
                                contentDescription = if (ttsState.isSpeaking) "Pause Read Aloud" else "Read Aloud",
                                tint = when {
                                    ttsState.isSpeaking -> settings.theme.accentColor
                                    ttsState.isActive -> OttAccentGold
                                    else -> Color.White
                                }
                            )
                        }

                        // Download Chapter Button
                        val isChapterDownloaded = remember(downloadTasks, chapterSlug) {
                            vm.downloadManager.isNovelChapterDownloaded(novelSlug, chapterSlug)
                        }
                        val isChapterDownloading = remember(downloadTasks, chapterSlug) {
                            downloadTasks.any { it.itemId == novelSlug && it.chapterId == chapterSlug && it.status == com.nyyrox.aniverse.data.download.DownloadStatus.DOWNLOADING }
                        }

                        if (isChapterDownloading) {
                            CircularProgressIndicator(
                                color = OttAccentGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp).padding(2.dp)
                            )
                        } else {
                            IconButton(
                                onClick = {
                                    if (!isChapterDownloaded) {
                                        val novelCover = vm.selectedNovel?.cover ?: vm.pendingNovelPosterHint.orEmpty()
                                        val novelTitle = vm.selectedNovel?.title ?: vm.pendingNovelTitleHint ?: novelSlug.replace("-", " ")
                                        vm.downloadNovelChapter(
                                            novelSlug,
                                            novelTitle,
                                            novelCover,
                                            chapterSlug,
                                            content.title
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    if (isChapterDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                    contentDescription = if (isChapterDownloaded) "Downloaded" else "Download Chapter",
                                    tint = if (isChapterDownloaded) OttAccentGold else Color.White
                                )
                            }
                        }

                        // Chapter List Drawer Button
                        IconButton(onClick = { showChapterDrawer = true }, modifier = Modifier.zenkaiFocus(CircleShape)) {
                            Icon(
                                Icons.Default.List,
                                contentDescription = "Chapters",
                                tint = Color.White
                            )
                        }

                        // Reader Settings Button
                        IconButton(onClick = { showSettingsSheet = true }, modifier = Modifier.zenkaiFocus(CircleShape)) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White
                            )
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
                    .padding(bottom = if (hudVisible) 80.dp else 24.dp)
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
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable { isAutoScrolling = !isAutoScrolling },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAutoScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (settings.isContinuousScroll) {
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
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            .clickable { isAutoScrolling = false },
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

            // Floating Google TTS Narration Mini-Player Pill
            AnimatedVisibility(
                visible = ttsState.isActive || ttsState.errorMessage != null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (hudVisible) 80.dp else 24.dp)
            ) {
                if (ttsState.errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xF0181316))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = ttsState.errorMessage ?: "TTS unavailable",
                            color = Color(0xFFFFB4B4),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "TTS Settings",
                            color = settings.theme.accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { ttsController.openSystemTtsSettings() }
                        )
                        IconButton(
                            onClick = { ttsController.stop() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Dismiss TTS error",
                                tint = Color.LightGray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xF212151E))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { ttsController.prevParagraph() },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                contentDescription = "Previous Paragraph",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(settings.theme.accentColor)
                                .clickable { ttsController.togglePlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (ttsState.isInitializing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (ttsState.isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (ttsState.isSpeaking) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { ttsController.nextParagraph() },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipNext,
                                contentDescription = "Next Paragraph",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        val activeNum = (ttsState.activeParagraphIndex ?: 0) + 1
                        val totalNum = ttsState.totalParagraphs.coerceAtLeast(1)
                        Text(
                            text = "$activeNum/$totalNum",
                            color = OttTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        val speedSteps = listOf(0.85f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                        val speedLabel = if ((settings.ttsSpeed * 100).toInt() % 100 == 0) {
                            "${settings.ttsSpeed.toInt()}x"
                        } else {
                            "%.2gx".format(java.util.Locale.US, settings.ttsSpeed)
                        }
                        Text(
                            text = speedLabel,
                            color = OttAccentGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val nextSpeed = speedSteps.firstOrNull { it > settings.ttsSpeed + 0.05f }
                                        ?: speedSteps.first()
                                    vm.updateNovelReaderSettings(settings.copy(ttsSpeed = nextSpeed))
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )

                        IconButton(
                            onClick = { showTtsSheet = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Voice & TTS Settings",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { ttsController.stop() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Stop Read Aloud",
                                tint = Color.LightGray,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Navigation HUD Overlay
            AnimatedVisibility(
                visible = hudVisible,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Prev Chapter Button
                    Box(
                        modifier = Modifier
                            .clip(OttPillShape)
                            .background(if (content.prevChapterSlug != null) Color(0x28FFFFFF) else Color.Transparent)
                            .zenkaiFocus(shape = OttPillShape)
                            .clickable(enabled = content.prevChapterSlug != null) {
                                content.prevChapterSlug?.let { onSelectChapter(it) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = "Previous Chapter",
                                tint = if (content.prevChapterSlug != null) Color.White else Color(0x40FFFFFF),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Prev",
                                fontSize = 11.sp,
                                color = if (content.prevChapterSlug != null) Color.White else Color(0x40FFFFFF),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Center: Auto-Scroll Pill Toggle + Mode & Progress
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Auto-Scroll Pill Toggle
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isAutoScrolling) OttPrimary else Color(0x28FFFFFF))
                                .zenkaiFocus(shape = CircleShape)
                                .mochyPress { isAutoScrolling = !isAutoScrolling }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    imageVector = if (isAutoScrolling) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    contentDescription = "Auto Scroll",
                                    tint = if (isAutoScrolling) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isAutoScrolling) "Auto On" else "Auto Scroll",
                                    color = if (isAutoScrolling) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Progress Badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x18FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (settings.isContinuousScroll) {
                                    "${(readingProgress * 100).toInt()}%"
                                } else {
                                    "${pagerState.currentPage + 1}/$paragraphCount"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = effectiveSecondaryColor
                            )
                        }
                    }

                    // Next Chapter Button
                    Box(
                        modifier = Modifier
                            .clip(OttPillShape)
                            .background(if (content.nextChapterSlug != null) Color(0x28FFFFFF) else Color.Transparent)
                            .zenkaiFocus(shape = OttPillShape)
                            .clickable(enabled = content.nextChapterSlug != null) {
                                content.nextChapterSlug?.let { onSelectChapter(it) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Next",
                                fontSize = 11.sp,
                                color = if (content.nextChapterSlug != null) Color.White else Color(0x40FFFFFF),
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = "Next Chapter",
                                tint = if (content.nextChapterSlug != null) Color.White else Color(0x40FFFFFF),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            // ── Top Level Reader Customization Sheet ───────────────────────
            if (showSettingsSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showSettingsSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Color(0xFF141416),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    contentColor = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Reader Customization",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )

                        // 0. Reading Mode Selector (Continuous Scroll vs Paged)
                        Column {
                            Text("Reading Mode", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isScroll = settings.isContinuousScroll
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (isScroll) Color.White else Color(0xFF1C1C1F))
                                        .clickable {
                                            if (!isScroll) vm.updateNovelReaderSettings(settings.copy(isContinuousScroll = true))
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Continuous Scroll",
                                        fontSize = 12.sp,
                                        fontWeight = if (isScroll) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isScroll) Color.Black else Color(0xFF9A9AA0)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (!isScroll) Color.White else Color(0xFF1C1C1F))
                                        .clickable {
                                            if (isScroll) vm.updateNovelReaderSettings(settings.copy(isContinuousScroll = false))
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Paged (Flip)",
                                        fontSize = 12.sp,
                                        fontWeight = if (!isScroll) FontWeight.Bold else FontWeight.Medium,
                                        color = if (!isScroll) Color.Black else Color(0xFF9A9AA0)
                                    )
                                }
                            }
                        }

                        // Auto-Scroll Speed / Timer
                        Column {
                            if (settings.isContinuousScroll) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Auto Scroll Speed", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A9AA0))
                                    Text("%.1fx".format(java.util.Locale.US, autoScrollSpeed), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                Slider(
                                    value = autoScrollSpeed,
                                    onValueChange = { autoScrollSpeed = it },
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
                                    Text("Page Flip Interval", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A9AA0))
                                    Text("${autoFlipSeconds}s", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                Slider(
                                    value = autoFlipSeconds.toFloat(),
                                    onValueChange = { autoFlipSeconds = it.toInt() },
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

                        // 1. Page Texture & Style (Plain, Lined, Cracked, Deckled)
                        Column {
                            Text("Page Texture & Style", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NovelPageStyle.entries.forEach { style ->
                                    val isSelected = settings.pageStyle == style
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.White else Color(0xFF1C1C1F))
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(pageStyle = style))
                                            }
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = style.displayName,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.Black else Color(0xFF9A9AA0)
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Paper Color & Theme
                        Column {
                            Text("Paper Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NovelReaderTheme.entries.forEach { th ->
                                    val isSelected = settings.theme == th
                                    Box(
                                        modifier = Modifier
                                            .width(100.dp)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(th.backgroundColor)
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(theme = th))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = th.displayName,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = th.textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Ink / Text Color Customization
                        Column {
                            Text("Text Ink Color", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NovelTextColor.entries.forEach { textColorOpt ->
                                    val isSelected = settings.customTextColor == textColorOpt
                                    val displayColor = if (textColorOpt.color != Color.Unspecified) textColorOpt.color else settings.theme.textColor

                                    Row(
                                        modifier = Modifier
                                            .clip(OttPillShape)
                                            .background(if (isSelected) settings.theme.accentColor.copy(alpha = 0.22f) else Color(0x14FFFFFF))
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(customTextColor = textColorOpt))
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(displayColor)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = textColorOpt.displayName,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else OttTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Font Size (Slider + Stepper)
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Font Size", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                                Text("${settings.fontSize.toInt()}sp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Slider(
                                value = settings.fontSize,
                                onValueChange = { vm.updateNovelReaderSettings(settings.copy(fontSize = it)) },
                                valueRange = 13f..28f,
                                steps = 14,
                                colors = SliderDefaults.colors(
                                    thumbColor = settings.theme.accentColor,
                                    activeTrackColor = settings.theme.accentColor,
                                    inactiveTrackColor = Color(0x30FFFFFF)
                                )
                            )
                        }

                        // 5. Font Family Selector
                        Column {
                            Text("Font Family", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NovelFontFamily.entries.forEach { fam ->
                                    val isSelected = settings.fontFamily == fam
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(OttPillShape)
                                            .background(if (isSelected) settings.theme.accentColor else Color(0x18FFFFFF))
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(fontFamily = fam))
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = fam.displayName,
                                            fontFamily = fam.fontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else OttTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // 6. Line Height / Spacing
                        Column {
                            Text("Line Spacing", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1.4f to "Compact", 1.75f to "Standard", 2.1f to "Relaxed").forEach { (height, label) ->
                                    val isSelected = kotlin.math.abs(settings.lineHeight - height) < 0.1f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(OttPillShape)
                                            .background(if (isSelected) settings.theme.accentColor else Color(0x18FFFFFF))
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(lineHeight = height))
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else OttTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // 7. Reading Mode (Continuous Scroll vs Paged Mode)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Continuous Scroll", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Scroll vertically vs horizontal pages", fontSize = 10.sp, color = OttTextSecondary)
                            }
                            Switch(
                                checked = settings.isContinuousScroll,
                                onCheckedChange = {
                                    vm.updateNovelReaderSettings(settings.copy(isContinuousScroll = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = settings.theme.accentColor
                                )
                            )
                        }

                        // 8. Paragraph Indentation Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Indent Paragraphs", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Traditional book paragraph indent", fontSize = 10.sp, color = OttTextSecondary)
                            }
                            Switch(
                                checked = settings.indentParagraphs,
                                onCheckedChange = {
                                    vm.updateNovelReaderSettings(settings.copy(indentParagraphs = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = settings.theme.accentColor
                                )
                            )
                        }

                        // 9. Brightness Dimmer Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Night Dimmer", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                                Text("${(settings.brightness * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Slider(
                                value = settings.brightness,
                                onValueChange = { vm.updateNovelReaderSettings(settings.copy(brightness = it)) },
                                valueRange = 0.3f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = settings.theme.accentColor,
                                    activeTrackColor = settings.theme.accentColor,
                                    inactiveTrackColor = Color(0x30FFFFFF)
                                )
                            )
                        }

                        // 10. Read Aloud (Google Built-in TTS) Shortcut
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x16FFFFFF))
                                .clickable {
                                    showSettingsSheet = false
                                    showTtsSheet = true
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = settings.theme.accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Read Aloud (Google TTS)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Voice speed, pitch & narration controls",
                                        fontSize = 10.sp,
                                        color = OttTextSecondary
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = OttTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        // ── Chapter Jump Drawer ─────────────────────────────────────────
        if (showChapterDrawer) {
            ModalBottomSheet(
                onDismissRequest = { showChapterDrawer = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF141416),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Jump to Chapter",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(vm.novelChapters, key = { it.slug }) { ch ->
                            val isCurrent = ch.slug == chapterSlug
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isCurrent) Color(0xFF232326) else Color(0xFF1C1C1F))
                                    .clickable {
                                        showChapterDrawer = false
                                        onSelectChapter(ch.slug)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ch.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) Color.White else Color(0xFF9A9AA0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Google Built-in TTS Voice & Narration Settings Sheet ────────
        if (showTtsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showTtsSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF141416),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Read Aloud",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = "Engine: ${ttsState.engineLabel}",
                                fontSize = 11.sp,
                                color = OttTextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .mochyPress { ttsController.openSystemTtsSettings() }
                                    .clip(OttPillShape)
                                    .background(Color(0x1EFFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "TTS Settings",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(OttPillShape)
                                    .background(settings.theme.accentColor)
                                    .clickable {
                                        showTtsSheet = false
                                        toggleOrStartTts()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (ttsState.isSpeaking) "Pause" else if (ttsState.isActive) "Resume" else "Listen Now",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Text(
                        text = "Tip: Long-press any paragraph in the chapter to start reading from there.",
                        fontSize = 11.sp,
                        color = OttTextSecondary
                    )

                    // Speech Rate
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Reading Speed", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Text(
                                text = "%.2fx".format(java.util.Locale.US, settings.ttsSpeed),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Slider(
                            value = settings.ttsSpeed,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).toInt() / 20f).coerceIn(0.6f, 2.2f)
                                vm.updateNovelReaderSettings(settings.copy(ttsSpeed = snapped))
                            },
                            valueRange = 0.6f..2.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = settings.theme.accentColor,
                                activeTrackColor = settings.theme.accentColor,
                                inactiveTrackColor = Color(0x30FFFFFF)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.85f, 1.0f, 1.25f, 1.5f, 1.8f).forEach { preset ->
                                val selected = kotlin.math.abs(settings.ttsSpeed - preset) < 0.04f
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(OttPillShape)
                                        .background(if (selected) settings.theme.accentColor else Color(0x18FFFFFF))
                                        .clickable {
                                            vm.updateNovelReaderSettings(settings.copy(ttsSpeed = preset))
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (preset == 1.0f) "1.0x" else "%.2gx".format(java.util.Locale.US, preset),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else OttTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Voice Pitch
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Voice Pitch", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OttTextSecondary)
                            Text(
                                text = "%.2fx".format(java.util.Locale.US, settings.ttsPitch),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Slider(
                            value = settings.ttsPitch,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).toInt() / 20f).coerceIn(0.7f, 1.4f)
                                vm.updateNovelReaderSettings(settings.copy(ttsPitch = snapped))
                            },
                            valueRange = 0.7f..1.4f,
                            colors = SliderDefaults.colors(
                                thumbColor = settings.theme.accentColor,
                                activeTrackColor = settings.theme.accentColor,
                                inactiveTrackColor = Color(0x30FFFFFF)
                            )
                        )
                    }

                    // Auto-Advance Next Chapter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Next Chapter", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Continue reading next chapter automatically", fontSize = 10.sp, color = OttTextSecondary)
                        }
                        Switch(
                            checked = settings.ttsAutoNextChapter,
                            onCheckedChange = {
                                vm.updateNovelReaderSettings(settings.copy(ttsAutoNextChapter = it))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = settings.theme.accentColor
                            )
                        )
                    }

                    // Announce Chapter Title
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Read Chapter Title", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Announce chapter title before first paragraph", fontSize = 10.sp, color = OttTextSecondary)
                        }
                        Switch(
                            checked = settings.ttsSpeakChapterTitle,
                            onCheckedChange = {
                                vm.updateNovelReaderSettings(settings.copy(ttsSpeakChapterTitle = it))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = settings.theme.accentColor
                            )
                        )
                    }

                    // Available Voices List
                    Column {
                        Text(
                            text = if (ttsState.availableVoices.isEmpty()) "Voices (Initializing...)" else "Available Voices (${ttsState.availableVoices.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OttTextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        if (ttsState.isInitializing && ttsState.availableVoices.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = settings.theme.accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else if (ttsState.availableVoices.isEmpty()) {
                            Text(
                                text = "Using system default voice. Tap 'TTS Settings' above to install or manage Google offline voices.",
                                fontSize = 11.sp,
                                color = OttTextSecondary
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(ttsState.availableVoices, key = { it.name }) { voice ->
                                    val isSelected = (settings.ttsVoiceName ?: ttsState.selectedVoiceName) == voice.name
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isSelected) settings.theme.accentColor.copy(alpha = 0.22f)
                                                else Color(0x10FFFFFF)
                                            )
                                            .clickable {
                                                vm.updateNovelReaderSettings(settings.copy(ttsVoiceName = voice.name))
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = voice.displayName,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else OttTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Text(
                                                text = "Active",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = settings.theme.accentColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
