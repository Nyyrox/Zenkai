package com.nyyrox.aniverse.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nyyrox.aniverse.data.ai.AiAnimeCard
import com.nyyrox.aniverse.data.ai.AiCastMember
import com.nyyrox.aniverse.data.ai.AiChatMessage
import com.nyyrox.aniverse.data.ai.AiImageResult
import com.nyyrox.aniverse.data.ai.ZenkaAiRepository
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private object ZK {
    val bg = Color(0xFF070707)
    val accent = Color(0xFFDC143C)
    val accentDeep = Color(0xFF8E0B26)
    val surface = Color(0xFF121212)
    val text = Color(0xFFF5F5F5)
    val muted = Color(0x99FFFFFF)
    val dim = Color(0x59FFFFFF)
    val line = Color(0x14FFFFFF)
    val lineStrong = Color(0x29FFFFFF)
    val fill = Color(0x0FFFFFFF)
    val fillStrong = Color(0x1AFFFFFF)
}

private enum class ZenkaPhase { IDLE, THINKING }

/** Soft pulsing placeholder behind images while they load. */
@Composable
private fun Modifier.shimmerBg(): Modifier {
    val a = rememberInfiniteTransition(label = "shimmer").animateFloat(
        0.04f, 0.13f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "shimmerA"
    )
    return drawBehind { drawRect(Color.White.copy(alpha = a.value)) }
}

/** Let a LazyRow scroll edge-to-edge inside a padded parent (stops items being clipped at the margin). */
private fun Modifier.bleed(pad: androidx.compose.ui.unit.Dp = 20.dp): Modifier = layout { m, c ->
    val e = pad.roundToPx()
    val pl = m.measure(c.copy(maxWidth = c.maxWidth + e * 2))
    layout(c.maxWidth, pl.height) { pl.place(-e, 0) }
}

private val IMG_MARKER = Regex("""\[\[IMG:(\d+)]]""")
private val EMBED_MARKER = Regex("""\[\[(IMG|VIDEO):(\d+)]]|(\[\[VS_CARD]])""")
private val STREAM_MARKER = Regex("""\[\[IMG:?\d*\]?\]?""")
private val SPOILER = Regex("""\|\|([^|]+)\|\|""")

/** Fade + rise entrance. Skipped (instant) when [enabled] is false. */
@Composable
private fun EnterAnim(enabled: Boolean = true, delayMs: Int = 0, fromX: Float = 0f, content: @Composable () -> Unit) {
    if (!enabled) { content(); return }
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        p.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = p.value.coerceIn(0f, 1f)
            translationY = (1f - p.value) * 32f
            translationX = (1f - p.value) * fromX
            val sc = 0.92f + 0.08f * p.value
            scaleX = sc; scaleY = sc
        }
    ) { content() }
}

/** Clean non-bubble editorial assistant layout: borderless full-width prose with subtle spacing. */
@Composable
private fun AiBubble(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) { content() }
}

