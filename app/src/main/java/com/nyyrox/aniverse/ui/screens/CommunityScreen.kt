package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.alpha
import com.nyyrox.aniverse.data.giphy.GifItem
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.community.CommunityRoomSocket
import com.nyyrox.aniverse.data.community.RoomOnlineUser
import com.nyyrox.aniverse.data.community.RoomTypingUser
import com.nyyrox.aniverse.data.ascension.calculateLevelFromXp
import com.nyyrox.aniverse.data.ascension.getHunterRank
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nyyrox.aniverse.R

/* ------------------------------------------------------------------ Data Models */

data class CommunityMessage(
    val id: String,
    val userId: String?,
    val username: String,
    val avatarUrl: String?,
    val frame: String?,
    val category: String,
    val title: String,
    val content: String,
    val animeId: String?,
    val animeTitle: String?,
    val animeImage: String?,
    val likes: Int,
    val isLikedByMe: Boolean = false,
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val createdAt: String,
    val isPending: Boolean = false,
    val replyTo: String? = null,
    val replyName: String? = null,
    val replyText: String? = null
)

data class CommunityChannel(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val desc: String,
    val tint: Color,
    val starters: List<String>
)

val CHANNELS = listOf(
    CommunityChannel(
        id = "General",
        label = "general",
        icon = Icons.Default.Forum,
        desc = "Anything anime, anytime",
        tint = Color(0xFFF43F5E),
        starters = listOf(
            "What are you watching right now?",
            "Which anime made you cry the hardest?",
            "Best opening of all time, go.",
            "What anime did you drop and why?"
        )
    ),
    CommunityChannel(
        id = "Episode Talk",
        label = "episode-talk",
        icon = Icons.Default.Tv,
        desc = "React to the latest episodes",
        tint = Color(0xFF38BDF8),
        starters = listOf(
            "That episode… I have no words.",
            "Rate this week’s episode out of 10.",
            "Animation of the season so far?",
            "Who stole the show this week?"
        )
    ),
    CommunityChannel(
        id = "Recommendations",
        label = "recommendations",
        icon = Icons.Default.Whatshot,
        desc = "Hidden gems and sure bets",
        tint = Color(0xFFF59E0B),
        starters = listOf(
            "Recommend me something short and great.",
            "A hidden gem nobody talks about:",
            "Best anime to start with for a newbie?",
            "Something that feels like Frieren?"
        )
    ),
    CommunityChannel(
        id = "Theories",
        label = "theories",
        icon = Icons.Default.AutoAwesome,
        desc = "Lore, predictions, spoilers",
        tint = Color(0xFFA78BFA),
        starters = listOf(
            "My wildest prediction is…",
            "Is the villain actually right?",
            "A detail everyone missed:",
            "How do you think it ends?"
        )
    ),
    CommunityChannel(
        id = "Suggestions",
        label = "suggestions",
        icon = Icons.Default.Lightbulb,
        desc = "Feature requests & ideas for Zenkai",
        tint = Color(0xFFFBBF24),
        starters = listOf(
            "Feature idea: add…",
            "Please improve…",
            "Extension or server request:"
        )
    ),
    CommunityChannel(
        id = "Error Reports",
        label = "error-reports",
        icon = Icons.Default.BugReport,
        desc = "Player bugs, extension logs & mismatched shows",
        tint = Color(0xFFEF4444),
        starters = listOf(
            "Server not loading on episode…",
            "Wrong show matched on MovieBox…",
            "Extension failed with logs:"
        )
    )
)

private val EMOJIS = listOf("🔥", "❤️", "✨", "🍿", "😂", "😭", "💯", "👑", "🫡")
private const val MAX_MSG_LEN = 600

/* ------------------------------------------------------------------ Media, replies, reactions */

data class CmReaction(val emoji: String, val count: Int, val mine: Boolean)

private class CmEmoji(val e: String, val res: Int)

/** Open-source Fluent Emoji (MIT, Microsoft) bundled in res/drawable-nodpi. The database stores the unicode char. */
private val CM_REACTIONS = listOf(
    CmEmoji("💀", R.drawable.emoji_skull), CmEmoji("🗿", R.drawable.emoji_moai),
    CmEmoji("🫠", R.drawable.emoji_melt), CmEmoji("🤯", R.drawable.emoji_mind),
    CmEmoji("🥹", R.drawable.emoji_tears), CmEmoji("🫡", R.drawable.emoji_salute),
    CmEmoji("🍿", R.drawable.emoji_popcorn), CmEmoji("👀", R.drawable.emoji_eyes),
    CmEmoji("🔥", R.drawable.emoji_fire), CmEmoji("🫶", R.drawable.emoji_hearthands),
    CmEmoji("😭", R.drawable.emoji_cry), CmEmoji("🤣", R.drawable.emoji_lmao)
)

private val cmHttp = OkHttpClient()

private fun cmOpenUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}

private val CM_EMOJI_TOKEN_ONLY = Regex("""\[EMOJI\|https?://[^|\]\s]+\|([^\]]*)\]""")

internal val CM_INPUT_EMOJI_VISUAL_TRANSFORM = VisualTransformation { original ->
    val src = original.text
    val matches = CM_EMOJI_TOKEN_ONLY.findAll(src).toList()
    if (matches.isEmpty()) {
        return@VisualTransformation TransformedText(original, OffsetMapping.Identity)
    }
    val sb = StringBuilder()
    val origToTrans = IntArray(src.length + 1)
    val transToOrigList = mutableListOf<Int>()
    var cursor = 0

    for (m in matches) {
        val start = m.range.first
        val end = m.range.last + 1
        while (cursor < start) {
            origToTrans[cursor] = sb.length
            transToOrigList.add(cursor)
            sb.append(src[cursor])
            cursor++
        }
        val label = ":${m.groupValues[1].ifBlank { "emoji" }}:"
        val transStart = sb.length
        sb.append(label)
        for (i in start until end) {
            origToTrans[i] = if (i == start) transStart else sb.length
        }
        for (j in label.indices) {
            transToOrigList.add(if (j == 0) start else end)
        }
        cursor = end
    }
    while (cursor < src.length) {
        origToTrans[cursor] = sb.length
        transToOrigList.add(cursor)
        sb.append(src[cursor])
        cursor++
    }
    origToTrans[src.length] = sb.length
    transToOrigList.add(src.length)

    val transToOrig = transToOrigList.toIntArray()
    val mapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int =
            origToTrans[offset.coerceIn(0, origToTrans.lastIndex)]
        override fun transformedToOriginal(offset: Int): Int =
            transToOrig[offset.coerceIn(0, transToOrig.lastIndex)]
    }
    TransformedText(androidx.compose.ui.text.AnnotatedString(sb.toString()), mapping)
}

private sealed class CmSeg {
    data class Text(val v: String) : CmSeg()
    data class Media(val url: String, val video: Boolean, val alt: String) : CmSeg()
    data class Emoji(val url: String, val name: String) : CmSeg()
    data class Link(val url: String) : CmSeg()
    data class ZenkaCard(val title: String, val subtitle: String, val imageUrl: String, val linkUrl: String) : CmSeg()
    data class ZenkaVideo(val videoId: String, val title: String, val thumbUrl: String, val source: String, val duration: String, val url: String) : CmSeg()
    data class ZenkaVs(val nameA: String, val imgA: String, val nameB: String, val imgB: String, val winProbA: Int, val winner: String, val summary: String) : CmSeg()
}

private fun cmSafeImageUrl(raw: String): String {
    val clean = raw.trim().replaceFirst("http://", "https://")
    return if (clean.contains("i.pinimg.com/originals/", ignoreCase = true)) {
        clean.replace("/originals/", "/736x/", ignoreCase = true)
    } else clean
}

// "[EMOJI|url|name]", ":noto-<id>:", ":7tv-<id>:", "[GIF|url|title]", "[ZENKA_CARD|...]", "[ZENKA_VIDEO|...]", "[ZENKA_VS|...]" or any bare http(s) URL
private val CM_TOKEN = Regex("""\[ZENKA_CARD\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)(?:\|([^\]]*))?\]|\[ZENKA_VIDEO\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)(?:\|([^|\]]*)\|([^\]]*))?\]|\[ZENKA_VS\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^\]]*)\]|\[EMOJI\|(https?://[^|\]\s]+)\|([^\]]*)\]|\[GIF\|(https?://[^|\]\s]+)\|([^\]]*)\]|:(noto|7tv)-([0-9A-Za-z_]+):|(https?://[^\s<>"']+)""", RegexOption.IGNORE_CASE)
private val CM_VIDEO = Regex("""\.(mp4|webm|mov|m4v)(\?|#|$)""", RegexOption.IGNORE_CASE)
private val CM_IMAGE = Regex("""\.(gif|jpe?g|png|webp|avif|bmp)(\?|#|$)""", RegexOption.IGNORE_CASE)
private val CM_IMG_HOST = Regex("""^https?://(?:[\w-]+\.)?(?:giphy\.com/media|tenor\.com/|media\.tenor\.com|i\.giphy\.com|cdn\.7tv\.app|i\.pinimg\.com)""", RegexOption.IGNORE_CASE)
private val CM_TAIL = Regex("""[.,;:!?)\]]+$""")
private val CM_GIFISH = Regex("gif|giphy|tenor", RegexOption.IGNORE_CASE)

private fun parseCm(rawText: String): List<CmSeg> {
    // Collapse accidental newlines inside [ZENKA_...|...] tags and close truncated trailing [ZENKA_... tag if needed
    var text = rawText.replace(Regex("""\[(ZENKA_(?:CARD|VIDEO|VS)\|[^\]]*)\]""")) { m ->
        "[" + m.groupValues[1].replace(Regex("""\s*\r?\n\s*"""), "") + "]"
    }
    val openIdx = text.lastIndexOf("[ZENKA_")
    if (openIdx >= 0 && text.indexOf(']', openIdx) == -1) {
        val tail = text.substring(openIdx).replace(Regex("""\s*\r?\n\s*"""), "")
        text = text.substring(0, openIdx) + tail + "]"
    }
    val out = mutableListOf<CmSeg>()
    var last = 0
    for (m in CM_TOKEN.findAll(text)) {
        if (m.range.first > last) out += CmSeg.Text(text.substring(last, m.range.first))
        val zcTitle = m.groupValues[1].trim()
        val zvF1 = m.groupValues[5].trim()
        val zvsA = m.groupValues[11].trim()
        val emojiTok = m.groupValues[18]
        val gifTok = m.groupValues[20]
        val shortKind = m.groupValues[22].lowercase()
        val shortId = m.groupValues[23]
        when {
            zcTitle.isNotEmpty() || m.groupValues[3].isNotBlank() -> {
                val img = cmSafeImageUrl(m.groupValues[3])
                val lnk = cmSafeImageUrl(m.groupValues[4].ifBlank { img })
                if (img.startsWith("http")) {
                    out += CmSeg.ZenkaCard(
                        title = zcTitle.ifBlank { "Anime Visual" },
                        subtitle = m.groupValues[2].trim(),
                        imageUrl = img,
                        linkUrl = lnk
                    )
                }
            }
            zvF1.isNotEmpty() -> {
                // Support both 6-field [ZENKA_VIDEO|id|title|thumb|source|dur|url] and 4-field [ZENKA_VIDEO|title|source|thumb|url]
                val f2 = m.groupValues[6].trim()
                val f3 = m.groupValues[7].trim()
                val f4 = m.groupValues[8].trim()
                val f5 = m.groupValues[9].trim()
                val f6 = m.groupValues[10].trim()
                if (f5.isNotEmpty() || f6.isNotEmpty()) {
                    out += CmSeg.ZenkaVideo(
                        videoId = zvF1,
                        title = f2.ifBlank { "Video" },
                        thumbUrl = f3,
                        source = f4.ifBlank { "YouTube" },
                        duration = f5,
                        url = f6
                    )
                } else {
                    val ytId = Regex("""(?:v=|shorts/|youtu\.be/)([A-Za-z0-9_-]{6,})""").find(f4)?.groupValues?.getOrNull(1) ?: zvF1
                    out += CmSeg.ZenkaVideo(
                        videoId = ytId,
                        title = zvF1.ifBlank { "Video" },
                        thumbUrl = f3,
                        source = f2.ifBlank { "YouTube" },
                        duration = "",
                        url = f4
                    )
                }
            }
            zvsA.isNotEmpty() -> {
                out += CmSeg.ZenkaVs(
                    nameA = zvsA,
                    imgA = cmSafeImageUrl(m.groupValues[12]),
                    nameB = m.groupValues[13].trim(),
                    imgB = cmSafeImageUrl(m.groupValues[14]),
                    winProbA = m.groupValues[15].trim().toIntOrNull()?.coerceIn(1, 99) ?: 50,
                    winner = m.groupValues[16].trim(),
                    summary = m.groupValues[17].trim()
                )
            }
            emojiTok.isNotEmpty() -> {
                out += CmSeg.Emoji(emojiTok, m.groupValues[19].ifBlank { "emoji" })
            }
            shortKind.isNotEmpty() && shortId.isNotEmpty() -> {
                val url = if (shortKind == "noto") {
                    "https://fonts.gstatic.com/s/e/notoemoji/latest/$shortId/512.webp"
                } else {
                    "https://cdn.7tv.app/emote/$shortId/2x.webp"
                }
                out += CmSeg.Emoji(url, shortId)
            }
            else -> {
                var url = if (gifTok.isNotEmpty()) gifTok else m.groupValues[24]
                var tail = ""
                if (gifTok.isEmpty()) {
                    val t = CM_TAIL.find(url)
                    if (t != null) {
                        tail = t.value
                        url = url.dropLast(tail.length)
                    }
                }
                out += when {
                    CM_VIDEO.containsMatchIn(url) -> CmSeg.Media(url, true, m.groupValues[21])
                    gifTok.isNotEmpty() || CM_IMAGE.containsMatchIn(url) || CM_IMG_HOST.containsMatchIn(url) -> CmSeg.Media(url, false, m.groupValues[21])
                    else -> CmSeg.Link(url)
                }
                if (tail.isNotEmpty()) out += CmSeg.Text(tail)
            }
        }
        last = m.range.last + 1
    }
    if (last < text.length) out += CmSeg.Text(text.substring(last))
    return out.filter { it !is CmSeg.Text || it.v.isNotBlank() }
}

