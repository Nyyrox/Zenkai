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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

/** Assistant text bubble: dark surface, hairline highlight border, soft drop shadow. */
@Composable
private fun AiBubble(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp)
    Column(
        Modifier
            .widthIn(max = 340.dp)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(ZK.surface)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))), shape)
            .padding(horizontal = 15.dp, vertical = 12.dp)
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
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = msg.content,
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                modifier = Modifier
                                    .widthIn(max = 300.dp)
                                    .shadow(14.dp, RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp), ambientColor = ZK.accent, spotColor = ZK.accent)
                                    .clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                                    .background(Brush.linearGradient(listOf(ZK.accent, ZK.accentDeep)))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        // Clean borderless Chai-style assistant message with inline images between paragraphs
                        Column(
                            modifier = Modifier.fillMaxWidth().animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val imgs = msg.images
                            val matches = remember(msg.content) { IMG_MARKER.findAll(msg.content).toList() }
                            if (matches.isNotEmpty()) {
                                var cursor = 0
                                matches.forEach { m ->
                                    if (m.range.first > cursor) {
                                        val segment = msg.content.substring(cursor, m.range.first).trim()
                                        if (segment.isNotBlank()) {
                                            AiBubble { ZenkaRichText(segment) }
                                        }
                                    }
                                    val imgIdx = m.groupValues[1].toIntOrNull() ?: -1
                                    imgs.getOrNull(imgIdx)?.let { AiInlineImageCard(it) }
                                    cursor = m.range.last + 1
                                }
                                if (cursor < msg.content.length) {
                                    val tail = msg.content.substring(cursor).trim()
                                    if (tail.isNotBlank()) {
                                        AiBubble { ZenkaRichText(tail) }
                                    }
                                }
                                val used = matches.mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
                                AiImageStrip(imgs.filterIndexed { i, _ -> i !in used })
                            } else {
                                val paragraphs = msg.content.split(Regex("""\n{2,}""")).filter { it.isNotBlank() }
                                paragraphs.forEachIndexed { pIdx, para ->
                                    AiBubble { ZenkaRichText(para.trim()) }
                                    imgs.getOrNull(pIdx)?.let { AiInlineImageCard(it) }
                                }
                                AiImageStrip(imgs.drop(paragraphs.size))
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(ZK.fill)
                    .border(1.dp, borderC, RoundedCornerShape(24.dp))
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
        if (stream.isNotEmpty()) {
            val clean = remember(stream) { stream.replace(STREAM_MARKER, "") }
            AiBubble { Text(text = formatChaiProse(clean), color = ZK.text, fontSize = 15.sp, lineHeight = 22.sp) }
        } else {
            AiBubble { TypingDotsRow(label = status) }
        }
    }
}

@Composable
private fun ZenkaRichText(text: String) {
    val spoilerRegex = SPOILER
    val matches = remember(text) { spoilerRegex.findAll(text).toList() }
    if (matches.isEmpty()) {
        Text(
            text = formatChaiProse(text),
            color = ZK.text,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var cursor = 0
        matches.forEach { m ->
            if (m.range.first > cursor) {
                val before = text.substring(cursor, m.range.first).trim()
                if (before.isNotBlank()) {
                    Text(
                        text = formatChaiProse(before),
                        color = ZK.text,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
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
                Text(
                    text = formatChaiProse(after),
                    color = ZK.text,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

private fun formatChaiProse(text: String): AnnotatedString = buildAnnotatedString {
    val regex = Regex("""\*\*([^*]+)\*\*|\*([^*]+)\*""")
    var cursor = 0
    for (m in regex.findAll(text)) {
        if (m.range.first > cursor) {
            append(text.substring(cursor, m.range.first))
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
        append(text.substring(cursor))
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
private fun AiInlineImageCard(img: AiImageResult) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().widthIn(max = 320.dp)) {
        AsyncImage(
            model = img.url.replaceFirst("http://", "https://"),
            contentDescription = img.caption,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(12.dp))
                .shimmerBg()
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
    LazyRow(Modifier.bleed(), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(imgs, key = { it.url }) { im ->
            AsyncImage(
                model = im.url.replaceFirst("http://", "https://"),
                contentDescription = im.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 150.dp, height = 104.dp).clip(RoundedCornerShape(12.dp)).shimmerBg().clickable { sel = im }
            )
        }
    }
    sel?.let { AiImageViewer(it.url, it.caption, it.source) { sel = null } }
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