@Composable
fun ZenkaAiScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onAnimeClick: (Int) -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val userId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId().orEmpty()

    var settings by remember { mutableStateOf(ZenkaAiRepository.getCachedSettings(context)) }
    LaunchedEffect(Unit) { ZenkaAiRepository.ensureMessagesLoaded(context) }
    val messages by ZenkaAiRepository.messagesFlow.collectAsState()
    var input by remember { mutableStateOf("") }
    val isSending by ZenkaAiRepository.isSendingFlow.collectAsState()
    val thinkingStatus by ZenkaAiRepository.thinkingStatusFlow.collectAsState()
    val lastError by ZenkaAiRepository.lastErrorFlow.collectAsState()

    LaunchedEffect(lastError) {
        lastError?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            ZenkaAiRepository.clearLastError()
        }
    }

    LaunchedEffect(userId) {
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
        if (token.isNotBlank() && userId.isNotBlank()) {
            ZenkaAiRepository.fetchAiSettings(context, token, userId).onSuccess {
                settings = it
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val haptic = LocalHapticFeedback.current
    fun sendPrompt(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isSending) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        input = ""
        ZenkaAiRepository.sendInBackground(context, vm, clean, settings)
    }

    val phase = if (isSending) ZenkaPhase.THINKING else ZenkaPhase.IDLE
    val ringColor by animateColorAsState(if (isSending) ZK.accent else ZK.lineStrong, tween(300), label = "ring")
    val aiName = settings.aiName.ifBlank { "Haru" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZK.bg)
            .background(Brush.verticalGradient(listOf(ZK.accent.copy(alpha = 0.12f), Color.Transparent), endY = 900f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Optional subtle custom banner behind header
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!settings.bannerUrl.isNullOrBlank()) {
                AsyncImage(
                    model = settings.bannerUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.55f), ZK.bg)
                            )
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ZK.text)
                }
                Spacer(Modifier.width(6.dp))
                if (!settings.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = settings.avatarUrl,
                        contentDescription = aiName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ringColor, CircleShape)
                    )
                } else {
                    ZenkaGlyph(phase = phase, glyphSize = 30.dp, color = if (isSending) ZK.accent else ZK.text)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(aiName, color = ZK.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    AnimatedContent(targetState = if (isSending) "TYPING..." else "READY", label = "aiStatus") { lbl ->
                        Text(
                            text = lbl,
                            color = if (isSending) ZK.accent else ZK.dim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            ZenkaAiRepository.clearChatHistory(context)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "New chat", tint = ZK.muted, modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "AI Settings", tint = ZK.muted, modifier = Modifier.size(19.dp))
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, ZK.lineStrong, Color.Transparent))))

        if (messages.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (!settings.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = settings.avatarUrl,
                        contentDescription = aiName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ZK.lineStrong, CircleShape)
                    )
                } else {
                    ZenkaGlyph(phase = ZenkaPhase.IDLE, glyphSize = 52.dp)
                }
                Spacer(Modifier.height(18.dp))
                EnterAnim(delayMs = 80) { Text("Talk to $aiName", color = ZK.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(4.dp))
                EnterAnim(delayMs = 160) {
                    Text(
                        text = "Anime companion · AniList, MAL, Kitsu, Web & your Zenkai data.",
                        color = ZK.muted,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(26.dp))
                listOf(
                    "What should I watch next?",
                    "Dark psychological anime under 24 episodes",
                    "Check my ZC & streak",
                    "What's airing today?"
                ).forEachIndexed { i, s ->
                  EnterAnim(delayMs = 260 + i * 80) { Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ZK.line))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { sendPrompt(s) }
                            .padding(vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s, color = ZK.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("→", color = ZK.accent, fontSize = 15.sp)
                    }
                  } }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ZK.line))
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val fresh = remember(msg.id) { System.currentTimeMillis() - msg.ts < 4000 }
                    EnterAnim(enabled = fresh, fromX = if (msg.role == "user") 90f else -90f) {
                    if (msg.role == "user") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "You",
                                color = ZK.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = msg.content,
                                color = ZK.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 23.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth().padding(start = 48.dp)
                            )
                        }
                    } else {
                        // Clean ChatGPT / Claude / Gemini-style borderless editorial response
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!settings.avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = settings.avatarUrl,
                                            contentDescription = aiName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(22.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(22.dp).clip(CircleShape).background(ZK.accent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(Modifier.size(8.dp).clip(CircleShape).background(ZK.accent))
                                        }
                                    }
                                    Text(aiName, color = ZK.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "Copy",
                                    color = ZK.dim,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            cm.setPrimaryClip(android.content.ClipData.newPlainText(aiName, msg.content))
                                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (msg.vsComparison == null && (msg.images.isNotEmpty() || msg.cast.size > 1) && msg.content.length >= 140) {
                            if (msg.cast.size > 1) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(msg.cast.take(4)) { c ->
                                        Box(Modifier.width(260.dp)) {
                                            AiCharacterSpotlightCard(
                                                name = c.name,
                                                subtitle = c.role ?: msg.animeCards.firstOrNull()?.title,
                                                imageUrl = c.photo ?: msg.images.firstOrNull()?.url.orEmpty(),
                                                badgeLabel = "CHARACTER INTEL"
                                            )
                                        }
                                    }
                                }
                            } else if (msg.images.isNotEmpty() || msg.cast.isNotEmpty()) {
                                val leadImg = msg.images.firstOrNull()
                                val leadCast = msg.cast.firstOrNull()
                                val charName = leadCast?.name?.takeIf { it.isNotBlank() }
                                    ?: leadImg?.caption?.substringBefore("·")?.trim()?.takeIf { it.length in 2..40 }
                                val charSub = leadCast?.role?.takeIf { it.isNotBlank() }
                                    ?: msg.animeCards.firstOrNull()?.title
                                    ?: leadImg?.source
                                val spotImg = leadCast?.photo ?: leadImg?.url
                                if (!charName.isNullOrBlank() && !spotImg.isNullOrBlank()) {
                                    val isChar = msg.cast.isNotEmpty() || leadImg?.source.equals("AniList", true)
                                    AiCharacterSpotlightCard(
                                        name = charName,
                                        subtitle = charSub,
                                        imageUrl = spotImg,
                                        badgeLabel = if (isChar) "CHARACTER INTEL" else "SPOTLIGHT"
                                    )
                                }
                            }
                            }
                            val imgs = msg.images
                            val vids = msg.videos
                            val matches = remember(msg.content) { EMBED_MARKER.findAll(msg.content).toList() }
                            if (matches.isNotEmpty()) {
                                val usedImgs = mutableSetOf<Int>()
                                val usedVids = mutableSetOf<Int>()
                                var renderedVs = false
                                var cursor = 0
                                matches.forEach { m ->
                                    if (m.range.first > cursor) {
                                        val segment = msg.content.substring(cursor, m.range.first).trim()
                                        if (segment.isNotBlank()) {
                                            AiBubble { ZenkaRichText(segment) }
                                        }
                                    }
                                    when {
                                        m.groupValues[1] == "IMG" -> {
                                            val imgIdx = m.groupValues[2].toIntOrNull() ?: -1
                                            imgs.getOrNull(imgIdx)?.let {
                                                usedImgs += imgIdx
                                                AiInlineImageCard(it)
                                            }
                                        }
                                        m.groupValues[1] == "VIDEO" -> {
                                            val vidIdx = m.groupValues[2].toIntOrNull() ?: -1
                                            vids.getOrNull(vidIdx)?.let {
                                                usedVids += vidIdx
                                                AiVideoStrip(listOf(it))
                                            }
                                        }
                                        m.groupValues[3].isNotEmpty() -> {
                                            msg.vsComparison?.let {
                                                renderedVs = true
                                                AiVsComparisonCard(it)
                                            }
                                        }
                                    }
                                    cursor = m.range.last + 1
                                }
                                if (cursor < msg.content.length) {
                                    val tail = msg.content.substring(cursor).trim()
                                    if (tail.isNotBlank()) {
                                        AiBubble { ZenkaRichText(tail) }
                                    }
                                }
                                val remImgs = imgs.filterIndexed { i, _ -> i !in usedImgs }
                                if (remImgs.isNotEmpty()) AiImageStrip(remImgs)
                                if (!renderedVs) msg.vsComparison?.let { AiVsComparisonCard(it) }
                                val remVids = vids.filterIndexed { i, _ -> i !in usedVids }
                                if (remVids.isNotEmpty()) AiVideoStrip(remVids)
                            } else {
                                val paragraphs = remember(msg.content) {
                                    msg.content.trim().split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotBlank() }
                                }
                                if (imgs.isNotEmpty() && paragraphs.size >= 2) {
                                    val splitAt = minOf(2, paragraphs.size - 1)
                                    val head = paragraphs.take(splitAt).joinToString("\n\n")
                                    val tail = paragraphs.drop(splitAt).joinToString("\n\n")
                                    AiBubble { ZenkaRichText(head) }
                                    AiImageStrip(imgs)
                                    if (tail.isNotBlank()) {
                                        AiBubble { ZenkaRichText(tail) }
                                    }
                                } else {
                                    AiBubble { ZenkaRichText(msg.content.trim()) }
                                    AiImageStrip(imgs)
                                }
                                msg.vsComparison?.let { AiVsComparisonCard(it) }
                                if (vids.isNotEmpty()) AiVideoStrip(vids)
                            }
                            if (msg.cast.isNotEmpty()) AiCastRow(msg.cast)
                            if (msg.animeCards.isNotEmpty()) {
                                LazyRow(Modifier.bleed(), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(msg.animeCards, key = { "${it.source}_${it.id}" }) { card ->
                                        AiMediaRailCard(
                                            card = card,
                                            onOpen = {
                                                if (card.source == "anilist" && card.id > 0) {
                                                    onAnimeClick(card.id)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                item { StreamingItem(listState, isSending, thinkingStatus) }
            }
        }

        // Composer matching ZenkaAssistant.kt
        var focused by remember { mutableStateOf(false) }
        val borderC by animateColorAsState(if (focused) ZK.accent.copy(alpha = 0.75f) else ZK.lineStrong, tween(220), label = "composerBorder")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(25.dp))
                    .background(ZK.fill)
                    .border(1.dp, borderC, RoundedCornerShape(25.dp))
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (input.isEmpty()) {
                        Text("Message $aiName...", color = ZK.dim, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it.take(500) },
                        textStyle = TextStyle(color = ZK.text, fontSize = 15.sp, lineHeight = 21.sp),
                        cursorBrush = SolidColor(ZK.text),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(onSend = { sendPrompt(input) }),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                    )
                }
                Spacer(Modifier.width(8.dp))
                val canSend = input.isNotBlank() && !isSending
                val src = remember { MutableInteractionSource() }
                val pressed by src.collectIsPressedAsState()
                val sc by animateFloatAsState(if (pressed) 0.86f else if (canSend) 1f else 0.92f, spring(Spring.DampingRatioMediumBouncy), label = "sendScale")
                val btnBg by animateColorAsState(if (canSend) ZK.accent else ZK.fillStrong, tween(200), label = "sendBg")
                val glow by animateFloatAsState(if (canSend) 12f else 0f, tween(250), label = "sendGlow")
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer { scaleX = sc; scaleY = sc }
                        .shadow(glow.dp, CircleShape, ambientColor = ZK.accent, spotColor = ZK.accent)
                        .clip(CircleShape)
                        .background(btnBg)
                        .clickable(interactionSource = src, indication = null, enabled = canSend) { sendPrompt(input) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) Color.White else ZK.dim,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingItem(listState: androidx.compose.foundation.lazy.LazyListState, isSending: Boolean, status: String) {
    val stream by ZenkaAiRepository.streamingReplyFlow.collectAsState()
    // follow the reply as it types, but only if the user is already at the bottom
    LaunchedEffect(stream.length / 30) {
        val info = listState.layoutInfo
        if (stream.isNotEmpty() && info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1) {
            listState.scrollToItem(info.totalItemsCount - 1)
        }
    }
    AnimatedVisibility(visible = isSending, enter = fadeIn(tween(180)), exit = fadeOut(tween(90))) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (stream.isNotEmpty()) {
                val clean = remember(stream) { stream.replace(STREAM_MARKER, "") }
                AiBubble { Text(text = formatChaiProse(clean), color = ZK.text, fontSize = 15.sp, lineHeight = 22.sp) }
            }
            AiBubble { TypingDotsRow(label = status) }
            val loadingMedia = status.contains("Pinterest", true) ||
                status.contains("image", true) ||
                status.contains("YouTube", true) ||
                status.contains("Comparing", true)
            if (loadingMedia) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f).height(120.dp).clip(RoundedCornerShape(14.dp)).shimmerBg())
                        Box(Modifier.weight(1f).height(120.dp).clip(RoundedCornerShape(14.dp)).shimmerBg())
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(12.dp)).shimmerBg())
                        Box(Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(12.dp)).shimmerBg())
                        Box(Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(12.dp)).shimmerBg())
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCharacterSpotlightCard(
    name: String,
    subtitle: String?,
    imageUrl: String,
    badgeLabel: String = "CHARACTER INTEL"
) {
    val shape = RoundedCornerShape(20.dp)
    var openViewer by remember(imageUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(shape)
            .background(Color(0xFF0D0D10))
            .border(1.dp, ZK.lineStrong, shape)
            .clickable { openViewer = true }
    ) {
        AsyncImage(
            model = imageUrl.replaceFirst("http://", "https://"),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.05f to Color.Black.copy(alpha = 0.2f),
                    0.55f to Color.Black.copy(alpha = 0.55f),
                    1f to Color(0xFF0D0D10)
                )
            )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = badgeLabel,
                color = ZK.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp
            )
            Text(
                text = name,
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    if (openViewer) AiImageViewer(imageUrl, name, subtitle) { openViewer = false }
}