/** One-line description for reply quotes and the menu header. */
private fun cmPreview(text: String): String =
    parseCm(text).joinToString(" ") {
        when (it) {
            is CmSeg.Text -> it.v
            is CmSeg.Link -> "link"
            is CmSeg.Emoji -> ":${it.name}:"
            is CmSeg.Media -> if (it.video) "🎬 Video" else if (CM_GIFISH.containsMatchIn(it.url)) "GIF" else "📷 Photo"
            is CmSeg.ZenkaCard -> "🖼️ ${it.title}"
            is CmSeg.ZenkaVideo -> "🎬 ${it.title}"
            is CmSeg.ZenkaVs -> "⚔️ ${it.nameA} vs ${it.nameB}"
        }
    }.replace("||", "").replace(Regex("\\s+"), " ").trim().take(120)

private fun cmSig(list: List<CommunityMessage>): String =
    list.joinToString("|") { "${it.id}:${it.likes}:${it.edited}:${it.content.length}" }

private fun cmBump(list: List<CmReaction>?, emoji: String, on: Boolean): List<CmReaction> {
    val cur = list.orEmpty()
    val r = cur.firstOrNull { it.emoji == emoji }
    if (r == null) return if (on) cur + CmReaction(emoji, 1, true) else cur
    val n = r.count + if (on) 1 else -1
    return if (n <= 0) cur.filter { it !== r } else cur.map { if (it === r) r.copy(count = n, mine = on) else it }
}

private val CM_CRIMSON: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

private val CM_CRIMSON_BRIGHT: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

private val CM_CRIMSON_DEEP: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brandSecondary

private val CM_CRIMSON_EDGE: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand

/** Custom geometric origami paper-plane send icon. */
@Composable
private fun CmSendPlaneIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val plane = Path().apply {
            moveTo(w * 0.12f, h * 0.46f)
            lineTo(w * 0.90f, h * 0.14f)
            lineTo(w * 0.62f, h * 0.88f)
            lineTo(w * 0.44f, h * 0.58f)
            close()
        }
        drawPath(
            path = plane,
            color = tint,
            style = Stroke(
                width = w * 0.11f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        drawPath(path = plane, color = tint.copy(alpha = 0.22f))
        drawLine(
            color = tint,
            start = Offset(w * 0.88f, h * 0.16f),
            end = Offset(w * 0.44f, h * 0.58f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun CmEmojiIcon(e: String, size: Dp) {
    val res = CM_REACTIONS.firstOrNull { it.e == e }?.res
    if (res != null) Image(painterResource(res), contentDescription = e, modifier = Modifier.size(size))
    else Text(e, fontSize = (size.value * 0.85f).sp)
}

@Composable
private fun CmPill(selected: Boolean, tint: Color, border: Color, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val isDark = LocalIsDark.current
    val idleBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) tint.copy(alpha = 0.16f) else idleBg)
            .border(0.8.dp, if (selected) tint.copy(alpha = 0.55f) else border.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

/** Small quoted block above a reply; tap jumps to the original. */
@Composable
private fun CmReplyQuote(name: String, text: String, accent: Color, isMe: Boolean = false, onClick: (() -> Unit)?) {
    val isDark = LocalIsDark.current
    val quoteBg = when {
        isMe -> Color.Black.copy(alpha = 0.22f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.05f)
    }
    val quoteBar = if (isMe) Color.White.copy(alpha = 0.85f) else CM_CRIMSON
    val nameColor = when {
        isMe -> Color.White
        isDark -> Color(0xFFF3F4F6)
        else -> Color(0xFF0F172A)
    }
    val textColor = when {
        isMe -> Color.White.copy(alpha = 0.86f)
        isDark -> Color(0xFFF3F4F6).copy(alpha = 0.72f)
        else -> Color(0xFF334155)
    }

    Row(
        modifier = Modifier
            .padding(bottom = 6.dp)
            .widthIn(max = 240.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .background(quoteBg)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Box(Modifier.fillMaxHeight().width(3.dp).background(quoteBar))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = nameColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, fontSize = 11.sp, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** GIF / photo inline (tap = fullscreen with pinch-zoom), video card (tap = fullscreen player). */
@Composable
private fun CmMediaBlock(m: CmSeg.Media) {
    var viewer by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    if (failed) {
        Text(
            text = m.alt.ifBlank { m.url },
            fontSize = 12.sp,
            color = Color(0xFF93C5FD),
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable { cmOpenUrl(context, m.url) }
        )
    } else if (m.video) {
        Box(
            modifier = Modifier
                .width(230.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable { viewer = true },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Text("Video", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        }
        if (viewer) CmVideoPlayer(m.url) { viewer = false }
    } else {
        AsyncImage(
            model = m.url,
            contentDescription = m.alt,
            onError = { failed = true },
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 100.dp, max = 240.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { viewer = true }
        )
        if (viewer) CmImageViewer(m.url) { viewer = false }
    }
}

@Composable
private fun CmImageViewer(url: String, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        ) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale == 1f) Offset.Zero else offset + pan
                        }
                    }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@Composable
private fun CmVideoPlayer(url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val holder = remember { arrayOfNulls<VideoView>(1) }
    DisposableEffect(Unit) { onDispose { holder[0]?.stopPlayback() } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        val vv = VideoView(ctx)
                        val mc = MediaController(ctx)
                        mc.setAnchorView(vv)
                        vv.setMediaController(mc)
                        vv.setOnPreparedListener { mp -> ready = true; mp.start() }
                        vv.setOnErrorListener { _, _, _ -> failed = true; true }
                        vv.setVideoURI(Uri.parse(url))
                        holder[0] = vv
                        addView(vv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                    }
                }
            )
            if (!ready && !failed) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
            if (failed) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Can't play this video here", color = Color.White, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Open in browser",
                        color = Color(0xFF93C5FD),
                        fontSize = 13.sp,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { cmOpenUrl(context, url) }
                    )
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@Composable
private fun CmMenuRow(icon: ImageVector, label: String, tint: Color, bg: Color = Color.Transparent, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tint)
    }
}

/** Compact long-press menu: reaction grid + Reply / Copy / Edit / Unsend. */
@Composable
private fun CmMessageMenu(
    mine: Boolean,
    canPin: Boolean = false,
    isPinned: Boolean = false,
    preview: String,
    myReacts: Set<String>,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onPin: () -> Unit = {},
    onUnsend: () -> Unit
) {
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    var armed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(25.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
                .padding(12.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (isDark) Color(0xFF14171E) else Color.White, shape)
                    .border(1.dp, colors.glass.border, shape)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(8.dp)
            ) {
                if (preview.isNotBlank()) {
                    Text(preview, fontSize = 11.5.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                CM_REACTIONS.chunked(6).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        rowItems.forEach { r ->
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (r.e in myReacts) colors.accent.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { onReact(r.e) },
                                contentAlignment = Alignment.Center
                            ) { CmEmojiIcon(r.e, 28.dp) }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.glass.border.copy(alpha = 0.6f), thickness = 0.8.dp)
                CmMenuRow(Icons.AutoMirrored.Filled.Reply, "Reply", colors.textPrimary, onClick = onReply)
                CmMenuRow(Icons.Default.ContentCopy, "Copy", colors.textPrimary, onClick = onCopy)
                if (canPin) {
                    CmMenuRow(
                        Icons.Default.PushPin,
                        if (isPinned) "Unpin" else "Pin message",
                        CM_CRIMSON_EDGE,
                        onClick = onPin
                    )
                }
                if (mine) {
                    CmMenuRow(Icons.Default.Edit, "Edit", colors.textPrimary, onClick = onEdit)
                    CmMenuRow(
                        Icons.Default.Delete,
                        if (armed) "Tap again to unsend" else "Unsend",
                        Color(0xFFF87171),
                        bg = if (armed) Color(0xFFF87171).copy(alpha = 0.12f) else Color.Transparent
                    ) { if (armed) onUnsend() else armed = true }
                }
            }
        }
    }
}

private sealed class ChatRowItem {
    data class DayHeader(val key: String, val label: String) : ChatRowItem()
    data class Message(
        val key: String,
        val msg: CommunityMessage,
        val first: Boolean,
        val last: Boolean
    ) : ChatRowItem()
}

/* ------------------------------------------------------------------ Helpers */

private fun JSONObject.optNullableString(key: String): String? {
    if (isNull(key)) return null
    val v = optString(key).trim()
    return if (v.isEmpty() || v.equals("null", ignoreCase = true) || v.equals("undefined", ignoreCase = true)) null else v
}

private fun splitAuthor(author: String): Pair<String, String?> {
    val trimmed = author.trim()
    val match = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(trimmed)
    if (match != null) {
        val name = match.groupValues[1].trim()
        val handle = match.groupValues[2].trim()
        return Pair(name.ifBlank { handle }, handle)
    }
    if (trimmed.startsWith("@")) {
        val h = trimmed.removePrefix("@").trim()
        return Pair(h, h)
    }
    return Pair(trimmed, null)
}

private fun parseIsoDate(iso: String?): Date? {
    if (iso.isNullOrBlank()) return null
    return try {
        val clean = iso.substringBefore(".").substringBefore("Z").substringBefore("+")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        sdf.parse(clean)
    } catch (_: Exception) {
        null
    }
}

private fun formatTime(iso: String): String {
    val date = parseIsoDate(iso) ?: return ""
    val sdf = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
    return sdf.format(date)
}

private fun dayLabel(iso: String): String {
    val date = parseIsoDate(iso) ?: return "Today"
    val now = Calendar.getInstance()
    val msgCal = Calendar.getInstance().apply { time = date }
    if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Today"
    }
    now.add(Calendar.DAY_OF_YEAR, -1)
    if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Yesterday"
    }
    val fmt = SimpleDateFormat("d MMM", Locale.getDefault())
    return fmt.format(date)
}

private fun joins(a: CommunityMessage?, b: CommunityMessage?): Boolean {
    if (a == null || b == null || a.username != b.username) return false
    val ta = parseIsoDate(a.createdAt) ?: return false
    val tb = parseIsoDate(b.createdAt) ?: return false
    val calA = Calendar.getInstance().apply { time = ta }
    val calB = Calendar.getInstance().apply { time = tb }
    val sameDay = calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    val diffMs = Math.abs(tb.time - ta.time)
    return sameDay && diffMs < 5 * 60 * 1000
}

