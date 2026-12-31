package com.nyyrox.aniverse.ui.components

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.SevenTvEmoteRepository
import com.nyyrox.aniverse.data.community.CommentsRepository
import com.nyyrox.aniverse.data.community.D1Comment
import com.nyyrox.aniverse.data.community.D1CommentReaction
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private fun formatRelativeTime(ts: Long): String {
    val sec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(1L)
    if (sec < 60) return "${sec}s"
    val min = sec / 60
    if (min < 60) return "${min}m"
    val hr = min / 60
    if (hr < 24) return "${hr}h"
    return "${hr / 24}d"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenkaiCommentsSection(
    targetId: String,
    targetType: String,
    targetTitle: String?,
    targetPoster: String?,
    currentUserId: String?,
    tokenProvider: () -> String?,
    onOpenUserProfile: ((String) -> Unit)? = null,
    openTrigger: Int = 0,
    inlineEmbedded: Boolean = false,
    hidePreviewCard: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()

    var showSheet by remember { mutableStateOf(false) }
    LaunchedEffect(openTrigger) {
        if (openTrigger > 0) showSheet = true
    }
    var sort by remember { mutableStateOf("top") }
    var comments by remember(targetId) { mutableStateOf<List<D1Comment>>(emptyList()) }
    var likedIds by remember(targetId) { mutableStateOf<Set<Long>>(emptySet()) }
    var reactionsMap by remember(targetId) { mutableStateOf<Map<Long, List<D1CommentReaction>>>(emptyMap()) }
    var isLoading by remember(targetId) { mutableStateOf(true) }
    var inputText by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showGifInput by remember { mutableStateOf(false) }
    var gifUrlText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<D1Comment?>(null) }
    var pendingDeleteCommentId by remember { mutableStateOf<Long?>(null) }
    var pendingEditComment by remember { mutableStateOf<D1Comment?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val expandedReplies = remember { mutableStateMapOf<Long, Boolean>() }
    var commentAuthorProfiles by remember {
        mutableStateOf<Map<String, com.nyyrox.aniverse.data.supabase.CloudProfile>>(emptyMap())
    }
    LaunchedEffect(comments) {
        val ids = comments.map { it.uid }.filter { it.isNotBlank() }.distinct()
        if (ids.isNotEmpty()) {
            val map = runCatching {
                com.nyyrox.aniverse.data.supabase.SupabaseRepository().getProfilesByIds(ids)
            }.getOrDefault(emptyMap())
            if (map.isNotEmpty()) commentAuthorProfiles = commentAuthorProfiles + map
        }
    }

    suspend fun refresh(force: Boolean = false) {
        try {
            val res = CommentsRepository.fetchComments(targetId, sort, tokenProvider(), force)
            comments = res.comments
            likedIds = res.likedIds
            reactionsMap = res.reactions
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Toast.makeText(context, "Could not load comments", Toast.LENGTH_SHORT).show()
        } finally {
            isLoading = false
        }
    }

    fun toggleReaction(commentId: Long, emoji: String) {
        val tok = tokenProvider()
        if (tok.isNullOrBlank()) {
            Toast.makeText(context, "Log in to react", Toast.LENGTH_SHORT).show()
            return
        }
        val cur = reactionsMap[commentId].orEmpty()
        val existing = cur.firstOrNull { it.emoji == emoji }
        val updated = if (existing != null) {
            cur.mapNotNull {
                if (it.emoji != emoji) it
                else {
                    val nextCount = it.count + if (it.mine) -1 else 1
                    if (nextCount <= 0) null else it.copy(count = nextCount, mine = !it.mine)
                }
            }
        } else {
            cur + D1CommentReaction(emoji, 1, true)
        }
        reactionsMap = reactionsMap + (commentId to updated)
        scope.launch {
            if (CommentsRepository.reactToComment(tok, commentId, emoji) == null) {
                refresh(force = true)
            }
        }
    }

    LaunchedEffect(targetId, sort) {
        isLoading = comments.isEmpty()
        refresh(force = false)
    }

    // Periodic refresh every 45s while visible
    LaunchedEffect(targetId, sort) {
        while (isActive) {
            delay(45_000L)
            refresh(force = true)
        }
    }

    val roots = remember(comments) { comments.filter { it.parentId == null } }
    val repliesByParent = remember(comments) {
        comments.filter { it.parentId != null }.groupBy { it.parentId!! }
    }
    val topPreview = roots.firstOrNull()
    val activePillBg = Color(0xFF252834)
    val activePillBorder = colors.accent.copy(alpha = 0.7f)

    val renderCommentThread: @Composable (D1Comment) -> Unit = { comment ->
        val replies = repliesByParent[comment.id].orEmpty()
        val isExpanded = expandedReplies[comment.id] == true
        Column(modifier = Modifier.fillMaxWidth()) {
            ZenkaiCommentRow(
                comment = comment,
                authorProfile = commentAuthorProfiles[comment.uid],
                isLiked = comment.id in likedIds,
                reactions = reactionsMap[comment.id].orEmpty(),
                isMine = currentUserId != null && currentUserId == comment.uid,
                isReply = false,
                accent = colors.accent,
                onAuthorClick = {
                    val handleOrId = comment.uid.ifBlank { comment.uname.orEmpty() }
                    if (handleOrId.isNotBlank()) {
                        showSheet = false
                        onOpenUserProfile?.invoke(handleOrId)
                    }
                },
                onLike = {
                    val tok = tokenProvider()
                    if (tok.isNullOrBlank()) {
                        Toast.makeText(context, "Log in to like comments", Toast.LENGTH_SHORT).show()
                        return@ZenkaiCommentRow
                    }
                    scope.launch {
                        val wasLiked = comment.id in likedIds
                        likedIds = if (wasLiked) likedIds - comment.id else likedIds + comment.id
                        comments = comments.map {
                            if (it.id == comment.id) it.copy(likes = (it.likes + if (wasLiked) -1 else 1).coerceAtLeast(0)) else it
                        }
                        CommentsRepository.toggleLike(tok, comment.id)
                    }
                },
                onReact = { em -> toggleReaction(comment.id, em) },
                onReply = { replyTarget = comment },
                onDelete = {
                    pendingDeleteCommentId = comment.id
                },
                onEdit = {
                    pendingEditComment = comment
                }
            )

            if (replies.isNotEmpty()) {
                Text(
                    text = if (isExpanded) "Hide replies" else "${replies.size} ${if (replies.size == 1) "reply" else "replies"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    modifier = Modifier
                        .padding(start = 42.dp, top = 4.dp)
                        .clickable { expandedReplies[comment.id] = !isExpanded }
                )
                if (isExpanded) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier.padding(start = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        replies.forEach { reply ->
                            ZenkaiCommentRow(
                                comment = reply,
                                authorProfile = commentAuthorProfiles[reply.uid],
                                isLiked = reply.id in likedIds,
                                reactions = reactionsMap[reply.id].orEmpty(),
                                isMine = currentUserId != null && currentUserId == reply.uid,
                                isReply = true,
                                accent = colors.accent,
                                onAuthorClick = {
                                    val handleOrId = reply.uid.ifBlank { reply.uname.orEmpty() }
                                    if (handleOrId.isNotBlank()) {
                                        showSheet = false
                                        onOpenUserProfile?.invoke(handleOrId)
                                    }
                                },
                                onLike = {
                                    val tok = tokenProvider()
                                    if (tok.isNullOrBlank()) {
                                        Toast.makeText(context, "Log in to like comments", Toast.LENGTH_SHORT).show()
                                        return@ZenkaiCommentRow
                                    }
                                    scope.launch {
                                        val wasLiked = reply.id in likedIds
                                        likedIds = if (wasLiked) likedIds - reply.id else likedIds + reply.id
                                        comments = comments.map {
                                            if (it.id == reply.id) it.copy(likes = (it.likes + if (wasLiked) -1 else 1).coerceAtLeast(0)) else it
                                        }
                                        CommentsRepository.toggleLike(tok, reply.id)
                                    }
                                },
                                onReact = { em -> toggleReaction(reply.id, em) },
                                onReply = {
                                    replyTarget = reply
                                    val mention = reply.uname?.takeIf { it.isNotBlank() }?.let { "@$it " }
                                    if (mention != null && !inputText.startsWith(mention)) {
                                        inputText = mention + inputText
                                    }
                                },
                                onDelete = {
                                    pendingDeleteCommentId = reply.id
                                },
                                onEdit = {
                                    pendingEditComment = reply
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val renderComposer: @Composable (Boolean) -> Unit = { borderless ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (borderless) Modifier.padding(vertical = 8.dp)
                    else Modifier
                        .background(Color(0xFF171920))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
        ) {
            replyTarget?.let { rt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Replying to ${rt.authorName}",
                        fontSize = 11.5.sp,
                        color = Color(0xFFD1D5DB),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel reply",
                        tint = Color(0xFF9CA3AF),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { replyTarget = null }
                    )
                }
            }

            if (showEmojiPicker) {
                val emotes = remember { SevenTvEmoteRepository.ANIMATED_EMOJIS }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF161820))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(emotes, key = { it.id }) { emote ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val tok = "[EMOJI|${emote.url}|${emote.name.split(' ').firstOrNull().orEmpty().ifBlank { "emoji" }}]"
                                    inputText = (inputText + (if (inputText.isNotBlank() && !inputText.endsWith(" ")) " " else "") + tok + " ").take(1000)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = emote.url,
                                contentDescription = emote.name,
                                modifier = Modifier.size(26.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }

            if (showGifInput) {
                com.nyyrox.aniverse.ui.screens.GifPickerModal(
                    onDismiss = { showGifInput = false },
                    onSelectGif = { gif ->
                        inputText = (inputText + (if (inputText.isNotBlank()) " " else "") + "[GIF|${gif.url}|GIF]").take(1000)
                        showGifInput = false
                    }
                )
            }

            MentionSuggestBar(
                inputText = inputText,
                onApply = { updated -> inputText = updated.take(1000) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        showGifInput = false
                        showEmojiPicker = !showEmojiPicker
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEmotions,
                        contentDescription = "Emojis",
                        tint = if (showEmojiPicker) colors.accent else Color(0xFF9CA3AF),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        showEmojiPicker = false
                        showGifInput = !showGifInput
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Gif,
                        contentDescription = "Add GIF",
                        tint = if (showGifInput) colors.accent else Color(0xFF9CA3AF),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (replyTarget != null) "Write a reply..." else "Add a comment...",
                            fontSize = 13.5.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { if (it.length <= 1000) inputText = it },
                        visualTransformation = com.nyyrox.aniverse.ui.screens.CM_INPUT_EMOJI_VISUAL_TRANSFORM,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(colors.accent),
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val canSend = inputText.isNotBlank() && !submitting
                val sendTint = if (canSend && colors.accent.luminance() > 0.55f) Color.Black else Color.White
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (canSend) colors.accent else Color.White.copy(alpha = 0.1f))
                        .clickable(enabled = canSend) {
                            val tok = tokenProvider()
                            if (tok.isNullOrBlank()) {
                                Toast.makeText(context, "Log in to post a comment", Toast.LENGTH_SHORT).show()
                                return@clickable
                            }
                            val body = inputText.trim()
                            val parent = replyTarget?.let { it.parentId ?: it.id }
                            submitting = true
                            scope.launch {
                                val created = CommentsRepository.postComment(
                                    token = tok,
                                    targetId = targetId,
                                    targetType = targetType,
                                    targetTitle = targetTitle,
                                    targetPoster = targetPoster,
                                    parentId = parent,
                                    body = body
                                )
                                submitting = false
                                if (created != null) {
                                    inputText = ""
                                    showEmojiPicker = false
                                    showGifInput = false
                                    if (parent != null) expandedReplies[parent] = true
                                    replyTarget = null
                                    refresh(force = true)
                                } else {
                                    Toast.makeText(context, "Could not post comment", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Post comment",
                        tint = sendTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (inlineEmbedded) {
        var visibleInlineCount by remember(targetId, sort) { mutableStateOf(12) }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Comments", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    if (comments.isNotEmpty()) {
                        Text("${comments.size}", fontSize = 13.sp, color = colors.textSecondary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("top" to "Top", "latest" to "Latest").forEach { (key, label) ->
                        val active = sort == key
                        Box(
                            modifier = Modifier
                                .mochyPress { sort = key }
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) activePillBg else Color.White.copy(alpha = 0.06f))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else Color(0xFF9CA3AF)
                            )
                        }
                    }
                }
            }

            renderComposer(true)

            Spacer(Modifier.height(10.dp))

            if (roots.isEmpty()) {
                Text(
                    text = if (isLoading) "Loading comments..." else "No comments yet. Start the discussion!",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                val visibleRoots = roots.take(visibleInlineCount)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    visibleRoots.forEach { comment ->
                        renderCommentThread(comment)
                    }
                }
                if (roots.size > visibleInlineCount) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Show more comments (${roots.size - visibleInlineCount} more)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier
                            .clickable { visibleInlineCount += 15 }
                            .padding(vertical = 6.dp)
                    )
                }
            }
        }
    } else {
        if (!hidePreviewCard) {
            // YouTube-style compact preview card (no "Top comment" label; shows top comment directly)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .clickable { showSheet = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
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
                        Text(
                            text = "Comments",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        if (comments.isNotEmpty()) {
                            Text(
                                text = "${comments.size}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Open comments",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (topPreview != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = topPreview.avatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
                            contentDescription = topPreview.authorName,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = formatCommentPreview(topPreview.body),
                            fontSize = 12.5.sp,
                            color = colors.textPrimary.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp
                        )
                    }
                } else {
                    Text(
                        text = if (isLoading) "Loading comments..." else "Be the first to comment...",
                        fontSize = 12.5.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }

        if (showSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSheet = false },
                sheetState = sheetState,
                containerColor = Color(0xFF0D0E13),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D0E13))
                        .height(560.dp)
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Comments", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("${comments.size}", fontSize = 13.sp, color = Color(0xFF9CA3AF))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("top" to "Top", "latest" to "Latest").forEach { (key, label) ->
                                val active = sort == key
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (active) activePillBg else Color.White.copy(alpha = 0.06f))
                                        .border(
                                            width = if (active) 1.dp else 0.dp,
                                            color = if (active) activePillBorder else Color.Transparent,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable { sort = key }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else Color(0xFF9CA3AF)
                                    )
                                }
                            }
                            IconButton(onClick = { showSheet = false }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9CA3AF))
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(Modifier.height(2.dp)) }
                        if (roots.isEmpty()) {
                            item {
                                Text(
                                    text = "No comments yet. Start the discussion!",
                                    fontSize = 13.sp,
                                    color = Color(0xFF9CA3AF),
                                    modifier = Modifier.padding(vertical = 32.dp)
                                )
                            }
                        } else {
                            items(roots, key = { it.id }) { comment ->
                                renderCommentThread(comment)
                            }
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    renderComposer(false)
                }
            }
        }
    }

    if (pendingEditComment != null) {
        val target = pendingEditComment!!
        var editBody by remember(target.id) { mutableStateOf(target.body) }
        var editBusy by remember(target.id) { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!editBusy) pendingEditComment = null },
            containerColor = Color(0xFF141418),
            title = { Text("Edit comment", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = editBody,
                    onValueChange = { if (it.length <= 2000) editBody = it },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = editBody.isNotBlank() && !editBusy,
                    onClick = {
                        val next = editBody.trim()
                        val tok = tokenProvider() ?: return@TextButton
                        editBusy = true
                        scope.launch {
                            val ok = CommentsRepository.editComment(tok, target.id, next)
                            editBusy = false
                            if (ok) {
                                comments = comments.map { if (it.id == target.id) it.copy(body = next) else it }
                                pendingEditComment = null
                            }
                        }
                    }
                ) {
                    Text(if (editBusy) "Saving..." else "Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { if (!editBusy) pendingEditComment = null }) {
                    Text("Cancel", color = Color(0xFF9CA3AF))
                }
            }
        )
    }

    if (pendingDeleteCommentId != null) {
        val targetIdToDelete = pendingDeleteCommentId!!
        androidx.compose.ui.window.Dialog(onDismissRequest = { pendingDeleteCommentId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0D0E13))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Delete comment?",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This will permanently remove your comment.",
                    color = Color(0xFF9CA3AF),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    Box(
                        modifier = Modifier
                            .mochyPress { pendingDeleteCommentId = null }
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF1A1C24))
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text("Cancel", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFF43F5E))
                            .clickable {
                                pendingDeleteCommentId = null
                                val tok = tokenProvider() ?: return@clickable
                                scope.launch {
                                    if (CommentsRepository.deleteComment(tok, targetIdToDelete)) {
                                        comments = comments.filter { it.id != targetIdToDelete && it.parentId != targetIdToDelete }
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text("Delete", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TopCommentsHomeRow(
    onOpenAnime: (Int) -> Unit,
    onOpenMovie: (Int, String) -> Unit,
    onOpenUserProfile: ((String) -> Unit)? = null,
    onOpenHubPost: ((Long) -> Unit)? = null
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    var sort by remember { mutableStateOf("top") }
    var userSwitched by remember { mutableStateOf(false) }
    val initialCached = remember(sort) { CommentsRepository.peekTopFeedComments(context, sort = sort, limit = 14) }
    var items by remember { mutableStateOf(initialCached.first) }

    LaunchedEffect(sort) {
        val (cachedList, isFresh) = CommentsRepository.peekTopFeedComments(context, sort = sort, limit = 14)
        if (cachedList.isNotEmpty()) {
            items = cachedList
        }
        if (userSwitched || !isFresh || cachedList.isEmpty()) {
            val fetched = CommentsRepository.fetchTopFeedComments(
                sort = sort,
                limit = 14,
                force = userSwitched,
                context = context
            )
            if (fetched.isNotEmpty()) items = fetched
            userSwitched = false
        }
    }

    if (items.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Community Buzz",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("top" to "Top", "latest" to "Latest").forEach { (key, label) ->
                    val active = sort == key
                    val activeTextColor = if (colors.accent.luminance() > 0.55f) Color.Black else Color.White
                    val pillBg by animateColorAsState(
                        targetValue = if (active) colors.accent else Color.White.copy(alpha = 0.08f),
                        animationSpec = tween(220),
                        label = "buzzPillBg"
                    )
                    val pillFg by animateColorAsState(
                        targetValue = if (active) activeTextColor else colors.textSecondary,
                        animationSpec = tween(220),
                        label = "buzzPillFg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .clickable {
                                if (sort != key) {
                                    userSwitched = true
                                    sort = key
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg
                        )
                    }
                }
            }
        }

        val rowState = rememberLazyListState()
        val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)
        AnimatedContent(
            targetState = items,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "buzzItems"
        ) { currentItems ->
        LazyRow(
            state = rowState,
            flingBehavior = snapFling,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(currentItems, key = { it.id }) { c ->
                Row(
                    modifier = Modifier
                        .width(268.dp)
                        .height(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .clickable {
                            val parts = c.targetId.split(":")
                            val numId = parts.lastOrNull()?.toIntOrNull() ?: return@clickable
                            when {
                                c.targetId.startsWith("hub:") || c.targetType.equals("hub", true) -> {
                                    onOpenHubPost?.invoke(numId.toLong())
                                }
                                c.targetId.startsWith("movie:") || c.targetType.contains("movie", true) -> {
                                    onOpenMovie(numId, "movie")
                                }
                                c.targetId.startsWith("tv:") || c.targetId.startsWith("series:") ||
                                    c.targetType.equals("tv", true) || c.targetType.contains("series", true) -> {
                                    onOpenMovie(numId, "tv")
                                }
                                else -> onOpenAnime(numId)
                            }
                        }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (!c.targetPoster.isNullOrBlank()) {
                        AsyncImage(
                            model = c.targetPoster,
                            contentDescription = c.targetTitle,
                            modifier = Modifier
                                .width(52.dp)
                                .height(74.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = c.targetTitle.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.clickable {
                                val handleOrId = c.uid.ifBlank { c.uname.orEmpty() }
                                if (handleOrId.isNotBlank()) onOpenUserProfile?.invoke(handleOrId)
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AsyncImage(
                                model = c.avatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
                                contentDescription = c.authorName,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = c.authorName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (c.isVerified) {
                                VerifiedTickWithBubble(
                                    size = 12.dp,
                                    tint = Color(0xFF38BDF8)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            ZenkaiCommentBody(
                                body = c.body,
                                compact = true,
                                maxLines = 2,
                                fontSize = 12.sp,
                                color = colors.textPrimary.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.size(12.dp)
                            )
                            Text("${c.likes}", fontSize = 11.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
        }
    }
}

private val COMMENT_MENTION_QUERY_RE = Regex("""(?:^|\s)@([A-Za-z0-9_]{1,})$""")

@Composable
internal fun MentionSuggestBar(
    inputText: String,
    onApply: (String) -> Unit
) {
    val query = remember(inputText) {
        COMMENT_MENTION_QUERY_RE.find(inputText)?.groupValues?.getOrNull(1).orEmpty()
    }
    var suggestions by remember { mutableStateOf<List<com.nyyrox.aniverse.data.community.HubPostLiker>>(emptyList()) }

    LaunchedEffect(query) {
        if (query.isEmpty()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        suggestions = com.nyyrox.aniverse.data.community.HubRepository.searchMentionUsers(query)
    }

    if (query.isEmpty() || suggestions.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF14161D))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(vertical = 4.dp)
    ) {
        suggestions.forEach { u ->
            val uname = u.uname ?: return@forEach
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val token = "@$query"
                        val idx = inputText.lastIndexOf(token)
                        val next = if (idx >= 0) "${inputText.substring(0, idx)}@$uname " else "$inputText @$uname "
                        suggestions = emptyList()
                        onApply(next)
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AsyncImage(
                    model = u.avatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
                    contentDescription = u.dname,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(u.dname, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (u.isVerified) {
                            VerifiedTickWithBubble(size = 12.dp, tint = Color(0xFF38BDF8))
                        }
                    }
                    Text("@$uname", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                }
            }
        }
    }
}

private val COMMENT_MEDIA_REGEX = Regex(
    """\[EMOJI\|([^|\]]*)\|([^\]]*)\]|\[GIF\|(https?://[^|\]\s]+)\|([^\]]*)\]|:(noto|7tv)-([0-9A-Za-z_]+):|(https?://[^\s<>"']+\.(?:gif|webp|png|jpe?g)(?:\?[^\s<>"']*)?)""",
    RegexOption.IGNORE_CASE
)
private val COMMENT_QUICK_REACTIONS = listOf("❤️", "😂", "🔥", "👍", "😮", "😭")

private fun resolveCommentEmojiUrl(rawUrl: String, rawName: String, kind: String, id: String): String {
    if (rawUrl.startsWith("http", ignoreCase = true)) return rawUrl
    if (kind.equals("noto", ignoreCase = true) && id.isNotEmpty()) {
        return "https://fonts.gstatic.com/s/e/notoemoji/latest/$id/512.webp"
    }
    if (kind.equals("7tv", ignoreCase = true) && id.isNotEmpty()) {
        return "https://cdn.7tv.app/emote/$id/2x.webp"
    }
    val key = rawName.trim().lowercase()
    if (key.isNotEmpty()) {
        SevenTvEmoteRepository.ANIMATED_EMOJIS.firstOrNull { emote ->
            emote.name.split(' ').any { it.equals(key, ignoreCase = true) }
        }?.let { return it.url }
        if (key == "eyes") return "https://fonts.gstatic.com/s/e/notoemoji/latest/1f440/512.webp"
    }
    return ""
}

private fun formatCommentPreview(raw: String): String =
    raw.replace(Regex("""\[EMOJI\|[^|\]]+\|([^\]]*)\]""")) { ":${it.groupValues[1].ifBlank { "emoji" }}:" }
        .replace(Regex("""\[GIF\|[^|\]]+\|[^\]]*\]"""), "[GIF]")
        .replace(Regex(""":(noto|7tv)-([0-9A-Za-z_]+):"""), ":$2:")
        .replace(Regex("""\s+"""), " ")
        .trim()

@Composable
internal fun ZenkaiCommentBody(
    body: String,
    compact: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    color: Color = Color.White.copy(alpha = 0.92f)
) {
    val gifs = remember(body, compact) {
        if (compact) emptyList() else buildList {
            for (m in COMMENT_MEDIA_REGEX.findAll(body)) {
                val g = m.groupValues[3].ifBlank { m.groupValues[7] }
                if (g.isNotBlank()) add(g)
            }
        }
    }
    val textOnly = remember(body, compact) {
        val gifReplacement = if (compact) " [GIF] " else ""
        body.replace(Regex("""\[GIF\|https?://[^|\]\s]+\|[^\]]*\]""", RegexOption.IGNORE_CASE), gifReplacement)
            .replace(Regex("""(?<!\|)(https?://[^\s<>"']+\.(?:gif|webp|png|jpe?g)(?:\?[^\s<>"']*)?)""", RegexOption.IGNORE_CASE), gifReplacement)
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
    if (textOnly.isNotEmpty()) {
        val iconSizeSp = if (compact) 16.sp else 20.sp
        val iconSizeDp = if (compact) 16.dp else 20.dp
        val inlineContent = remember(textOnly, compact) {
            val map = mutableMapOf<String, InlineTextContent>()
            var idx = 0
            for (m in COMMENT_MEDIA_REGEX.findAll(textOnly)) {
                val emojiUrl = resolveCommentEmojiUrl(
                    rawUrl = m.groupValues[1],
                    rawName = m.groupValues[2],
                    kind = m.groupValues[5],
                    id = m.groupValues[6]
                )
                if (emojiUrl.isNotBlank()) {
                    val key = "em_${idx++}"
                    map[key] = InlineTextContent(
                        Placeholder(width = iconSizeSp, height = iconSizeSp, placeholderVerticalAlign = PlaceholderVerticalAlign.Center)
                    ) {
                        AsyncImage(
                            model = emojiUrl,
                            contentDescription = "emoji",
                            modifier = Modifier.size(iconSizeDp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
            map
        }
        val annotated = remember(textOnly) {
            buildAnnotatedString {
                var last = 0
                var idx = 0
                for (m in COMMENT_MEDIA_REGEX.findAll(textOnly)) {
                    val emojiUrl = resolveCommentEmojiUrl(
                        rawUrl = m.groupValues[1],
                        rawName = m.groupValues[2],
                        kind = m.groupValues[5],
                        id = m.groupValues[6]
                    )
                    if (emojiUrl.isNotBlank()) {
                        if (m.range.first > last) append(textOnly.substring(last, m.range.first))
                        appendInlineContent("em_${idx++}", "[emoji]")
                        last = m.range.last + 1
                    }
                }
                if (last < textOnly.length) append(textOnly.substring(last))
            }
        }
        Text(
            text = annotated,
            inlineContent = inlineContent,
            fontSize = fontSize,
            color = color,
            lineHeight = if (compact) 16.sp else 18.sp,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
    gifs.forEach { url ->
        Spacer(Modifier.height(6.dp))
        AsyncImage(
            model = url,
            contentDescription = "GIF",
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .height(140.dp)
                .fillMaxWidth(0.72f),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun ZenkaiCommentRow(
    comment: D1Comment,
    authorProfile: com.nyyrox.aniverse.data.supabase.CloudProfile? = null,
    isLiked: Boolean,
    reactions: List<D1CommentReaction> = emptyList(),
    isMine: Boolean,
    isReply: Boolean,
    accent: Color,
    onAuthorClick: () -> Unit = {},
    onLike: () -> Unit,
    onReact: (String) -> Unit = {},
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    var showReactPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        val effectiveAvatar = authorProfile?.avatarUrl?.takeIf { it.isNotBlank() } ?: comment.avatar
        val effectiveName = authorProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: authorProfile?.username?.takeIf { it.isNotBlank() }
            ?: comment.authorName
        val effectiveVerified = authorProfile?.isVerified ?: comment.isVerified
        val effectiveLevel = authorProfile?.let {
            val xp = it.totalXp ?: 0L
            if (xp > 0L) com.nyyrox.aniverse.data.LevelAndStreakSystem.calculateLevel(xp) else it.level
        } ?: comment.level
        AsyncImage(
            model = effectiveAvatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
            contentDescription = effectiveName,
            modifier = Modifier
                .size(if (isReply) 24.dp else 30.dp)
                .clip(CircleShape)
                .clickable(onClick = onAuthorClick),
            contentScale = ContentScale.Crop
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.clickable(onClick = onAuthorClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                    effectId = authorProfile?.equippedTextEffect ?: authorProfile?.textEffect,
                    text = effectiveName,
                    fontId = authorProfile?.equippedFontStyle,
                    colorId = authorProfile?.nameColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (effectiveVerified) {
                    VerifiedTickWithBubble(
                        size = 13.dp,
                        tint = Color(0xFF38BDF8)
                    )
                }
                Text(
                    text = "Lv $effectiveLevel · ${formatRelativeTime(comment.ts)}",
                    fontSize = 11.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
            Spacer(Modifier.height(3.dp))
            ZenkaiCommentBody(comment.body)
            if (reactions.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reactions, key = { it.emoji }) { rx ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (rx.mine) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                                .border(
                                    width = if (rx.mine) 1.dp else 0.dp,
                                    color = if (rx.mine) accent.copy(alpha = 0.7f) else Color.Transparent,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { onReact(rx.emoji) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(rx.emoji, fontSize = 12.sp)
                            Text("${rx.count}", fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
            if (showReactPicker) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF1E202B))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    COMMENT_QUICK_REACTIONS.forEach { em ->
                        Text(
                            text = em,
                            fontSize = 16.sp,
                            modifier = Modifier.clickable {
                                showReactPicker = false
                                onReact(em)
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.clickable(onClick = onLike),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) Color(0xFFF43F5E) else Color(0xFF9CA3AF),
                        modifier = Modifier.size(14.dp)
                    )
                    if (comment.likes > 0) {
                        Text("${comment.likes}", fontSize = 11.5.sp, color = Color(0xFF9CA3AF))
                    }
                }
                Icon(
                    imageVector = Icons.Default.AddReaction,
                    contentDescription = "React",
                    tint = if (showReactPicker) accent else Color(0xFF9CA3AF),
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { showReactPicker = !showReactPicker }
                )
                Row(
                    modifier = Modifier.clickable(onClick = onReply),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Reply",
                        tint = Color(0xFF9CA3AF),
                        modifier = Modifier.size(14.dp)
                    )
                    Text("Reply", fontSize = 11.5.sp, color = Color(0xFF9CA3AF))
                }
                if (isMine) {
                    if (onEdit != null) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier
                                .size(14.dp)
                                .clickable(onClick = onEdit)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color(0xFFF87171),
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onDelete)
                    )
                }
            }
        }
    }
}