@Composable
private fun AiVsComparisonCard(vs: com.nyyrox.aniverse.data.ai.AiVsComparisonData) {
    var started by remember(vs.nameA, vs.nameB) { mutableStateOf(false) }
    LaunchedEffect(vs.nameA, vs.nameB) { started = true }
    val progress by animateFloatAsState(if (started) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "vs")
    val blue = Color(0xFF38BDF8)
    val gold = Color(0xFFFFC53D)
    val aWins = vs.winProbA >= 50
    val shape = RoundedCornerShape(22.dp)

    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(shape)
            .background(Color(0xFF0D0D10)).border(1.dp, ZK.lineStrong, shape)
    ) {
        Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.fillMaxSize()) {
                VsFighter(vs.imageA, vs.nameA, ZK.accent, aWins, Modifier.weight(1f))
                VsFighter(vs.imageB, vs.nameB, blue, !aWins, Modifier.weight(1f))
            }
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF0D0D10)).border(2.dp, gold, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("VS", color = gold, fontSize = 18.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic) }
        }

        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${vs.winProbA}%", color = ZK.accent, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("${100 - vs.winProbA}%", color = blue, fontSize = 24.sp, fontWeight = FontWeight.Black)
            }
            val share = 0.5f + (vs.winProbA / 100f - 0.5f) * progress
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(blue)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0.01f, 0.99f)).background(ZK.accent))
            }

            val labels = linkedMapOf("STR" to "Strength", "SPD" to "Speed", "DUR" to "Durability", "INT" to "Intellect", "NRG" to "Energy", "CMB" to "Combat")
            labels.forEach { (key, label) ->
                val a = vs.statsA[key] ?: 0
                val b = vs.statsB[key] ?: 0
                if (a > 0 || b > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$a", color = if (a >= b) ZK.accent else ZK.muted, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            Text(label.uppercase(), color = ZK.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("$b", color = if (b >= a) blue else ZK.muted, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(ZK.fillStrong), contentAlignment = Alignment.CenterEnd) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth((a / 100f * progress).coerceIn(0f, 1f)).background(ZK.accent))
                            }
                            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(ZK.fillStrong)) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth((b / 100f * progress).coerceIn(0f, 1f)).background(blue))
                            }
                        }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(gold.copy(alpha = 0.10f)).border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("WINNER · ${vs.winnerName}", color = gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                if (vs.summary.isNotBlank()) Text(vs.summary, color = ZK.text, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun VsFighter(image: String?, name: String, color: Color, winner: Boolean, modifier: Modifier) {
    Box(modifier.fillMaxHeight().background(color.copy(alpha = 0.18f))) {
        if (!image.isNullOrBlank()) {
            AsyncImage(
                model = image.replaceFirst("http://", "https://"),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.15f to color.copy(alpha = 0.15f), 0.55f to Color.Black.copy(alpha = 0.45f), 1f to Color(0xFF0D0D10))))
        Column(Modifier.align(Alignment.BottomCenter).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (winner) Text("FAVOURITE", color = Color(0xFFFFC53D), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(top = 4.dp).width(32.dp).height(3.dp).background(color))
        }
    }
}

/** Headings, bullets, numbered lists, tables and dividers; inline bold/italic via formatChaiProse. */
@Composable
private fun MdBlocks(text: String) {
    val lines = remember(text) { text.lines() }
    val numbered = Regex("""^(\d+)[.)]\s+(.*)""")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            val num = numbered.find(line)
            when {
                line.isEmpty() -> Unit
                line.startsWith("```") -> {
                    val lang = line.removePrefix("```").trim()
                    val codeLines = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        codeLines += lines[i]
                        i++
                    }
                    AiCodeSnippetCard(
                        lang = lang,
                        code = codeLines.joinToString("\n").trimEnd()
                    )
                }
                line.startsWith("|") -> {
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val cells = lines[i].trim().trim('|').split("|").map { it.trim() }
                        if (!cells.all { c -> c.all { it == '-' || it == ':' } }) rows += cells
                        i++
                    }
                    i--
                    val cols = rows.maxOfOrNull { it.size } ?: 0
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, ZK.lineStrong, RoundedCornerShape(12.dp))) {
                        rows.forEachIndexed { r, row ->
                            Row(Modifier.fillMaxWidth().background(if (r == 0) ZK.fillStrong else if (r % 2 == 0) ZK.fill else Color.Transparent).padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (c in 0 until cols) {
                                    Text(formatChaiProse(row.getOrElse(c) { "" }), color = ZK.text, fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                line.startsWith("#") -> Text(formatChaiProse(line.trimStart('#').trim()), color = ZK.text, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                line == "---" -> Box(Modifier.fillMaxWidth().height(1.dp).background(ZK.line))
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> MdItem("•", line.drop(2))
                num != null -> MdItem("${num.groupValues[1]}.", num.groupValues[2])
                else -> Text(formatChaiProse(line), color = ZK.text, fontSize = 15.sp, lineHeight = 22.sp)
            }
            i++
        }
    }
}

@Composable
private fun AiCodeSnippetCard(lang: String, code: String) {
    val context = LocalContext.current
    var showHtmlPreview by remember(code) { mutableStateOf(false) }
    val cleanLang = lang.trim()
    val isHtml = remember(cleanLang, code) {
        cleanLang.equals("html", ignoreCase = true) ||
            cleanLang.equals("htm", ignoreCase = true) ||
            Regex("""<!doctype\s+html|<html[\s>]|<body[\s>]|<script[\s>]|<style[\s>]""", RegexOption.IGNORE_CASE).containsMatchIn(code)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B0B0F))
            .border(1.dp, ZK.lineStrong, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZK.fill)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = cleanLang.ifBlank { "CODE" }.uppercase(),
                color = ZK.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isHtml) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.22f))
                            .clickable { showHtmlPreview = true }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play HTML", tint = Color(0xFF6EE7B7), modifier = Modifier.size(14.dp))
                        Text("Play", color = Color(0xFF6EE7B7), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(ZK.fillStrong)
                        .clickable {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                            android.widget.Toast.makeText(context, "Code copied", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = ZK.text, modifier = Modifier.size(12.dp))
                    Text("Copy", color = ZK.text, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = code,
                color = Color(0xFFE4E4E7),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            )
        }
    }

    if (showHtmlPreview) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showHtmlPreview = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0F)).statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFF141418)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("HTML Live Preview", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { showHtmlPreview = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            loadDataWithBaseURL("https://zenkai.cfd/", code, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize().weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MdItem(mark: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(mark, color = ZK.accent, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        Text(formatChaiProse(body), color = ZK.text, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ZenkaRichText(text: String) {
    val spoilerRegex = SPOILER
    val matches = remember(text) { spoilerRegex.findAll(text).toList() }
    if (matches.isEmpty()) {
        MdBlocks(text)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var cursor = 0
        matches.forEach { m ->
            if (m.range.first > cursor) {
                val before = text.substring(cursor, m.range.first).trim()
                if (before.isNotBlank()) {
                    MdBlocks(before)
                }
            }
            var revealed by remember(m.value) { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (revealed) ZK.fill else ZK.fillStrong)
                    .border(1.dp, ZK.lineStrong, RoundedCornerShape(8.dp))
                    .clickable { revealed = !revealed }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (revealed) formatChaiProse(m.groupValues[1]) else AnnotatedString("Spoiler (tap to reveal)"),
                    color = if (revealed) ZK.text else ZK.muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
            cursor = m.range.last + 1
        }
        if (cursor < text.length) {
            val after = text.substring(cursor).trim()
            if (after.isNotBlank()) {
                MdBlocks(after)
            }
        }
    }
}

private fun formatChaiProse(text: String): AnnotatedString = buildAnnotatedString {
    val regex = Regex("""\*\*([^*]+)\*\*|\*([^*]+)\*""")
    var cursor = 0
    for (m in regex.findAll(text)) {
        if (m.range.first > cursor) {
            append(text.substring(cursor, m.range.first).replace("*", ""))
        }
        val boldGroup = m.groupValues[1]
        val italicGroup = m.groupValues[2]
        if (boldGroup.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ZK.text)) {
                append(boldGroup)
            }
        } else {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = ZK.text.copy(alpha = 0.88f))) {
                append(italicGroup)
            }
        }
        cursor = m.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor).replace("*", ""))
    }
}