private fun buildRows(messages: List<CommunityMessage>): List<ChatRowItem> {
    val rows = mutableListOf<ChatRowItem>()
    messages.forEachIndexed { i, msg ->
        val prev = messages.getOrNull(i - 1)
        val next = messages.getOrNull(i + 1)

        val prevDate = prev?.let { parseIsoDate(it.createdAt) }
        val curDate = parseIsoDate(msg.createdAt)
        val isNewDay = if (prevDate != null && curDate != null) {
            val c1 = Calendar.getInstance().apply { time = prevDate }
            val c2 = Calendar.getInstance().apply { time = curDate }
            c1.get(Calendar.YEAR) != c2.get(Calendar.YEAR) ||
                    c1.get(Calendar.DAY_OF_YEAR) != c2.get(Calendar.DAY_OF_YEAR)
        } else {
            prev == null
        }

        if (isNewDay) {
            rows.add(ChatRowItem.DayHeader("day-${msg.id}", dayLabel(msg.createdAt)))
        }

        val first = !joins(prev, msg)
        val last = !joins(msg, next)
        rows.add(ChatRowItem.Message("msg-${msg.id}", msg, first = first, last = last))
    }
    return rows
}

/* ------------------------------------------------------------------ CommunityScreen */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onAnimeClick: ((Int) -> Unit)? = null,
    onOpenUserProfile: ((String) -> Unit)? = null,
    onOpenAscension: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDark.current
    val colors = LocalAppColors.current
    val haptic = LocalHapticFeedback.current

    val pageBg = colors.bg
    val cardElevated = colors.surfaceElevated
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val borderColor = colors.glass.border
    val accent = colors.accent

    val userProfile = vm.userProfile
    val myAvatar = userProfile.avatarUrl.takeIf { it.isNotBlank() }
    val myFrame = userProfile.avatarDecorationId ?: userProfile.avatarFrameId
    val currentUserId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId() ?: vm.userProfile.id
    val formattedAuthor = if (userProfile.username.isNotBlank()) {
        "${userProfile.displayName.ifBlank { "Otaku" }} (@${userProfile.username.removePrefix("@")})"
    } else {
        userProfile.displayName.ifBlank { "Otaku" }
    }
    val myUsername = userProfile.displayName.ifBlank { userProfile.username.ifBlank { "Otaku" } }

    var selectedChannelId by remember { mutableStateOf("General") }
    val activeChannel = CHANNELS.find { it.id == selectedChannelId } ?: CHANNELS.first()

    val roomSocket = remember(activeChannel.label, currentUserId) {
        CommunityRoomSocket(
            scope = scope,
            channelSlug = activeChannel.label,
            channelId = activeChannel.id,
            myUserIdProvider = { currentUserId },
            tokenProvider = { force -> vm.supabaseRepo.getValidAuthToken(force) }
        )
    }
    DisposableEffect(roomSocket) {
        onDispose { roomSocket.close() }
    }

    val messages by roomSocket.messages.collectAsState()
    val pinnedMessages by roomSocket.pins.collectAsState()
    val reactions by roomSocket.reactions.collectAsState()
    val onlineUsers by roomSocket.onlineUsers.collectAsState()
    val typingUsers by roomSocket.typingUsers.collectAsState()
    val roomProfiles by roomSocket.profiles.collectAsState()
    val isLoading by roomSocket.isLoading.collectAsState()
    val isConnected by roomSocket.isConnected.collectAsState()
    var activePinIndex by remember(selectedChannelId) { mutableIntStateOf(0) }
    val isMeVerified = vm.cloudProfile?.isVerified == true ||
        (currentUserId != null && roomProfiles[currentUserId]?.isVerified == true)

    val rows = remember(messages) { buildRows(messages) }
    var senderProfiles by remember { mutableStateOf<Map<String, CloudProfile>>(vm.cachedProfiles) }
    val hydratedAvatarUids = remember { mutableSetOf<String>() }
    LaunchedEffect(roomProfiles) {
        if (roomProfiles.isNotEmpty()) {
            roomProfiles.values.forEach { vm.cacheProfile(it) }
            senderProfiles = senderProfiles + roomProfiles
        }
    }
    LaunchedEffect(messages, selectedChannelId) {
        val missing = messages.mapNotNull { it.userId?.takeIf { id -> id.isNotBlank() } }
            .distinct()
            .filter { uid ->
                val cur = senderProfiles[uid] ?: vm.cachedProfiles[uid]
                (cur?.avatarUrl.isNullOrBlank()) && hydratedAvatarUids.add(uid)
            }
        if (missing.isNotEmpty()) {
            val fetched = vm.supabaseRepo.getProfilesByIds(missing)
            if (fetched.isNotEmpty()) {
                fetched.values.forEach { vm.cacheProfile(it) }
                senderProfiles = senderProfiles + fetched
            }
        }
    }

    var inputText by remember { mutableStateOf("") }
    var inputFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    LaunchedEffect(inputText) {
        if (inputFieldValue.text != inputText) {
            inputFieldValue = TextFieldValue(
                text = inputText,
                selection = TextRange(inputText.length),
            )
        }
    }
    var isSending by remember { mutableStateOf(false) }

    // Replies, reactions, long-press menu
    var menuMsg by remember { mutableStateOf<CommunityMessage?>(null) }
    var replyTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var flashId by remember { mutableStateOf<String?>(null) }

    fun nameOf(m: CommunityMessage): String =
        m.userId?.takeIf { it.isNotBlank() }?.let { senderProfiles[it] ?: vm.cachedProfiles[it] }?.displayName?.ifBlank { null }
            ?: splitAuthor(m.username).first

    fun isMineMsg(m: CommunityMessage): Boolean {
        val (n, h) = splitAuthor(m.username)
        val clean = (h ?: n).removePrefix("@").trim()
        val myHandle = userProfile.username.removePrefix("@").trim()
        val myName = userProfile.displayName.trim()
        return (!currentUserId.isNullOrBlank() && m.userId == currentUserId) ||
                (myHandle.isNotBlank() && clean.equals(myHandle, ignoreCase = true)) ||
                (myName.isNotBlank() && n.equals(myName, ignoreCase = true))
    }

    // Tagged anime for the current draft
    var taggedAnime by remember { mutableStateOf<Anime?>(null) }
    var showTagSheet by remember { mutableStateOf(false) }

    // GIF Attachment for Community
    var selectedGifItem by remember { mutableStateOf<GifItem?>(null) }
    var showGifPicker by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showChannelSheet by remember { mutableStateOf(false) }

    // Room pulse bottom sheet
    var showPulseSheet by remember { mutableStateOf(false) }
    var fireworkTriggerCount by remember { mutableIntStateOf(0) }

    // Hall of Hunters ranking leaderboard sheet
    var showLeaderboardSheet by remember { mutableStateOf(false) }

    // Edit message dialog / sheet
    var editingMessage by remember { mutableStateOf<CommunityMessage?>(null) }
    var editTextValue by remember { mutableStateOf("") }
    var isSavingEdit by remember { mutableStateOf(false) }

    // Liked post IDs in memory
    val likedMsgIds = remember { mutableStateMapOf<String, Boolean>() }

    // Spoilers revealed set (messageId:index)
    val revealedSpoilers = remember { mutableStateMapOf<String, Boolean>() }

    val listState = rememberLazyListState()

    // Fetch author live profiles (only missing, reuse cached)
    LaunchedEffect(messages) {
        if (messages.isEmpty()) return@LaunchedEffect
        // First sync any new profiles that might be in vm.cachedProfiles
        if (vm.cachedProfiles.isNotEmpty()) {
            val toAdd = vm.cachedProfiles.filterKeys { !senderProfiles.containsKey(it) }
            if (toAdd.isNotEmpty()) {
                senderProfiles = senderProfiles + toAdd
            }
        }

        val userIds = messages.mapNotNull { it.userId }.filter { it.isNotBlank() && !senderProfiles.containsKey(it) && !vm.cachedProfiles.containsKey(it) }
        val handles = messages.mapNotNull {
            val u = it.username
            val match = Regex("""\(@([^)]+)\)""").find(u)
            val h = if (match != null) match.groupValues[1].trim()
            else if (u.startsWith("@")) u.removePrefix("@").trim()
            else null
            h?.takeIf { hh -> !senderProfiles.containsKey(hh.lowercase()) && !vm.cachedProfiles.containsKey(hh.lowercase()) }
        }.filter { it.isNotBlank() }

        if (userIds.isEmpty() && handles.isEmpty()) return@LaunchedEffect

        withContext(Dispatchers.IO) {
            try {
                val byIds = if (userIds.isNotEmpty()) vm.supabaseRepo.getProfilesByIds(userIds) else emptyMap()
                val byUsernames = if (handles.isNotEmpty()) vm.supabaseRepo.getProfilesByUsernames(handles) else emptyMap()
                val combined = byIds + byUsernames
                if (combined.isNotEmpty()) {
                    combined.values.forEach { vm.cacheProfile(it) }
                    withContext(Dispatchers.Main) {
                        senderProfiles = senderProfiles + combined
                    }
                }
            } catch (_: Exception) {}
        }
    }

    // Scroll to bottom on initial channel load or new messages when already near bottom
    var initialScrolledForChannel by remember(selectedChannelId) { mutableStateOf(false) }
    LaunchedEffect(rows.size, selectedChannelId, senderProfiles.size) {
        if (rows.isNotEmpty() && (!initialScrolledForChannel || !listState.canScrollForward)) {
            delay(50)
            listState.scrollToItem(rows.size - 1, scrollOffset = 10_000)
            initialScrolledForChannel = true
        }
    }

    // Like message action -> ❤️ reaction over WebSocket
    fun onLikePost(msg: CommunityMessage) {
        if (likedMsgIds[msg.id] == true) return
        val token = vm.supabaseRepo.getAuthToken()
        if (token.isNullOrBlank()) {
            Toast.makeText(context, "Log in to react", Toast.LENGTH_SHORT).show()
            return
        }
        likedMsgIds[msg.id] = true
        roomSocket.toggleReaction(msg.id, "❤️")
    }

    // Send message action via Cloudflare WebSocket
    fun sendMessage() {
        val rawContent = inputText.trim()
        if (rawContent.isBlank() && selectedGifItem == null) return
        if (isSending) return
        val token = vm.supabaseRepo.getAuthToken()
        if (token.isNullOrBlank()) {
            Toast.makeText(context, "Could not send message. Please log in.", Toast.LENGTH_SHORT).show()
            return
        }
        isSending = true

        val content = if (selectedGifItem != null) {
            val g = selectedGifItem!!
            val enc = "[GIF|${g.url}|${g.title}] $rawContent".trim()
            selectedGifItem = null
            enc
        } else {
            rawContent
        }

        val currentTag = taggedAnime
        val currentReply = replyTarget
        val ok = roomSocket.sendMessage(
            text = content,
            replyTo = currentReply?.id,
            replyUser = currentReply?.let { nameOf(it) },
            replyText = currentReply?.let { cmPreview(it.content) },
            animeId = currentTag?.id?.toString(),
            animeTitle = currentTag?.title,
            animeImage = currentTag?.cover
        )
        isSending = false
        if (!ok) {
            Toast.makeText(context, "Reconnecting to chat… try again in a second", Toast.LENGTH_SHORT).show()
            return
        }
        if (content.contains(Regex("""happy\s+new\s+year|happy\s+202[67]""", RegexOption.IGNORE_CASE))) {
            fireworkTriggerCount++
        }
        inputText = ""
        taggedAnime = null
        replyTarget = null
    }

    // Delete post action via WebSocket
    fun deletePost(msg: CommunityMessage) {
        if (!roomSocket.deleteMessage(msg.id)) {
            Toast.makeText(context, "Could not delete message", Toast.LENGTH_SHORT).show()
        }
    }

    // Save edited post via WebSocket
    fun saveEdit(msg: CommunityMessage, newContent: String) {
        val trimmed = newContent.trim()
        if (trimmed.isBlank() || isSavingEdit) return
        isSavingEdit = true
        val ok = roomSocket.editMessage(msg.id, trimmed)
        isSavingEdit = false
        if (ok) {
            editingMessage = null
        } else {
            Toast.makeText(context, "Could not save edit", Toast.LENGTH_SHORT).show()
        }
    }

    // Toggle an emoji reaction via WebSocket
    fun onReact(msg: CommunityMessage, emoji: String) {
        if (msg.isPending) return
        val token = vm.supabaseRepo.getAuthToken()
        if (token.isNullOrBlank()) {
            Toast.makeText(context, "Log in to react", Toast.LENGTH_SHORT).show()
            return
        }
        roomSocket.toggleReaction(msg.id, emoji)
    }

    fun jumpTo(id: String) {
        val idx = rows.indexOfFirst { it is ChatRowItem.Message && it.msg.id == id }
        if (idx < 0) return
        scope.launch {
            listState.animateScrollToItem(idx)
            flashId = id
            delay(1400)
            if (flashId == id) flashId = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Top Bar: Clean, minimal group chat header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = { showChannelSheet = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Menu,
                        contentDescription = "Switch Channel",
                        tint = textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                Column(
                    modifier = Modifier
                        .mochyPress { showChannelSheet = true }
                        .clip(RoundedCornerShape(8.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Community",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isConnected) Color(0xFF22C55E) else Color(0xFFF59E0B))
                        )
                        Text(
                            text = "#${activeChannel.label}",
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = textMuted
                        )
                    }
                }

                // Online Users Avatar Stack in header empty space near channel tag
                if (onlineUsers.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .mochyPress { showPulseSheet = true }
                            .clip(RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(modifier = Modifier.height(22.dp)) {
                            onlineUsers.take(4).forEachIndexed { idx, onlineUser ->
                                Box(
                                    modifier = Modifier
                                        .offset(x = (idx * 13).dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(pageBg)
                                        .border(1.5.dp, pageBg, CircleShape)
                                        .padding(1.dp)
                                ) {
                                    AsyncImage(
                                        model = onlineUser.avatarUrl?.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[idx % ANILIST_TMDB_AVATARS.size],
                                        contentDescription = onlineUser.displayName ?: onlineUser.username ?: "User",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                        val stackExtraWidth = ((onlineUsers.take(4).size - 1).coerceAtLeast(0) * 13).dp
                        Spacer(Modifier.width(stackExtraWidth))
                        Text(
                            text = "${onlineUsers.size}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF22C55E)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // Room Pulse / Active Chatters Button - Clean Transparent Icon
                IconButton(
                    onClick = { showPulseSheet = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Groups,
                        contentDescription = "Room Pulse",
                        tint = textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Telegram-style multi-pin banner
            if (pinnedMessages.isNotEmpty()) {
                val safeIdx = activePinIndex % pinnedMessages.size
                val activePin = pinnedMessages[safeIdx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.04f))
                        .clickable {
                            jumpTo(activePin.id)
                            if (pinnedMessages.size > 1) {
                                activePinIndex = (activePinIndex + 1) % pinnedMessages.size
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.width(3.dp).height(26.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        pinnedMessages.take(4).forEachIndexed { i, _ ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (i == safeIdx) CM_CRIMSON_EDGE else textMuted.copy(alpha = 0.3f))
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = CM_CRIMSON_EDGE,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pinned Message" + (if (pinnedMessages.size > 1) " · ${safeIdx + 1}/${pinnedMessages.size}" else "") + " · ${activePin.author}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CM_CRIMSON_EDGE,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cmPreview(activePin.text).ifBlank { activePin.text },
                            fontSize = 12.sp,
                            color = textPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isMeVerified) {
                        IconButton(
                            onClick = { roomSocket.pinMessage(activePin.id, false) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Unpin",
                                tint = textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Message Stream
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isLoading && messages.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CM_CRIMSON, strokeWidth = 2.dp)
                    }
                } else if (messages.isEmpty()) {
                    // Empty state matching web lounge
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(CM_CRIMSON.copy(alpha = 0.14f))
                                .border(1.dp, CM_CRIMSON.copy(alpha = 0.28f), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = activeChannel.icon,
                                contentDescription = null,
                                tint = CM_CRIMSON,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "#${activeChannel.label} is waiting for you",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Start the conversation. Tap a starter below or write your own.",
                            fontSize = 12.sp,
                            color = textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        activeChannel.starters.forEach { starter ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardElevated)
                                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                    .clickable { inputText = starter }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = starter,
                                    fontSize = 12.5.sp,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(rows, key = {
                            when (it) {
                                is ChatRowItem.DayHeader -> it.key
                                is ChatRowItem.Message -> it.key
                            }
                        }) { item ->
                            when (item) {
                                is ChatRowItem.DayHeader -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = borderColor, thickness = 0.8.dp)
                                        Text(
                                            text = item.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textMuted,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        HorizontalDivider(modifier = Modifier.weight(1f), color = borderColor, thickness = 0.8.dp)
                                    }
                                }

                                is ChatRowItem.Message -> {
                                    val msg = item.msg
                                    val (authorName, authorHandle) = remember(msg.username) {
                                        splitAuthor(msg.username)
                                    }
                                    val cleanHandle = (authorHandle ?: authorName).removePrefix("@").trim()

                                    val myHandle = userProfile.username.removePrefix("@").trim()
                                    val myName = userProfile.displayName.trim()
                                    val isMe = (!currentUserId.isNullOrBlank() && msg.userId == currentUserId) ||
                                            (myHandle.isNotBlank() && cleanHandle.equals(myHandle, ignoreCase = true)) ||
                                            (myName.isNotBlank() && authorName.equals(myName, ignoreCase = true))
                                    val mentionsMe = remember(msg.content, myHandle, myName) {
                                        val lower = msg.content.lowercase()
                                        (myHandle.isNotBlank() && Regex("""@${Regex.escape(myHandle.lowercase())}\b""").containsMatchIn(lower)) ||
                                            (myName.isNotBlank() && Regex("""@${Regex.escape(myName.lowercase())}\b""").containsMatchIn(lower))
                                    }

                                    val senderProfile = if (isMe) {
                                        null
                                    } else {
                                        msg.userId?.takeIf { it.isNotBlank() }?.let { senderProfiles[it] ?: vm.cachedProfiles[it] }
                                            ?: senderProfiles[cleanHandle.lowercase()]
                                            ?: vm.cachedProfiles[cleanHandle.lowercase()]
                                    }

                                    val isZenka = cleanHandle.equals("zenka", true) ||
                                        authorName.equals("Zenka", true) ||
                                        msg.userId == "zenka-ai"
                                    val liveAvatar = when {
                                        isZenka -> "https://zenkai.cfd/zenka-avatar.jpg"
                                        isMe -> userProfile.avatarUrl.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[0]
                                        else -> senderProfile?.avatarUrl?.takeIf { it.isNotBlank() }
                                            ?: msg.avatarUrl?.takeIf { it.isNotBlank() && it != "null" }
                                            ?: ANILIST_TMDB_AVATARS[0]
                                    }

                                    val liveFrame = if (isMe) {
                                        userProfile.avatarDecorationId ?: userProfile.avatarFrameId
                                    } else {
                                        senderProfile?.frame ?: senderProfile?.avatarFrame ?: senderProfile?.avatarDecoration ?: msg.frame?.takeIf { it != "null" }
                                    }

                                    val liveTextEffect = if (isMe) {
                                        userProfile.textEffectId
                                    } else {
                                        senderProfile?.equippedTextEffect ?: senderProfile?.textEffect
                                    }

                                    val liveFontStyle = if (isMe) {
                                        userProfile.equippedFontStyle
                                    } else {
                                        senderProfile?.equippedFontStyle
                                    }

                                    val liveNameColor = if (isMe) {
                                        userProfile.nameColor
                                    } else {
                                        senderProfile?.nameColor
                                    }

                                    val liveTag = if (isMe) {
                                        userProfile.customTag?.takeIf { it.isNotBlank() && it != "null" && it != "none" }
                                            ?: userProfile.equippedTitle?.takeIf { it.isNotBlank() && it != "null" && it != "Otaku" }
                                            ?: userProfile.otakuRank?.takeIf { it.isNotBlank() && it != "Novice" }
                                    } else {
                                        senderProfile?.customTag?.takeIf { it.isNotBlank() && it != "null" && it != "none" }
                                            ?: senderProfile?.equippedTitle?.takeIf { it.isNotBlank() && it != "null" && it != "Otaku" }
                                            ?: senderProfile?.otakuRank?.takeIf { it.isNotBlank() && it != "Novice" }
                                    }
                                    val liveLevel = if (isMe) userProfile.level else (senderProfile?.level ?: 1)

                                    val displayAuthorName = if (isMe) {
                                        userProfile.displayName.ifBlank { "You" }
                                    } else {
                                        senderProfile?.displayName?.ifBlank { null } ?: authorName
                                    }

                                    val displayHandle = if (isMe) {
                                        userProfile.username.removePrefix("@").ifBlank { "otaku" }
                                    } else {
                                        senderProfile?.username?.removePrefix("@") ?: cleanHandle
                                    }

                                    val bubbleShape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (!isMe && item.last) 4.dp else 18.dp,
                                        bottomEnd = if (isMe && item.last) 4.dp else 18.dp
                                    )

                                    val isVerifiedSender = senderProfile?.isVerified == true ||
                                        (isMe && vm.cloudProfile?.isVerified == true)
                                    val resolvedLiveFrame = com.nyyrox.aniverse.ui.components.decorations.resolveAvatarOverlayUrl(liveFrame)
                                    val flashBg by animateColorAsState(
                                        if (flashId == msg.id) CM_CRIMSON.copy(alpha = 0.14f) else Color.Transparent,
                                        tween(300),
                                        label = "flash"
                                    )

                                    val swipeOffset = remember(msg.id) { androidx.compose.animation.core.Animatable(0f) }
                                    var triggeredReply by remember(msg.id) { mutableStateOf(false) }

                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        val swipeProgress = (swipeOffset.value / 95f).coerceIn(0f, 1f)
                                        if (swipeOffset.value > 2f) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(start = 8.dp)
                                                    .size(28.dp)
                                                    .graphicsLayer {
                                                        alpha = swipeProgress
                                                        val s = 0.65f + 0.4f * swipeProgress
                                                        scaleX = s
                                                        scaleY = s
                                                    }
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (triggeredReply) CM_CRIMSON.copy(alpha = 0.22f)
                                                        else Color.White.copy(alpha = 0.08f)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                                    contentDescription = "Reply",
                                                    tint = if (triggeredReply) CM_CRIMSON_EDGE else textMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset { androidx.compose.ui.unit.IntOffset(kotlin.math.round(swipeOffset.value).toInt(), 0) }
                                            .pointerInput(msg.id, msg.isPending) {
                                                if (msg.isPending) return@pointerInput
                                                detectHorizontalDragGestures(
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        if (dragAmount > 0f || swipeOffset.value > 0f) {
                                                            change.consume()
                                                            val damped = dragAmount * (1f - (swipeOffset.value / 190f).coerceIn(0f, 0.7f))
                                                            val next = (swipeOffset.value + damped).coerceIn(0f, 150f)
                                                            scope.launch { swipeOffset.snapTo(next) }
                                                            if (next >= 95f && !triggeredReply) {
                                                                triggeredReply = true
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (triggeredReply || swipeOffset.value >= 95f) {
                                                            replyTarget = msg
                                                        }
                                                        triggeredReply = false
                                                        scope.launch {
                                                            swipeOffset.animateTo(
                                                                0f,
                                                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                                            )
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        triggeredReply = false
                                                        scope.launch {
                                                            swipeOffset.animateTo(
                                                                0f,
                                                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(flashBg)
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = {
                                                    if (!msg.isPending) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        menuMsg = msg
                                                    }
                                                },
                                                onDoubleClick = { onLikePost(msg) }
                                            )
                                            .alpha(if (msg.isPending) 0.55f else 1.0f)
                                            .padding(horizontal = 4.dp, vertical = if (item.first) 6.dp else 2.dp),
                                        horizontalArrangement = Arrangement.Start,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (item.first) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clickable { onOpenUserProfile?.invoke(displayHandle) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                SubcomposeAsyncImage(
                                                    model = liveAvatar,
                                                    contentDescription = displayAuthorName,
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                                if (resolvedLiveFrame != null) {
                                                    ApngDecorationImage(
                                                        url = resolvedLiveFrame,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(38.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.width(38.dp))
                                        }
                                        Spacer(Modifier.width(10.dp))

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            // Sender Header on the PFP line (only on first message of cluster)
                                            if (item.first) {
                                                Row(
                                                    modifier = Modifier.padding(bottom = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    TextEffectRenderer(
                                                        text = displayAuthorName,
                                                        effectId = liveTextEffect,
                                                        fontId = liveFontStyle,
                                                        colorId = liveNameColor,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.clickable {
                                                            onOpenUserProfile?.invoke(displayHandle)
                                                        }
                                                    )
                                                    if (isVerifiedSender) {
                                                        com.nyyrox.aniverse.ui.components.AnimatedVerifiedBadge(size = 15.dp)
                                                    }
                                                    if (liveLevel > 0) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(100))
                                                                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                                                                .border(
                                                                    BorderStroke(0.6.dp, if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)),
                                                                    RoundedCornerShape(100)
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "Lv $liveLevel",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Monospace,
                                                                color = if (isDark) Color.White.copy(alpha = 0.82f) else textSecondary
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = formatTime(msg.createdAt),
                                                        fontSize = 10.sp,
                                                        color = textMuted.copy(alpha = 0.75f)
                                                    )
                                                    if (msg.edited) {
                                                        Text(
                                                            text = "edited",
                                                            fontSize = 9.sp,
                                                            fontStyle = FontStyle.Italic,
                                                            color = textMuted.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
                                            }

                                            // Clean flat message body (no bubble)
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.Start
                                            ) {

                                            val segs = remember(msg.content) { parseCm(msg.content) }
                                            val msgTextColor = if (isDark) Color(0xFFF3F4F6) else Color(0xFF0F172A)

                                            // Clean Flat Message Body (double-tap to like, long-press for menu)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(
                                                        if (mentionsMe) {
                                                            Modifier
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(CM_CRIMSON.copy(alpha = 0.12f))
                                                                .border(1.dp, CM_CRIMSON.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                        } else Modifier
                                                    )
                                            ) {
                                                // Reply quote
                                                if (msg.replyTo != null) {
                                                    val target = messages.firstOrNull { it.id == msg.replyTo }
                                                    CmReplyQuote(
                                                        name = if (target != null) nameOf(target) else msg.replyName ?: "Message",
                                                        text = if (target != null) cmPreview(target.content) else msg.replyText ?: "Original message",
                                                        accent = CM_CRIMSON,
                                                        isMe = false,
                                                        onClick = if (target != null) ({ jumpTo(target.id) }) else null
                                                    )
                                                }

                                                // Attached Show Card (ONLY when real anime title is present)
                                                val attachedShow = msg.animeTitle?.takeIf {
                                                    it.isNotBlank() && !it.equals("null", ignoreCase = true) && !it.equals("undefined", ignoreCase = true)
                                                }
                                                if (attachedShow != null) {
                                                    val cardBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
                                                    val cardTextColor = if (isDark) Color.White else Color(0xFF0F172A)
                                                    val cardSubColor = if (isDark) Color.White.copy(alpha = 0.70f) else Color(0xFF475569)
                                                    val cardWatchColor = CM_CRIMSON
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(bottom = 6.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(cardBg)
                                                            .clickable {
                                                                msg.animeId?.toIntOrNull()?.let { id ->
                                                                    onAnimeClick?.invoke(id)
                                                                }
                                                            }
                                                            .padding(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val showImg = msg.animeImage?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                                                        if (showImg != null) {
                                                            AsyncImage(
                                                                model = showImg,
                                                                contentDescription = attachedShow,
                                                                modifier = Modifier
                                                                    .size(width = 30.dp, height = 42.dp)
                                                                    .clip(RoundedCornerShape(4.dp)),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                        }
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = if (msg.category == "Recommendations") "Recommended" else "Talking about",
                                                                fontSize = 9.5.sp,
                                                                color = cardSubColor
                                                            )
                                                            Text(
                                                                text = attachedShow,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = cardTextColor,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = cardWatchColor,
                                                                    modifier = Modifier.size(10.dp)
                                                                )
                                                                Text(
                                                                    text = "Watch on Zenkai",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = cardWatchColor
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // Text (spoilers), inline animated emojis, GIFs, photos, videos and links
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    val hasInlineEmoji = segs.any { it is CmSeg.Emoji } &&
                                                        segs.none { it is CmSeg.Text && it.v.contains("||") }
                                                    if (hasInlineEmoji && segs.none { it is CmSeg.Media || it is CmSeg.Link || it is CmSeg.ZenkaCard || it is CmSeg.ZenkaVideo || it is CmSeg.ZenkaVs }) {
                                                        val inlineMap = mutableMapOf<String, androidx.compose.foundation.text.InlineTextContent>()
                                                        val annotated = androidx.compose.ui.text.buildAnnotatedString {
                                                            segs.forEachIndexed { idx, seg ->
                                                                when (seg) {
                                                                    is CmSeg.Text -> append(seg.v)
                                                                    is CmSeg.Emoji -> {
                                                                        val idKey = "em_$idx"
                                                                        appendInlineContent(idKey, ":${seg.name}:")
                                                                        inlineMap[idKey] = androidx.compose.foundation.text.InlineTextContent(
                                                                            androidx.compose.ui.text.Placeholder(
                                                                                width = 21.sp,
                                                                                height = 21.sp,
                                                                                placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center
                                                                            )
                                                                        ) {
                                                                            val req = remember(seg.url) {
                                                                                coil3.request.ImageRequest.Builder(context)
                                                                                    .data(seg.url)
                                                                                    .memoryCacheKey(seg.url)
                                                                                    .diskCacheKey(seg.url)
                                                                                    .build()
                                                                            }
                                                                            AsyncImage(
                                                                                model = req,
                                                                                contentDescription = seg.name,
                                                                                modifier = Modifier.fillMaxSize(),
                                                                                contentScale = ContentScale.Fit
                                                                            )
                                                                        }
                                                                    }
                                                                    else -> {}
                                                                }
                                                            }
                                                        }
                                                        Text(
                                                            text = annotated,
                                                            inlineContent = inlineMap,
                                                            color = msgTextColor,
                                                            fontSize = 14.sp,
                                                            lineHeight = 21.sp
                                                        )
                                                    } else {
                                                        segs.forEachIndexed { i, seg ->
                                                            when (seg) {
                                                                is CmSeg.Text -> CommunityMessageRichText(
                                                                    content = seg.v.trim(),
                                                                    msgId = "${msg.id}-$i",
                                                                    isMe = isMe,
                                                                    revealedSpoilers = revealedSpoilers,
                                                                    textColor = msgTextColor,
                                                                    onMentionClick = { handle -> onOpenUserProfile?.invoke(handle) },
                                                                    onNewYearClick = { fireworkTriggerCount++ }
                                                                )
                                                                is CmSeg.Media -> CmMediaBlock(seg)
                                                                is CmSeg.Emoji -> {
                                                                    val req = remember(seg.url) {
                                                                        coil3.request.ImageRequest.Builder(context)
                                                                            .data(seg.url)
                                                                            .memoryCacheKey(seg.url)
                                                                            .diskCacheKey(seg.url)
                                                                            .build()
                                                                    }
                                                                    AsyncImage(
                                                                        model = req,
                                                                        contentDescription = seg.name,
                                                                        modifier = Modifier.size(22.dp),
                                                                        contentScale = ContentScale.Fit
                                                                    )
                                                                }
                                                                is CmSeg.Link -> {
                                                                    Text(
                                                                        text = seg.url,
                                                                        fontSize = 12.5.sp,
                                                                        color = if (isMe) Color(0xFFFDE8EA) else Color(0xFFF87171),
                                                                        textDecoration = TextDecoration.Underline,
                                                                        modifier = Modifier.clickable {
                                                                            cmOpenUrl(context, seg.url)
                                                                        }
                                                                    )
                                                                    CommunitySocialMediaCard(url = seg.url)
                                                                }
                                                                is CmSeg.ZenkaCard -> {
                                                                    var showFull by remember(seg.imageUrl) { mutableStateOf(false) }
                                                                    var cardImgUrl by remember(seg.imageUrl) { mutableStateOf(cmSafeImageUrl(seg.imageUrl)) }
                                                                    var cardFailed by remember(seg.imageUrl) { mutableStateOf(false) }
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .clip(RoundedCornerShape(16.dp))
                                                                            .background(Color(0xFF141418))
                                                                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                                                            .clickable(enabled = !cardFailed) { showFull = true }
                                                                    ) {
                                                                        Column {
                                                                            Box(Modifier.fillMaxWidth().height(186.dp).background(Color(0xFF1C1C22))) {
                                                                                if (!cardFailed) {
                                                                                    AsyncImage(
                                                                                        model = cardImgUrl,
                                                                                        contentDescription = seg.title,
                                                                                        contentScale = ContentScale.Crop,
                                                                                        onError = {
                                                                                            if (cardImgUrl.contains("i.pinimg.com/736x/", ignoreCase = true)) {
                                                                                                cardImgUrl = cardImgUrl.replace("/736x/", "/564x/", ignoreCase = true)
                                                                                            } else {
                                                                                                cardFailed = true
                                                                                            }
                                                                                        },
                                                                                        modifier = Modifier.fillMaxSize()
                                                                                    )
                                                                                } else {
                                                                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                                                        Text("Image unavailable", color = Color.White.copy(alpha = 0.5f), fontSize = 11.5.sp)
                                                                                    }
                                                                                }
                                                                                Box(
                                                                                    Modifier
                                                                                        .fillMaxWidth()
                                                                                        .height(54.dp)
                                                                                        .align(Alignment.BottomCenter)
                                                                                        .background(
                                                                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                                                                            )
                                                                                        )
                                                                                )
                                                                                if (seg.subtitle.isNotBlank()) {
                                                                                    Text(
                                                                                        text = seg.subtitle,
                                                                                        color = Color.White.copy(alpha = 0.9f),
                                                                                        fontSize = 10.sp,
                                                                                        fontWeight = FontWeight.SemiBold,
                                                                                        modifier = Modifier
                                                                                            .align(Alignment.TopStart)
                                                                                            .padding(9.dp)
                                                                                            .clip(RoundedCornerShape(8.dp))
                                                                                            .background(Color.Black.copy(alpha = 0.55f))
                                                                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                                                                    )
                                                                                }
                                                                            }
                                                                            Row(
                                                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                                            ) {
                                                                                Text(
                                                                                    text = seg.title,
                                                                                    color = Color.White,
                                                                                    fontSize = 12.5.sp,
                                                                                    fontWeight = FontWeight.SemiBold,
                                                                                    maxLines = 1,
                                                                                    overflow = TextOverflow.Ellipsis,
                                                                                    modifier = Modifier.weight(1f)
                                                                                )
                                                                                Text(
                                                                                    text = "View",
                                                                                    color = Color.White.copy(alpha = 0.65f),
                                                                                    fontSize = 11.sp,
                                                                                    fontWeight = FontWeight.Medium,
                                                                                    modifier = Modifier.padding(start = 8.dp)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                    if (showFull) {
                                                                        androidx.compose.ui.window.Dialog(
                                                                            onDismissRequest = { showFull = false },
                                                                            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                                                                        ) {
                                                                            Box(Modifier.fillMaxSize().background(Color.Black)) {
                                                                                AsyncImage(
                                                                                    model = cardImgUrl,
                                                                                    contentDescription = seg.title,
                                                                                    contentScale = ContentScale.Fit,
                                                                                    modifier = Modifier.fillMaxSize()
                                                                                )
                                                                                IconButton(
                                                                                    onClick = { showFull = false },
                                                                                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                                                                                ) {
                                                                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                is CmSeg.ZenkaVideo -> {
                                                                    var playVid by remember(seg.videoId) { mutableStateOf(false) }
                                                                    val isIg = seg.videoId.startsWith("ig_")
                                                                    val previewObj = remember(seg) {
                                                                        com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.SocialLinkPreview(
                                                                            platform = if (isIg) "Instagram" else seg.source,
                                                                            url = seg.url,
                                                                            title = seg.title,
                                                                            imageUrl = seg.thumbUrl.takeIf { it.startsWith("http") },
                                                                            videoId = if (isIg) null else seg.videoId
                                                                        )
                                                                    }
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .height(160.dp)
                                                                            .clip(RoundedCornerShape(14.dp))
                                                                            .background(Color.Black.copy(alpha = 0.5f))
                                                                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                                                            .clickable {
                                                                                playVid = true
                                                                            }
                                                                    ) {
                                                                        if (seg.thumbUrl.startsWith("http")) {
                                                                            AsyncImage(
                                                                                model = seg.thumbUrl,
                                                                                contentDescription = seg.title,
                                                                                contentScale = ContentScale.Crop,
                                                                                modifier = Modifier.fillMaxSize()
                                                                            )
                                                                        }
                                                                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .align(Alignment.Center)
                                                                                .size(42.dp)
                                                                                .clip(CircleShape)
                                                                                .background(Color.Black.copy(alpha = 0.7f)),
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(22.dp))
                                                                        }
                                                                        if (seg.duration.isNotBlank()) {
                                                                            Text(
                                                                                text = seg.duration,
                                                                                color = Color.White,
                                                                                fontSize = 10.sp,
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
                                                                            text = "${seg.source} · ${seg.title}",
                                                                            color = Color.White,
                                                                            fontSize = 11.5.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            maxLines = 2,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                                                                        )
                                                                    }
                                                                    if (playVid) {
                                                                        CommunitySocialVideoDialog(preview = previewObj, onDismiss = { playVid = false })
                                                                    }
                                                                }
                                                                is CmSeg.ZenkaVs -> {
                                                                    Column(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .clip(RoundedCornerShape(16.dp))
                                                                            .background(Color(0xFF141418))
                                                                            .border(1.dp, CM_CRIMSON.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                                                                            .padding(12.dp),
                                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                                    ) {
                                                                        Row(
                                                                            Modifier.fillMaxWidth(),
                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                                if (seg.imgA.startsWith("http")) {
                                                                                    AsyncImage(
                                                                                        model = seg.imgA,
                                                                                        contentDescription = seg.nameA,
                                                                                        contentScale = ContentScale.Crop,
                                                                                        modifier = Modifier.size(34.dp).clip(CircleShape).border(1.dp, CM_CRIMSON.copy(alpha = 0.7f), CircleShape)
                                                                                    )
                                                                                }
                                                                                Text(seg.nameA, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                            }
                                                                            Text(
                                                                                "VS",
                                                                                color = CM_CRIMSON_EDGE,
                                                                                fontSize = 10.5.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                modifier = Modifier
                                                                                    .padding(horizontal = 6.dp)
                                                                                    .clip(RoundedCornerShape(6.dp))
                                                                                    .background(CM_CRIMSON.copy(alpha = 0.16f))
                                                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                                                            )
                                                                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                                                                                Text(seg.nameB, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                                                if (seg.imgB.startsWith("http")) {
                                                                                    AsyncImage(
                                                                                        model = seg.imgB,
                                                                                        contentDescription = seg.nameB,
                                                                                        contentScale = ContentScale.Crop,
                                                                                        modifier = Modifier.size(34.dp).clip(CircleShape).border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), CircleShape)
                                                                                    )
                                                                                }
                                                                            }
                                                                        }
                                                                        Row(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))) {
                                                                            Box(Modifier.weight(seg.winProbA.toFloat()).fillMaxHeight().background(CM_CRIMSON))
                                                                            Box(Modifier.weight((100 - seg.winProbA).coerceAtLeast(1).toFloat()).fillMaxHeight().background(Color(0xFF38BDF8)))
                                                                        }
                                                                        Text(
                                                                            "Edge: ${seg.winner} (${maxOf(seg.winProbA, 100 - seg.winProbA)}%)",
                                                                            color = Color(0xFFFCA5A5),
                                                                            fontSize = 11.5.sp,
                                                                            fontWeight = FontWeight.SemiBold
                                                                        )
                                                                        if (seg.summary.isNotBlank()) {
                                                                            Text(seg.summary, color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, lineHeight = 17.sp)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                        // Like + emoji reactions (only shown when liked or reacted; double-tap to like!)
                                        val rlist = (reactions[msg.id] ?: emptyList()).sortedWith(
                                            compareByDescending<CmReaction> { it.count }.thenBy { r -> CM_REACTIONS.indexOfFirst { it.e == r.emoji } }
                                        )
                                        if (msg.likes > 0 || msg.isLikedByMe || rlist.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp, bottom = 2.dp),
                                                horizontalArrangement = Arrangement.Start,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (msg.likes > 0 || msg.isLikedByMe) {
                                                        CmPill(selected = msg.isLikedByMe, tint = CM_CRIMSON, border = borderColor, onClick = { onLikePost(msg) }) {
                                                            Icon(
                                                                imageVector = if (msg.isLikedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                                contentDescription = "Like",
                                                                tint = if (msg.isLikedByMe) CM_CRIMSON_EDGE else textMuted,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                            if (msg.likes > 0) {
                                                                Text(
                                                                    text = "${msg.likes}",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (msg.isLikedByMe) CM_CRIMSON_EDGE else textMuted
                                                                )
                                                            }
                                                        }
                                                    }
                                                    rlist.forEach { r ->
                                                        CmPill(selected = r.mine, tint = CM_CRIMSON, border = borderColor, onClick = { onReact(msg, r.emoji) }) {
                                                            CmEmojiIcon(r.emoji, 14.dp)
                                                            Text(
                                                                text = "${r.count}",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (r.mine) textPrimary else textMuted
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
                        }
                    }
                }

                // Floating Scroll to Bottom Button
                val showScrollBottom by remember {
                    derivedStateOf { listState.canScrollForward }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollBottom,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(cardElevated)
                            .border(1.dp, borderColor, CircleShape)
                            .clickable {
                                scope.launch {
                                    if (rows.isNotEmpty()) {
                                        listState.animateScrollToItem(rows.size - 1, scrollOffset = 10_000)
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.ArrowDownward,
                                contentDescription = null,
                                tint = CM_CRIMSON,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Latest",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            // Bottom Composer Dock - Seamless same-color pill composer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pageBg)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    val previewSurface = pageBg
                    val previewBorder = borderColor.copy(alpha = 0.45f)

                    // Replying-to bar
                    replyTarget?.let { rt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(previewSurface)
                                .border(0.8.dp, previewBorder, RoundedCornerShape(14.dp))
                                .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = CM_CRIMSON, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Replying to ${nameOf(rt)}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(cmPreview(rt.content), fontSize = 11.sp, color = textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel reply", tint = textMuted, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    // Attached Tagged Show Preview
                    if (taggedAnime != null) {
                        val show = taggedAnime!!
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(previewSurface)
                                .border(0.8.dp, previewBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AsyncImage(
                                    model = show.cover,
                                    contentDescription = show.title,
                                    modifier = Modifier
                                        .size(width = 22.dp, height = 30.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Column {
                                    Text(
                                        text = if (selectedChannelId == "Recommendations") "Recommending" else "Talking about",
                                        fontSize = 9.sp,
                                        color = CM_CRIMSON_EDGE
                                    )
                                    Text(
                                        text = show.title,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { taggedAnime = null },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove tag", tint = textMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    // Attached GIF Preview
                    if (selectedGifItem != null) {
                        val gif = selectedGifItem!!
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(previewSurface)
                                .border(0.8.dp, previewBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AsyncImage(
                                    model = gif.previewUrl,
                                    contentDescription = gif.title,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "GIF: ${gif.title.ifBlank { "Anime GIF" }}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { selectedGifItem = null },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove GIF", tint = textMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    if (typingUsers.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val shown = typingUsers.take(3)
                            Box(modifier = Modifier.height(20.dp)) {
                                shown.forEachIndexed { idx, typer ->
                                    Box(
                                        modifier = Modifier
                                            .offset(x = (idx * 12).dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(pageBg)
                                            .border(1.5.dp, pageBg, CircleShape)
                                            .padding(1.dp)
                                    ) {
                                        AsyncImage(
                                            model = typer.avatarUrl?.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[idx % ANILIST_TMDB_AVATARS.size],
                                            contentDescription = typer.displayName,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(((shown.size - 1).coerceAtLeast(0) * 12).dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "•••",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted
                                )
                            }
                            Text(
                                text = if (typingUsers.size <= 3) {
                                    "${typingUsers.joinToString(", ") { it.displayName }} ${if (typingUsers.size == 1) "is" else "are"} typing…"
                                } else {
                                    "Several people are typing…"
                                },
                                fontSize = 11.5.sp,
                                color = textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val canSend = (inputText.isNotBlank() || selectedGifItem != null) && !isSending
                    val composerBg = pageBg
                    val composerBorder by animateColorAsState(
                        targetValue = if (canSend) CM_CRIMSON.copy(alpha = 0.65f) else borderColor.copy(alpha = 0.40f),
                        animationSpec = tween(180),
                        label = "cmComposerBorder"
                    )
                    val sendSrc = remember { MutableInteractionSource() }
                    val sendPressed by sendSrc.collectIsPressedAsState()
                    val sendScale by animateFloatAsState(
                        targetValue = if (sendPressed) 0.90f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "cmSendScale"
                    )

                    com.nyyrox.aniverse.ui.components.MentionSuggestBar(
                        inputText = inputText,
                        onApply = { updated ->
                            inputText = updated.take(MAX_MSG_LEN)
                            if (inputText.isNotBlank()) roomSocket.onTyping() else roomSocket.stopTyping()
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(25.dp))
                            .background(composerBg)
                            .border(1.dp, composerBorder, RoundedCornerShape(25.dp))
                            .padding(start = 6.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (taggedAnime != null) CM_CRIMSON.copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .clickable { showTagSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = "Tag a show",
                                tint = if (taggedAnime != null) CM_CRIMSON_EDGE else textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp, end = 2.dp)
                                .mochyPress { showGifPicker = true }
                                .clip(CircleShape)
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "GIF",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selectedGifItem != null) CM_CRIMSON_EDGE else textMuted
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { showEmojiPicker = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mood,
                                contentDescription = "Online Emojis",
                                tint = textMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = "Message #${activeChannel.label}…",
                                    color = textMuted,
                                    fontSize = 14.sp
                                )
                            }
                            BasicTextField(
                                value = inputFieldValue,
                                onValueChange = { next ->
                                    if (next.text.length <= MAX_MSG_LEN) {
                                        inputFieldValue = next
                                        inputText = next.text
                                        if (next.text.isNotBlank()) roomSocket.onTyping() else roomSocket.stopTyping()
                                    }
                                },
                                visualTransformation = CM_INPUT_EMOJI_VISUAL_TRANSFORM,
                                textStyle = TextStyle(
                                    color = textPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp
                                ),
                                cursorBrush = SolidColor(CM_CRIMSON),
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                            )
                        }

                        val sendBgBrush = if (canSend || isSending) {
                            Brush.linearGradient(listOf(CM_CRIMSON_BRIGHT, CM_CRIMSON_DEEP))
                        } else {
                            val idle = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
                            Brush.linearGradient(listOf(idle, idle))
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .graphicsLayer { scaleX = sendScale; scaleY = sendScale }
                                .clip(CircleShape)
                                .background(sendBgBrush, CircleShape)
                                .border(
                                    width = 0.9.dp,
                                    color = if (canSend || isSending) CM_CRIMSON_EDGE.copy(alpha = 0.55f) else borderColor.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable(
                                    interactionSource = sendSrc,
                                    indication = null,
                                    enabled = canSend
                                ) { sendMessage() },
                            contentAlignment = Alignment.Center
                        ) {
                            val sendInk = com.nyyrox.aniverse.ui.components.contrastOnAccent(CM_CRIMSON_BRIGHT)
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = sendInk,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                CmSendPlaneIcon(
                                    tint = if (canSend) sendInk else textMuted.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        com.nyyrox.aniverse.ui.components.NewYearFireworkOverlay(triggerCount = fireworkTriggerCount)
    }

    // ------------------------------------------------------------- Long-press message menu
    menuMsg?.let { mm ->
        CmMessageMenu(
            mine = isMineMsg(mm),
            canPin = isMeVerified && !mm.isPending,
            isPinned = pinnedMessages.any { it.id == mm.id },
            preview = cmPreview(mm.content),
            myReacts = reactions[mm.id].orEmpty().filter { it.mine }.map { it.emoji }.toSet(),
            onDismiss = { menuMsg = null },
            onReact = { e -> menuMsg = null; onReact(mm, e) },
            onReply = { menuMsg = null; replyTarget = mm },
            onCopy = {
                menuMsg = null
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("message", mm.content))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            },
            onEdit = { menuMsg = null; editingMessage = mm; editTextValue = mm.content },
            onPin = {
                menuMsg = null
                val currentlyPinned = pinnedMessages.any { it.id == mm.id }
                roomSocket.pinMessage(mm.id, !currentlyPinned)
            },
            onUnsend = { menuMsg = null; deletePost(mm) }
        )
    }

    // Leaderboard moved to Zenkai Hub -> Ranks tab.

    // ------------------------------------------------------------- Room Pulse Sheet
    if (showPulseSheet) {
        val pulseSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPulseSheet = false },
            sheetState = pulseSheetState,
            containerColor = if (isDark) Color(0xFF0F0F12) else Color.White
        ) {
            RoomPulseContent(
                messages = messages,
                channel = activeChannel,
                onAnimeClick = {
                    showPulseSheet = false
                    onAnimeClick?.invoke(it)
                },
                onClose = { showPulseSheet = false }
            )
        }
    }

    // ------------------------------------------------------------- Tag a Show Sheet
    if (showTagSheet) {
        val tagSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTagSheet = false },
            sheetState = tagSheetState,
            containerColor = if (isDark) Color(0xFF0F0F12) else Color.White
        ) {
            TagShowSheetContent(
                vm = vm,
                onSelectAnime = { selected ->
                    taggedAnime = selected
                    showTagSheet = false
                },
                onClose = { showTagSheet = false }
            )
        }
    }

    // ------------------------------------------------------------- Edit Message Dialog
    if (editingMessage != null) {
        val editTarget = editingMessage!!
        val editSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingMessage = null },
            sheetState = editSheetState,
            containerColor = if (isDark) Color(0xFF0F0F12) else Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = "Edit Message",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardElevated)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    BasicTextField(
                        value = editTextValue,
                        onValueChange = { if (it.length <= MAX_MSG_LEN) editTextValue = it },
                        textStyle = TextStyle(fontSize = 13.5.sp, color = textPrimary),
                        cursorBrush = SolidColor(textPrimary),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { editingMessage = null }) {
                        Text("Cancel", color = textMuted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(activeChannel.tint)
                            .clickable(enabled = editTextValue.isNotBlank() && !isSavingEdit) {
                                saveEdit(editTarget, editTextValue)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------- Channel Switcher Sheet (Hamburger)
    if (showChannelSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChannelSheet = false },
            sheetState = sheetState,
            containerColor = if (isDark) Color(0xFF14151A) else Color.White,
            contentColor = textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Channels",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                CHANNELS.forEach { ch ->
                    val isSel = ch.id == selectedChannelId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) ch.tint.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                selectedChannelId = ch.id
                                showChannelSheet = false
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = ch.icon,
                            contentDescription = null,
                            tint = if (isSel) ch.tint else textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${ch.label}",
                                fontSize = 14.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) textPrimary else textSecondary
                            )
                            Text(
                                text = ch.desc,
                                fontSize = 11.5.sp,
                                color = textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSel) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = ch.tint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // ------------------------------------------------------------- GIF Picker Sheet
    if (showGifPicker) {
        GifPickerModal(
            onDismiss = { showGifPicker = false },
            onSelectGif = { gif ->
                selectedGifItem = gif
                showGifPicker = false
            }
        )
    }

    // ------------------------------------------------------------- Online Animated Emoji Picker Sheet
    if (showEmojiPicker) {
        OnlineEmojiPickerModal(
            onDismiss = { showEmojiPicker = false },
            onSelectEmote = { emote ->
                val token = "[EMOJI|${emote.url}|${emote.name.split(' ').firstOrNull().orEmpty().ifBlank { "emoji" }}]"
                inputText = if (inputText.isBlank()) {
                    "$token ".take(MAX_MSG_LEN)
                } else {
                    val sep = if (inputText.endsWith(" ")) "" else " "
                    "$inputText$sep$token ".take(MAX_MSG_LEN)
                }
                showEmojiPicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlineEmojiPickerModal(
    onDismiss: () -> Unit,
    onSelectEmote: (com.nyyrox.aniverse.data.OnlineEmote) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var activeTag by remember { mutableStateOf("emojis") }
    var emotes by remember { mutableStateOf(com.nyyrox.aniverse.data.SevenTvEmoteRepository.ANIMATED_EMOJIS) }
    var loading by remember { mutableStateOf(false) }

    val quickTags = listOf("emojis", "anime", "pepe", "gojo", "anya", "cat", "meme", "crying")

    LaunchedEffect(searchQuery, activeTag) {
        val q = searchQuery.trim().ifBlank { activeTag }
        if (q == "emojis") {
            emotes = com.nyyrox.aniverse.data.SevenTvEmoteRepository.ANIMATED_EMOJIS
            loading = false
            return@LaunchedEffect
        }
        loading = true
        if (searchQuery.isNotBlank()) delay(250)
        emotes = com.nyyrox.aniverse.data.SevenTvEmoteRepository.searchEmotes(q, limit = 60)
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14151A),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(470.dp)
                .padding(horizontal = 16.dp)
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
                    Text("😊", fontSize = 18.sp)
                    Text("Emojis", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    if (emotes.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("${emotes.size}", fontSize = 11.sp, color = Color(0xFF9CA3AF))
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9CA3AF))
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1D1F27))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search emojis…", color = Color(0xFF6B7280), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color(0xFF8B5CF6)),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickTags) { tag ->
                    val sel = searchQuery.isBlank() && activeTag == tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) Color.White else Color(0xFF1D1F27))
                            .clickable {
                                searchQuery = ""
                                activeTag = tag
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tag.replaceFirstChar { it.uppercase() },
                            fontSize = 11.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) Color.Black else Color(0xFFD1D5DB)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF8B5CF6), strokeWidth = 2.dp)
                }
            } else if (emotes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No emojis found", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                }
            } else {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(minSize = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(emotes.size, key = { emotes[it].id }) { idx ->
                        val emote = emotes[idx]
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .mochyPress { onSelectEmote(emote) }
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val pickerContext = LocalContext.current
                            val emoteReq = remember(emote.url) {
                                coil3.request.ImageRequest.Builder(pickerContext)
                                    .data(emote.url)
                                    .memoryCacheKey(emote.url)
                                    .diskCacheKey(emote.url)
                                    .build()
                            }
                            AsyncImage(
                                model = emoteReq,
                                contentDescription = emote.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ Spoiler / RichText */

@Composable
private fun CommunityMessageRichText(
    content: String,
    msgId: String,
    isMe: Boolean,
    revealedSpoilers: MutableMap<String, Boolean>,
    textColor: Color,
    onMentionClick: ((String) -> Unit)? = null,
    onNewYearClick: (() -> Unit)? = null
) {
    // Regex matches ||spoiler content||
    val parts = remember(content) {
        val list = mutableListOf<Pair<String, Boolean>>()
        val regex = Regex("\\|\\|(.*?)\\|\\|")
        var lastIdx = 0
        regex.findAll(content).forEach { match ->
            if (match.range.first > lastIdx) {
                list.add(Pair(content.substring(lastIdx, match.range.first), false))
            }
            list.add(Pair(match.groupValues[1], true))
            lastIdx = match.range.last + 1
        }
        if (lastIdx < content.length) {
            list.add(Pair(content.substring(lastIdx), false))
        }
        list
    }

    Column {
        parts.forEachIndexed { idx, pair ->
            val text = pair.first
            val isSpoiler = pair.second
            if (isSpoiler) {
                val spoilerKey = "$msgId:$idx"
                val isRevealed = revealedSpoilers[spoilerKey] == true
                Box(
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isRevealed) Color.Black.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.65f))
                        .border(0.8.dp, if (isRevealed) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                        .clickable {
                            revealedSpoilers[spoilerKey] = !isRevealed
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    if (isRevealed) {
                        Text(
                            text = text,
                            fontSize = 13.sp,
                            color = textColor,
                            lineHeight = 18.sp
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Spoiler (tap to reveal)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            } else {
                CmMarkdownBlock(
                    text = text,
                    textColor = textColor,
                    mentionColor = CM_CRIMSON_EDGE,
                    onMentionClick = onMentionClick,
                    onNewYearClick = onNewYearClick
                )
            }
        }
    }
}

private fun cmFormatInline(
    raw: String,
    textColor: Color,
    mentionColor: Color,
    onMentionClick: ((String) -> Unit)?,
    onNewYearClick: (() -> Unit)? = null
): androidx.compose.ui.text.AnnotatedString {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|\*[^*\n]+\*|`[^`\n]+`|@[A-Za-z0-9_]{2,32}|happy\s+new\s+year|happy\s+202[67])""", RegexOption.IGNORE_CASE)
    return androidx.compose.ui.text.buildAnnotatedString {
        var cur = 0
        for (m in tokenRegex.findAll(raw)) {
            if (m.range.first > cur) append(raw.substring(cur, m.range.first))
            val tok = m.value
            when {
                tok.startsWith("**") && tok.endsWith("**") && tok.length > 4 -> {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = textColor))
                    append(tok.substring(2, tok.length - 2))
                    pop()
                }
                tok.startsWith("*") && tok.endsWith("*") && tok.length > 2 -> {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = textColor))
                    append(tok.substring(1, tok.length - 1))
                    pop()
                }
                tok.startsWith("`") && tok.endsWith("`") && tok.length > 2 -> {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, background = Color.White.copy(alpha = 0.08f), color = textColor))
                    append(tok.substring(1, tok.length - 1))
                    pop()
                }
                tok.startsWith("@") -> {
                    val handle = tok.drop(1)
                    val link = androidx.compose.ui.text.LinkAnnotation.Clickable(
                        tag = "mention_$handle",
                        linkInteractionListener = { onMentionClick?.invoke(handle) }
                    )
                    pushLink(link)
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold))
                    append(tok)
                    pop()
                    pop()
                }
                tok.lowercase().startsWith("happy ") -> {
                    val link = androidx.compose.ui.text.LinkAnnotation.Clickable(
                        tag = "newyear_${m.range.first}",
                        linkInteractionListener = { onNewYearClick?.invoke() }
                    )
                    pushLink(link)
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = Color(0xFFFFD27A),
                            fontWeight = FontWeight.ExtraBold,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                        )
                    )
                    append(tok)
                    pop()
                    pop()
                }
                else -> append(tok)
            }
            cur = m.range.last + 1
        }
        if (cur < raw.length) append(raw.substring(cur))
    }
}

@Composable
private fun CmMarkdownBlock(
    text: String,
    textColor: Color,
    mentionColor: Color,
    onMentionClick: ((String) -> Unit)? = null,
    onNewYearClick: (() -> Unit)? = null
) {
    val lines = remember(text) { text.lines() }
    val numbered = remember { Regex("""^(\d+)[.)]\s+(.*)""") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    CmCodeSnippetCard(
                        lang = lang,
                        code = codeLines.joinToString("\n").trimEnd()
                    )
                }
                line.startsWith("|") -> {
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val cells = lines[i].trim().trim('|').split("|").map { it.trim() }
                        if (!cells.all { c -> c.all { it == '-' || it == ':' || it == ' ' } }) rows += cells
                        i++
                    }
                    i--
                    val cols = rows.maxOfOrNull { it.size } ?: 0
                    if (cols > 0) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        ) {
                            rows.forEachIndexed { r, row ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(if (r == 0) Color.White.copy(alpha = 0.1f) else if (r % 2 == 0) Color.White.copy(alpha = 0.04f) else Color.Transparent)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (c in 0 until cols) {
                                        Text(
                                            text = cmFormatInline(row.getOrElse(c) { "" }, textColor, mentionColor, onMentionClick, onNewYearClick),
                                            color = textColor,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                line.startsWith("#") -> {
                    Text(
                        text = cmFormatInline(line.trimStart('#').trim(), textColor, mentionColor, onMentionClick, onNewYearClick),
                        color = textColor,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                line == "---" -> Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("•", color = mentionColor, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = cmFormatInline(line.drop(2), textColor, mentionColor, onMentionClick, onNewYearClick),
                            color = textColor,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                num != null -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${num.groupValues[1]}.", color = mentionColor, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = cmFormatInline(num.groupValues[2], textColor, mentionColor, onMentionClick, onNewYearClick),
                            color = textColor,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = cmFormatInline(line, textColor, mentionColor, onMentionClick, onNewYearClick),
                        fontSize = 13.sp,
                        color = textColor,
                        lineHeight = 18.sp
                    )
                }
            }
            i++
        }
    }
}

/* ------------------------------------------------------------------ Code Snippet + HTML Live Preview */

@Composable
private fun CmCodeSnippetCard(lang: String, code: String) {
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
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0B0F))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = cleanLang.ifBlank { "CODE" }.uppercase(),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isHtml) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.22f))
                            .clickable { showHtmlPreview = true }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play HTML", tint = Color(0xFF6EE7B7), modifier = Modifier.size(13.dp))
                        Text("Play", color = Color(0xFF6EE7B7), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                            android.widget.Toast.makeText(context, "Code copied", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                    Text("Copy", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = code,
                color = Color(0xFFE4E4E7),
                fontSize = 11.5.sp,
                lineHeight = 16.5.sp,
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

/* ------------------------------------------------------------------ Room Pulse Sheet Content */

@Composable
private fun RoomPulseContent(
    messages: List<CommunityMessage>,
    channel: CommunityChannel,
    onAnimeClick: (Int) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val borderColor = colors.glass.border
    val cardElevated = colors.surfaceElevated

    // Calculate Pulse Stats
    val dayAgo = remember { System.currentTimeMillis() - 24 * 3600 * 1000 }
    val recentMsgs = remember(messages) {
        messages.filter {
            val d = parseIsoDate(it.createdAt)
            d != null && d.time > dayAgo
        }
    }
    val messagesTodayCount = recentMsgs.size
    val uniqueVoicesCount = remember(messages) {
        messages.map { it.username }.distinct().size
    }
    val mostLovedMsg = remember(messages) {
        messages.filter { it.likes > 0 }.maxByOrNull { it.likes }
    }
    val topShows = remember(messages) {
        val showCountMap = mutableMapOf<String, Triple<String, String, Int>>() // id -> (title, image, count)
        messages.forEach { m ->
            if (!m.animeId.isNullOrBlank() && !m.animeTitle.isNullOrBlank()) {
                val existing = showCountMap[m.animeId]
                val count = (existing?.third ?: 0) + 1
                showCountMap[m.animeId] = Triple(m.animeTitle, m.animeImage ?: "", count)
            }
        }
        showCountMap.toList().sortedByDescending { it.second.third }.take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .navigationBarsPadding()
    ) {
        // Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Room pulse",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "#${channel.label} live activity & highlights",
                    fontSize = 11.5.sp,
                    color = textMuted
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = textMuted)
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2 Stats Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardElevated)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "$messagesTodayCount",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "messages today",
                        fontSize = 11.sp,
                        color = textMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardElevated)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "$uniqueVoicesCount",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "voices in #${channel.label}",
                        fontSize = 11.sp,
                        color = textMuted
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Most Loved Card
        Text(
            text = "Most loved",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        Spacer(Modifier.height(6.dp))
        if (mostLovedMsg != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF59E0B).copy(alpha = 0.08f))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "\"${cmPreview(mostLovedMsg.content)}\"",
                        fontSize = 13.sp,
                        color = textSecondary,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "@${mostLovedMsg.username}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFF43F5E), modifier = Modifier.size(13.dp))
                            Text(text = "${mostLovedMsg.likes}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF43F5E))
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Give a message a heart and it will be crowned here.",
                    fontSize = 12.sp,
                    color = textMuted
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Being Talked About Section
        Text(
            text = "Being talked about",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        Spacer(Modifier.height(6.dp))
        if (topShows.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                topShows.forEach { (animeId, data) ->
                    val (title, image, count) = data
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable {
                                animeId.toIntOrNull()?.let { onAnimeClick(it) }
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (image.isNotBlank()) {
                            AsyncImage(
                                model = image,
                                contentDescription = title,
                                modifier = Modifier
                                    .size(width = 30.dp, height = 40.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$count ${if (count == 1) "mention" else "mentions"}",
                                fontSize = 11.sp,
                                color = textMuted
                            )
                        }
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Tag a show in your message and it lands here for everyone to explore.",
                    fontSize = 12.sp,
                    color = textMuted
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Find Us Elsewhere
        Text(
            text = "Find us elsewhere",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Discord
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF5865F2).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF5865F2).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .clickable {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/VXPfuDn3Qk"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {}
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Discord", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5865F2))
            }

            // Telegram
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF229ED9).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF229ED9).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .clickable {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/StreamverseOfc"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {}
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Telegram", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF229ED9))
            }

            // GitHub
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardElevated)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .clickable {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nyyrox/zenkai"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {}
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("GitHub", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textPrimary)
            }
        }
    }
}

/* ------------------------------------------------------------------ Tag Show Sheet Content */

@Composable
private fun TagShowSheetContent(
    vm: MainViewModel,
    onSelectAnime: (Anime) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAppColors.current
    val textPrimary = colors.textPrimary
    val textMuted = colors.textMuted
    val borderColor = colors.glass.border
    val cardElevated = colors.surfaceElevated

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Initial popular/trending suggestions when query is empty
    LaunchedEffect(Unit) {
        if (query.isBlank()) {
            val cached = vm.trending.ifEmpty { vm.popular }.take(15)
            if (cached.isNotEmpty()) {
                results = cached
            } else {
                isSearching = true
                results = vm.searchAniListAnime("").ifEmpty {
                    vm.popular.take(15)
                }
                isSearching = false
            }
        }
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isBlank()) {
            val cached = vm.trending.ifEmpty { vm.popular }.take(15)
            if (cached.isNotEmpty()) results = cached
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(250)
        results = vm.searchAniListAnime(q)
        isSearching = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tag a show",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = textMuted)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search Input
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardElevated)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = textMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search AniList: Frieren, Dandadan…", fontSize = 13.sp, color = textMuted)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        textStyle = TextStyle(fontSize = 13.sp, color = textPrimary),
                        cursorBrush = SolidColor(textPrimary),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (query.isNotBlank()) {
                                isSearching = true
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = textMuted, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                if (isSearching) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = textPrimary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Results List Header
        if (results.isNotEmpty()) {
            Text(
                text = if (query.isBlank()) "Trending Anime" else "Search Results",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = textMuted,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(results, key = { it.id }) { anime ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable { onSelectAnime(anime) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = anime.cover,
                            contentDescription = anime.title,
                            modifier = Modifier
                                .size(width = 34.dp, height = 46.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = anime.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(anime.format, anime.seasonYear?.toString(), anime.genres.firstOrNull()).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    fontSize = 11.sp,
                                    color = textMuted
                                )
                            }
                        }
                    }
                }
            }
        } else if (query.isNotBlank() && !isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No shows found. Try another spelling.",
                    fontSize = 12.5.sp,
                    color = textMuted
                )
            }
        } else if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp), color = textPrimary)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Type an anime title and tap to attach it to your post.",
                    fontSize = 12.sp,
                    color = textMuted
                )
            }
        }
    }
}

@Composable
internal fun CommunitySocialMediaCard(url: String) {
    val ctx = LocalContext.current
    var preview by remember(url) { mutableStateOf<com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.SocialLinkPreview?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    var showVideoPlayer by remember { mutableStateOf(false) }
    var showFullImage by remember { mutableStateOf(false) }

    LaunchedEffect(url) {
        loading = true
        preview = com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.extractSocialLinkPreview(ctx, url)
        loading = false
    }

    if (loading) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "Extracting media preview...",
                color = Color(0xFF9A9AA0),
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        return
    }

    val p = preview ?: return
    val isVideo = p.videoId != null || p.directVideoUrl != null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF14151B))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
            .clickable {
                if (isVideo) showVideoPlayer = true
                else if (p.imageUrl != null) showFullImage = true
            }
    ) {
        if (!p.imageUrl.isNullOrBlank()) {
            Box(Modifier.fillMaxWidth().height(200.dp)) {
                AsyncImage(
                    model = p.imageUrl,
                    contentDescription = p.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.25f),
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                )
                Text(
                    text = p.platform.uppercase(),
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                val showTitle = p.title.isNotBlank() &&
                    !p.title.equals("Pinterest Pin", ignoreCase = true) &&
                    !p.title.equals("Instagram Post", ignoreCase = true)
                if (showTitle) {
                    Text(
                        text = p.title,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.platform, color = Color(0xFF9A9AA0), fontSize = 11.sp)
                }
            }
        }
    }

    if (showFullImage && !p.imageUrl.isNullOrBlank()) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showFullImage = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { showFullImage = false }) {
                AsyncImage(
                    model = p.imageUrl,
                    contentDescription = p.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { showFullImage = false },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }

    if (showVideoPlayer) {
        CommunitySocialVideoDialog(preview = p, onDismiss = { showVideoPlayer = false })
    }
}

@Composable
private fun CommunitySocialVideoDialog(
    preview: com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.SocialLinkPreview,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var ytExt by remember(preview.videoId) { mutableStateOf<com.nyyrox.aniverse.data.extractor.ExtractedTrailerStream?>(null) }
    var igDirect by remember(preview.url) { mutableStateOf(preview.directVideoUrl) }
    var retryCount by remember(preview.videoId) { mutableIntStateOf(0) }
    var useWebFallback by remember(preview.videoId) { mutableStateOf(false) }
    var loading by remember(preview.url) { mutableStateOf(preview.directVideoUrl == null) }

    LaunchedEffect(preview.url, retryCount) {
        if (preview.directVideoUrl == null && preview.videoId != null) {
            loading = true
            if (retryCount > 0) com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.invalidate(preview.videoId)
            ytExt = com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(preview.videoId)
            if (ytExt == null) useWebFallback = true
            loading = false
        } else if (igDirect == null && preview.platform.equals("Instagram", ignoreCase = true)) {
            loading = true
            val resolved = runCatching {
                com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.extractSocialLinkPreview(ctx, preview.url)
            }.getOrNull()
            igDirect = resolved?.directVideoUrl
            if (igDirect.isNullOrBlank()) useWebFallback = true
            loading = false
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val direct = igDirect
            val ext = ytExt
            if (useWebFallback && (preview.videoId != null || preview.platform.equals("Instagram", ignoreCase = true))) {
                val isIg = preview.platform.equals("Instagram", ignoreCase = true)
                val embedUrl = if (isIg) {
                    "${preview.url.trimEnd('/')}/embed/captioned/"
                } else {
                    "https://www.youtube.com/embed/${preview.videoId}?autoplay=1&playsinline=1&rel=0"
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
                    modifier = if (isIg) {
                        Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(9f / 16f)
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
            } else if (loading) {
                CircularProgressIndicator(color = CM_CRIMSON, modifier = Modifier.align(Alignment.Center))
            } else if (!direct.isNullOrBlank() || ext != null) {
                val player = remember(direct, ext) {
                    if (!direct.isNullOrBlank()) {
                        androidx.media3.exoplayer.ExoPlayer.Builder(ctx).build().apply {
                            setMediaItem(androidx.media3.common.MediaItem.fromUri(direct))
                            prepare()
                            playWhenReady = true
                        }
                    } else {
                        val e = ext!!
                        val chosen = com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.pickVariantForNetwork(
                            e.variants,
                            com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.detectHeroNetworkTier(ctx),
                            com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.detectSafeAutoMaxHeight(ctx)
                        )
                        val playUrl = e.hlsUrl ?: e.progressiveFallback?.streamUrl ?: chosen?.streamUrl ?: e.streamUrl
                        val ua = if (playUrl == e.progressiveFallback?.streamUrl) e.progressiveFallback?.userAgent ?: e.userAgent else chosen?.userAgent ?: e.userAgent
                        val isHls = (playUrl == e.hlsUrl) || playUrl.contains(".m3u8")
                        val rawFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                            .setUserAgent(ua)
                            .setConnectTimeoutMs(15_000)
                            .setReadTimeoutMs(20_000)
                            .setAllowCrossProtocolRedirects(true)
                        val vFac: androidx.media3.datasource.DataSource.Factory =
                            if (!isHls && playUrl.contains("googlevideo.com")) com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(rawFactory)
                            else rawFactory
                        val ms: androidx.media3.exoplayer.source.MediaSource = if (isHls) {
                            androidx.media3.exoplayer.hls.HlsMediaSource.Factory(vFac)
                                .createMediaSource(androidx.media3.common.MediaItem.fromUri(playUrl))
                        } else {
                            val vs = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(vFac)
                                .createMediaSource(androidx.media3.common.MediaItem.fromUri(playUrl))
                            val isMuxedProg = playUrl == e.progressiveFallback?.streamUrl
                            val aUrl = if (isMuxedProg) null else chosen?.audioUrl ?: e.audioUrl
                            val isAdap = !isMuxedProg && (chosen?.isAdaptiveVideoOnly == true || (chosen == null && e.isAdaptiveVideoOnly))
                            if (isAdap && !aUrl.isNullOrBlank()) {
                                val aRaw = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                                    .setUserAgent(chosen?.audioUserAgent ?: e.audioUserAgent ?: ua)
                                    .setConnectTimeoutMs(15_000)
                                    .setReadTimeoutMs(20_000)
                                    .setAllowCrossProtocolRedirects(true)
                                val aFac = if (aUrl.contains("googlevideo.com")) {
                                    com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                                        aRaw,
                                        com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.AUDIO_CHUNK_SIZE_BYTES
                                    )
                                } else aRaw
                                val aSrc = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(aFac)
                                    .createMediaSource(androidx.media3.common.MediaItem.fromUri(aUrl))
                                androidx.media3.exoplayer.source.MergingMediaSource(true, false, vs, aSrc)
                            } else vs
                        }
                        val lc = androidx.media3.exoplayer.DefaultLoadControl.Builder()
                            .setBufferDurationsMs(15_000, 120_000, 1_500, 3_000)
                            .build()
                        androidx.media3.exoplayer.ExoPlayer.Builder(ctx).setLoadControl(lc).build().apply {
                            addListener(object : androidx.media3.common.Player.Listener {
                                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                                    if (retryCount == 0 && preview.videoId != null) retryCount++
                                    else if (preview.videoId != null) useWebFallback = true
                                }
                            })
                            setMediaSource(ms)
                            prepare()
                            playWhenReady = true
                        }
                    }
                }
                DisposableEffect(player) { onDispose { player.release() } }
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
                Text("Could not extract playable video", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            if (preview.videoId != null) {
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