@Composable
private fun TypingDotsRow(label: String) {
    val inf = rememberInfiniteTransition(label = "typingDots")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (i in 0..2) {
            val aS = inf.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, delayMillis = i * 150, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$i"
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { alpha = aS.value; translationY = -(aS.value - 0.25f) * 12f }
                    .clip(CircleShape)
                    .background(ZK.accent)
            )
        }
        if (label.isNotBlank() && !label.equals("Typing...", ignoreCase = true)) {
            Spacer(Modifier.width(4.dp))
            Text(label, color = ZK.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AiShimmerPhoto(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    var effectiveUrl by remember(url) {
        val base = url.replaceFirst("http://", "https://")
        mutableStateOf(
            if (base.contains("i.pinimg.com/originals/", ignoreCase = true)) {
                base.replace("/originals/", "/736x/", ignoreCase = true)
            } else base
        )
    }
    var loading by remember(effectiveUrl) { mutableStateOf(true) }
    var failed by remember(effectiveUrl) { mutableStateOf(false) }
    Box(modifier = modifier) {
        AsyncImage(
            model = effectiveUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onLoading = { loading = true; failed = false },
            onSuccess = { loading = false; failed = false },
            onError = {
                if (effectiveUrl.contains("i.pinimg.com/736x/", ignoreCase = true)) {
                    effectiveUrl = effectiveUrl.replace("/736x/", "/564x/", ignoreCase = true)
                } else {
                    loading = false; failed = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (loading) {
            Box(Modifier.fillMaxSize().shimmerBg())
        } else if (failed) {
            Box(Modifier.fillMaxSize().background(ZK.fill), contentAlignment = Alignment.Center) {
                Text("Image unavailable", color = ZK.dim, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun AiInlineImageCard(img: AiImageResult) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().widthIn(max = 320.dp)) {
        AiShimmerPhoto(
            url = img.url,
            contentDescription = img.caption,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { open = true }
        )
        if (!img.caption.isNullOrBlank()) {
            Text(img.caption, color = ZK.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
    }
    if (open) AiImageViewer(img.url, img.caption, null) { open = false }
}

@Composable
private fun AiImageStrip(imgs: List<AiImageResult>) {
    if (imgs.isEmpty()) return
    var sel by remember { mutableStateOf<AiImageResult?>(null) }
    val shown = imgs.take(6)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (shown.size) {
            1 -> {
                val im = shown[0]
                AiShimmerPhoto(
                    url = im.url,
                    contentDescription = im.caption,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { sel = im }
                )
            }
            2 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shown.forEach { im ->
                        AiShimmerPhoto(
                            url = im.url,
                            contentDescription = im.caption,
                            modifier = Modifier
                                .weight(1f)
                                .height(148.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { sel = im }
                        )
                    }
                }
            }
            3 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiShimmerPhoto(
                        url = shown[0].url,
                        contentDescription = shown[0].caption,
                        modifier = Modifier
                            .weight(1.15f)
                            .height(196.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { sel = shown[0] }
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        shown.drop(1).forEach { im ->
                            AiShimmerPhoto(
                                url = im.url,
                                contentDescription = im.caption,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(95.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { sel = im }
                            )
                        }
                    }
                }
            }
            else -> {
                val variant = kotlin.math.abs((shown.firstOrNull()?.url?.hashCode() ?: 0)) % 3
                when (variant) {
                    0 -> {
                        // Editorial horizontal showcase rail
                        LazyRow(
                            Modifier.bleed(),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(shown, key = { it.url }) { im ->
                                AiShimmerPhoto(
                                    url = im.url,
                                    contentDescription = im.caption,
                                    modifier = Modifier
                                        .width(164.dp)
                                        .height(212.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { sel = im }
                                )
                            }
                        }
                    }
                    1 -> {
                        // Hero banner + bottom 3-up strip
                        AiShimmerPhoto(
                            url = shown[0].url,
                            contentDescription = shown[0].caption,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(184.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { sel = shown[0] }
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            shown.drop(1).take(3).forEach { im ->
                                AiShimmerPhoto(
                                    url = im.url,
                                    contentDescription = im.caption,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(104.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { sel = im }
                                )
                            }
                        }
                    }
                    else -> {
                        // Bento collage: 2-up top row + 3-up bottom row
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            shown.take(2).forEach { im ->
                                AiShimmerPhoto(
                                    url = im.url,
                                    contentDescription = im.caption,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(138.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { sel = im }
                                )
                            }
                        }
                        val bottom = shown.drop(2)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            bottom.take(3).forEach { im ->
                                AiShimmerPhoto(
                                    url = im.url,
                                    contentDescription = im.caption,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(96.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { sel = im }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    sel?.let { AiImageViewer(it.url, it.caption, it.source) { sel = null } }
}

@Composable
private fun AiVideoStrip(videos: List<com.nyyrox.aniverse.data.ai.AiVideoResult>) {
    if (videos.isEmpty()) return
    var activeVideo by remember { mutableStateOf<com.nyyrox.aniverse.data.ai.AiVideoResult?>(null) }
    LazyRow(
        Modifier.bleed(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(videos, key = { it.videoId }) { vid ->
            val isShort = vid.duration.equals("Short", ignoreCase = true) ||
                vid.duration.equals("Reel", ignoreCase = true) ||
                vid.duration.equals("Pin Video", ignoreCase = true) ||
                vid.source.contains("Short", ignoreCase = true) ||
                vid.source.equals("Instagram", ignoreCase = true) ||
                vid.source.equals("Pinterest", ignoreCase = true)
            val cardW = if (isShort) 142.dp else 236.dp
            val cardH = if (isShort) 226.dp else 134.dp
            Box(
                modifier = Modifier
                    .width(cardW)
                    .height(cardH)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ZK.fill)
                    .border(1.dp, ZK.lineStrong, RoundedCornerShape(16.dp))
                    .clickable { activeVideo = vid }
            ) {
                if (vid.thumbnailUrl.startsWith("http")) {
                    AiShimmerPhoto(
                        url = vid.thumbnailUrl,
                        contentDescription = vid.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(Color(0xFF2B1028), Color(0xFF141124), Color(0xFF0E0E14))
                            )
                        )
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.25f),
                                0.5f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                if (!vid.duration.isNullOrBlank()) {
                    Text(
                        text = vid.duration,
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = vid.title,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                )
            }
        }
    }
    activeVideo?.let { v ->
        AiVideoPlayerDialog(video = v, onDismiss = { activeVideo = null })
    }
}

@Composable
private fun AiVideoPlayerDialog(
    video: com.nyyrox.aniverse.data.ai.AiVideoResult,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var extracted by remember(video.videoId) { mutableStateOf<com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream?>(null) }
    var retryCount by remember(video.videoId) { mutableIntStateOf(0) }
    var useWebFallback by remember(video.videoId) { mutableStateOf(video.videoId.startsWith("ig_")) }
    var loading by remember(video.videoId) { mutableStateOf(video.streamUrl.isNullOrBlank()) }

    LaunchedEffect(video.videoId, retryCount) {
        if (video.videoId.startsWith("ig_")) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        if (retryCount > 0) com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.invalidate(video.videoId)
        extracted = com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(video.videoId)
        if (extracted == null && video.streamUrl.isNullOrBlank()) useWebFallback = true
        loading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val ext = extracted
            val fallbackUrl = video.streamUrl
            if (useWebFallback) {
                val isIg = video.videoId.startsWith("ig_")
                val isPortrait = isIg || video.duration.equals("Short", true) || video.duration.equals("Reel", true) || video.source.contains("Short", true)
                val embedUrl = if (isIg) {
                    "https://www.instagram.com/reel/${video.videoId.removePrefix("ig_")}/embed/captioned/"
                } else {
                    "https://www.youtube.com/embed/${video.videoId}?autoplay=1&playsinline=1&rel=0"
                }
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { c ->
                        android.webkit.WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            webChromeClient = android.webkit.WebChromeClient()
                            webViewClient = android.webkit.WebViewClient()
                            loadUrl(embedUrl)
                        }
                    },
                    onRelease = { it.destroy() },
                    modifier = if (isPortrait) {
                        Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(9f / 16f)
                    } else {
                        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 64.dp)
                    }
                )
            } else if (loading) {
                CircularProgressIndicator(color = ZK.accent, modifier = Modifier.align(Alignment.Center))
            } else if (ext != null || !fallbackUrl.isNullOrBlank()) {
                val player = remember(ext, fallbackUrl) {
                    val chosenVariant = ext?.let {
                        com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.pickVariantForNetwork(
                            it.variants,
                            com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.detectHeroNetworkTier(ctx),
                            com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.detectSafeAutoMaxHeight(ctx)
                        )
                    }
                    val playUrl = ext?.hlsUrl ?: ext?.progressiveFallback?.streamUrl ?: chosenVariant?.streamUrl ?: ext?.streamUrl ?: fallbackUrl!!
                    val ua = if (playUrl == ext?.progressiveFallback?.streamUrl) ext.progressiveFallback?.userAgent ?: ext.userAgent else chosenVariant?.userAgent ?: ext?.userAgent ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                    val isHls = (playUrl == ext?.hlsUrl) || playUrl.contains(".m3u8")
                    val rawFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                        .setUserAgent(ua)
                        .setConnectTimeoutMs(15_000)
                        .setReadTimeoutMs(20_000)
                        .setAllowCrossProtocolRedirects(true)
                    val videoFactory: androidx.media3.datasource.DataSource.Factory =
                        if (!isHls && playUrl.contains("googlevideo.com")) {
                            com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(rawFactory)
                        } else rawFactory

                    val mediaSource: androidx.media3.exoplayer.source.MediaSource = if (isHls) {
                        androidx.media3.exoplayer.hls.HlsMediaSource.Factory(videoFactory)
                            .createMediaSource(androidx.media3.common.MediaItem.fromUri(playUrl))
                    } else {
                        val vs = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(videoFactory)
                            .createMediaSource(androidx.media3.common.MediaItem.fromUri(playUrl))
                        val isMuxedProg = playUrl == ext?.progressiveFallback?.streamUrl
                        val audioUrl = if (isMuxedProg) null else chosenVariant?.audioUrl ?: ext?.audioUrl
                        val isAdaptiveOnly = !isMuxedProg && (chosenVariant?.isAdaptiveVideoOnly == true || (chosenVariant == null && ext?.isAdaptiveVideoOnly == true))
                        if (isAdaptiveOnly && !audioUrl.isNullOrBlank()) {
                            val aUa = chosenVariant?.audioUserAgent ?: ext?.audioUserAgent ?: ua
                            val aRaw = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                                .setUserAgent(aUa)
                                .setConnectTimeoutMs(15_000)
                                .setReadTimeoutMs(20_000)
                                .setAllowCrossProtocolRedirects(true)
                            val aFac = if (audioUrl.contains("googlevideo.com")) {
                                com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                                    aRaw,
                                    com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.AUDIO_CHUNK_SIZE_BYTES
                                )
                            } else aRaw
                            val audioSrc = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(aFac)
                                .createMediaSource(androidx.media3.common.MediaItem.fromUri(audioUrl))
                            androidx.media3.exoplayer.source.MergingMediaSource(true, false, vs, audioSrc)
                        } else vs
                    }

                    val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
                        .setBufferDurationsMs(15_000, 120_000, 1_500, 3_000)
                        .build()

                    androidx.media3.exoplayer.ExoPlayer.Builder(ctx)
                        .setLoadControl(loadControl)
                        .build().apply {
                        addListener(object : androidx.media3.common.Player.Listener {
                            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                                if (retryCount == 0 && !video.videoId.startsWith("ig_")) retryCount++
                                else useWebFallback = true
                            }
                        })
                        setMediaSource(mediaSource)
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(player) {
                    onDispose { player.release() }
                }
                androidx.compose.runtime.key(player) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { c ->
                            (android.view.LayoutInflater.from(c).inflate(com.nyyrox.aniverse.R.layout.view_texture_player, null) as androidx.media3.ui.PlayerView).apply {
                                keepScreenOn = true
                                this.player = player
                                useController = true
                            }
                        },
                        update = { pv -> if (pv.player !== player) pv.player = player },
                        onRelease = { pv -> pv.player = null },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Text("Could not extract playable stream", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            if (!video.videoId.startsWith("ig_")) {
                Text(
                    text = if (useWebFallback) "Native Player" else "Web Player",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { useWebFallback = !useWebFallback }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun AiCastRow(cast: List<AiCastMember>) {
    var sel by remember { mutableStateOf<AiCastMember?>(null) }
    LazyRow(Modifier.bleed(), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(cast, key = { _, c -> c.name + c.photo }) { idx, c ->
            EnterAnim(delayMs = idx * 60) { Column(
                modifier = Modifier.width(76.dp).clickable { sel = c },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(
                    model = c.photo,
                    contentDescription = c.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(CircleShape).shimmerBg().border(1.5.dp, ZK.accent.copy(alpha = 0.55f), CircleShape)
                )
                Text(c.name, color = ZK.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                if (!c.role.isNullOrBlank()) {
                    Text(c.role, color = ZK.muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } }
        }
    }
    sel?.let { AiImageViewer(it.photo.replace("/w500/", "/original/"), it.name, it.role) { sel = null } }
}

@Composable
private fun AiImageViewer(url: String, title: String?, subtitle: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val a by animateFloatAsState(if (shown) 1f else 0f, tween(280, easing = FastOutSlowInEasing), label = "viewer")
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f * a)).clickable(onClick = onDismiss)) {
            AsyncImage(
                model = url.replaceFirst("http://", "https://"),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(bottom = 96.dp).graphicsLayer { alpha = a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a }
            )
            Box(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp).size(44.dp)
                    .clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(22.dp)) }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!title.isNullOrBlank()) Text(title, color = ZK.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                if (!subtitle.isNullOrBlank()) Text(subtitle, color = ZK.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AiMediaRailCard(
    card: AiAnimeCard,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(268.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ZK.fill)
            .border(1.dp, ZK.lineStrong, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!card.cover.isNullOrBlank()) {
            AsyncImage(
                model = card.cover,
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 54.dp, height = 78.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = card.title,
                color = ZK.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val epLabel = card.episodes?.let { "$it ep" }
                ?: card.latestEpisode?.let { "Ep $it latest" }
            val meta = listOfNotNull(
                card.format,
                card.year?.toString(),
                epLabel,
                card.score?.let { "★ $it" }
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(meta, color = ZK.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val tags = buildList {
                card.status?.replace("_", " ")?.lowercase()?.replaceFirstChar { it.uppercase() }?.let(::add)
                addAll(card.genres.take(2))
            }.joinToString(" · ")
            if (tags.isNotBlank()) {
                Text(tags, color = ZK.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Open show",
            tint = ZK.muted,
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer { rotationZ = 180f }
        )
    }
}

@Composable
private fun ZenkaGlyph(phase: ZenkaPhase, glyphSize: Dp = 28.dp, color: Color = ZK.text) {
    val busy = phase == ZenkaPhase.THINKING
    val t = rememberInfiniteTransition(label = "glyph")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(if (busy) 1200 else 2400, easing = LinearEasing)), label = "rot")
    val rot2 by t.animateFloat(0f, -360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "rot2")
    val pulse by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (busy) 1200 else 3800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val arcAlpha by animateFloatAsState(if (busy) 1f else 0.55f, label = "arcAlpha")

    Canvas(Modifier.size(glyphSize)) {
        val s = size.minDimension
        val c = center
        val r = s * 0.42f
        val w = s * 0.045f
        drawCircle(color.copy(alpha = 0.22f), r, c, style = Stroke(w * 0.7f))
        rotate(if (busy) rot else 0f, c) {
            drawArc(
                color = color.copy(alpha = arcAlpha),
                startAngle = 0f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(w, cap = StrokeCap.Round)
            )
        }
        if (busy) {
            rotate(rot2, c) {
                drawCircle(
                    color = color.copy(alpha = 0.35f),
                    radius = r * 0.66f,
                    center = c,
                    style = Stroke(w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.04f, s * 0.07f)))
                )
            }
        }
        val dot = s * 0.11f * (if (busy) 1f - 0.45f * pulse else 1f + 0.14f * pulse)
        drawCircle(color.copy(alpha = if (busy) 1f - 0.45f * pulse else 1f), dot, c)
    }
}
