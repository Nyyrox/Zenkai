package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.nyyrox.aniverse.util.DateTimeUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.Anime
import com.nyyrox.aniverse.data.giphy.GifItem
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.data.supabase.CommunityMessage
import com.nyyrox.aniverse.ui.components.decorations.AvatarDecorationRenderer
import com.nyyrox.aniverse.ui.components.decorations.RoleBadgeRow
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.theme.*
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class CallMessageData(val status: String, val durationSec: Long = 0L) {
    val formattedDuration: String
        get() {
            val mm = durationSec / 60
            val ss = durationSec % 60
            return String.format("%02d:%02d", mm, ss)
        }
}

fun parseCallMessage(raw: String): CallMessageData? {
    val match = Regex("""^\[CALL:(started|ended|missed|declined)(?::(\d+))?\]$""").find(raw.trim()) ?: return null
    val status = match.groupValues[1]
    val dur = match.groupValues.getOrNull(2)?.toLongOrNull() ?: 0L
    return CallMessageData(status = status, durationSec = dur)
}

fun isUserOnline(lastSeenAt: String?): Boolean {
    return com.nyyrox.aniverse.util.DateTimeUtils.isUserOnline(lastSeenAt)
}

fun formatLastSeen(lastSeenAt: String?): String {
    return com.nyyrox.aniverse.util.DateTimeUtils.formatLastSeen(lastSeenAt)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DirectChatScreen(
    partnerUserId: String,
    vm: MainViewModel,
    onBack: () -> Unit,
    onUserProfileClick: (String) -> Unit = {},
    onAnimeClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var partnerProfile by remember(partnerUserId) {
        mutableStateOf<CloudProfile?>(vm.activeDmPartnerProfile ?: vm.getCachedProfile(partnerUserId))
    }
    var inputText by remember { mutableStateOf("") }
    var isSpoilerMessage by remember { mutableStateOf(false) }
    var selectedRecAnime by remember { mutableStateOf<Anime?>(null) }
    var showAnimePickerForRec by remember { mutableStateOf(false) }
    var showGifPicker by remember { mutableStateOf(false) }
    var selectedGifItem by remember { mutableStateOf<GifItem?>(null) }
    var showImageUrlDialog by remember { mutableStateOf(false) }
    var selectedImageUrl by remember { mutableStateOf<String?>(null) }
    var tempImageUrlInput by remember { mutableStateOf("") }
    var replyingToMessage by remember { mutableStateOf<CommunityMessage?>(null) }
    var messageForActions by remember { mutableStateOf<CommunityMessage?>(null) }
    var messageToDelete by remember { mutableStateOf<CommunityMessage?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val messages = vm.directChatMessages
    val myUserId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.userProfile.id

    // Fetch partner profile once if not yet cached
    LaunchedEffect(partnerUserId) {
        if (partnerProfile == null || partnerProfile?.id != partnerUserId) {
            vm.fetchPublicProfile(partnerUserId) { p ->
                if (p != null) {
                    partnerProfile = p
                    vm.cacheProfile(p)
                }
            }
        }
    }

    // Periodic poll for DM conversation updates every 12 seconds (delta query + APK cache)
    LaunchedEffect(partnerUserId) {
        vm.loadDirectChatMessages(partnerUserId)
        while (true) {
            delay(12_000L)
            vm.loadDirectChatMessages(partnerUserId)
        }
    }

    // Scroll to bottom on new messages
    var initialScrollDone by remember(partnerUserId) { mutableStateOf(false) }
    LaunchedEffect(messages.size, partnerUserId) {
        if (messages.isNotEmpty()) {
            val isAtBottom = !listState.canScrollForward || !initialScrollDone
            if (isAtBottom) {
                listState.animateScrollToItem(messages.size - 1)
                initialScrollDone = true
            }
        }
    }

    val rawPartnerName = partnerProfile?.displayName?.ifBlank { null }
        ?: partnerProfile?.username?.takeIf { !it.matches(Regex("^[0-9a-fA-F\\-]{30,}$")) }
        ?: vm.getCachedProfile(partnerUserId)?.displayName
        ?: "Otaku"
    val partnerName = remember(rawPartnerName) {
        val m = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(rawPartnerName)
        m?.groupValues?.get(1)?.trim()?.ifBlank { rawPartnerName } ?: rawPartnerName
    }
    val rawPartnerHandle = partnerProfile?.username?.removePrefix("@")?.ifBlank { null }
        ?: vm.getCachedProfile(partnerUserId)?.username?.removePrefix("@")
        ?: ""
    val partnerHandle = remember(rawPartnerHandle) {
        val m = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(rawPartnerHandle)
        val extracted = m?.groupValues?.get(2)?.trim() ?: rawPartnerHandle
        val clean = extracted.removePrefix("@").trim()
        if (clean.matches(Regex("^[0-9a-fA-F\\-]{30,}$"))) "" else clean
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Bar - Monochrome Material 3 Surface
            Surface(
                color = Color(0xFF0D0D11),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Partner Avatar (Instagram Circle)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clickable { onUserProfileClick(partnerUserId) },
                        contentAlignment = Alignment.Center
                    ) {
                        AvatarDecorationRenderer(
                            decorationId = partnerProfile?.avatarDecoration,
                            frameId = partnerProfile?.avatarFrame,
                            size = 38.dp,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E2330))
                                    .border(1.dp, Color(0x33FFFFFF), CircleShape)
                            ) {
                                if (!partnerProfile?.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = partnerProfile!!.avatarUrl,
                                        contentDescription = partnerName,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFFE11D48)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = partnerName.take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Partner Name & Handle (Instagram Direct Header)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onUserProfileClick(partnerUserId) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextEffectRenderer(
                                text = partnerName,
                                effectId = partnerProfile?.equippedTextEffect ?: partnerProfile?.textEffect,
                                fontId = partnerProfile?.equippedFontStyle,
                                colorId = partnerProfile?.nameColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (partnerProfile?.isAdmin == true || partnerProfile?.role == "ADMIN") {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFE11D48))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "STAFF",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (partnerHandle.isNotBlank()) {
                            Text(
                                text = "@$partnerHandle",
                                fontSize = 11.5.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Message List Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (vm.isDirectChatLoading && messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFFE11D48),
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                    }
                } else if (messages.isEmpty()) {
                    // Empty DM State
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(0x15E11D48))
                                .border(1.dp, Color(0x35E11D48), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = null,
                                tint = Color(0xFFE11D48),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Direct Chat with $partnerName",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Send your first message, share anime recommendations, GIFs, or discuss your favorite episodes.",
                            color = OttTextMuted,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                            val prevMsg = if (index > 0) messages[index - 1] else null
                            val showDateHeader = prevMsg == null ||
                                    DateTimeUtils.getDayKey(msg.createdAt) != DateTimeUtils.getDayKey(prevMsg.createdAt)

                            if (showDateHeader) {
                                ChatDateHeader(
                                    dateText = DateTimeUtils.formatMessageDateHeader(msg.createdAt),
                                    modifier = Modifier.padding(top = if (index > 0) 8.dp else 0.dp, bottom = 4.dp)
                                )
                            }

                            val isCurrentUser = (myUserId != null && msg.userId == myUserId)
                            DirectChatMessageItem(
                                message = msg,
                                isCurrentUser = isCurrentUser,
                                partnerProfile = partnerProfile,
                                myProfile = vm.userProfile,
                                onAnimeClick = onAnimeClick,
                                onMessageHold = { messageForActions = it }
                            )
                        }
                    }
                }
            }

            // Bottom Input Bar
            Surface(
                color = OttSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .border(width = 0.5.dp, color = Color(0x22FFFFFF))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    // Replying to banner
                    if (replyingToMessage != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E2433))
                                .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Replying to: \"${replyingToMessage!!.message.take(60)}\"",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { replyingToMessage = null },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel reply",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Selected Anime Attachment Banner
                    if (selectedRecAnime != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E2433))
                                .border(1.dp, Color(0x33E11D48), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                AsyncImage(
                                    model = selectedRecAnime!!.cover,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Attached: ${selectedRecAnime!!.title}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { selectedRecAnime = null },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove Anime",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Selected GIF Attachment Banner
                    if (selectedGifItem != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E2433))
                                .border(1.dp, Color(0x33E11D48), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                AsyncImage(
                                    model = selectedGifItem!!.previewUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Attached GIF: ${selectedGifItem!!.title.ifBlank { "Anime GIF" }}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { selectedGifItem = null },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove GIF",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Selected Image Attachment Banner
                    if (selectedImageUrl != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E2433))
                                .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                AsyncImage(
                                    model = selectedImageUrl!!,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Attached Image URL",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { selectedImageUrl = null },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove Image",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Instagram-Style Pill Composer Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(25.dp))
                            .background(Color(0xFF191C24))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(25.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // GIF Picker Button
                        IconButton(
                            onClick = { showGifPicker = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(1.dp, if (selectedGifItem != null) Color(0xFFE11D48) else Color(0x66FFFFFF), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "GIF",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (selectedGifItem != null) Color(0xFFE11D48) else Color(0xFFCBD5E1)
                                )
                            }
                        }

                        // Attach Anime / Media Button
                        IconButton(
                            onClick = { showAnimePickerForRec = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Attach Anime",
                                tint = if (selectedRecAnime != null) Color(0xFFE11D48) else Color(0xFF94A3B8),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Text Field (Instagram Capsule)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = "Message $partnerName…",
                                    color = Color(0xFF64748B),
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            androidx.compose.foundation.text.BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    color = Color.White,
                                    fontSize = 13.5.sp
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFE11D48)),
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if ((inputText.isNotBlank() || selectedRecAnime != null || selectedGifItem != null || selectedImageUrl != null) && !vm.isSendingDirectMessage) {
                                            val textToSend = when {
                                                selectedRecAnime != null -> {
                                                    val a = selectedRecAnime!!
                                                    val scoreStr = if ((a.score ?: 0) > 0) a.score.toString() else ""
                                                    val encoded = "[ANIME_REC|${a.id}|${a.title}|${a.cover}|$scoreStr|${a.format}] $inputText".trim()
                                                    selectedRecAnime = null
                                                    encoded
                                                }
                                                selectedGifItem != null -> {
                                                    val g = selectedGifItem!!
                                                    val encoded = "[GIF|${g.url}|${g.title}] $inputText".trim()
                                                    selectedGifItem = null
                                                    encoded
                                                }
                                                selectedImageUrl != null -> {
                                                    val url = selectedImageUrl!!
                                                    val encoded = if (isSpoilerMessage) "[SPOILER] [IMG|$url] $inputText".trim() else "[IMG|$url] $inputText".trim()
                                                    selectedImageUrl = null
                                                    encoded
                                                }
                                                isSpoilerMessage -> "[SPOILER] $inputText"
                                                else -> inputText
                                            }
                                            val currentReply = replyingToMessage
                                            inputText = ""
                                            isSpoilerMessage = false
                                            replyingToMessage = null
                                            vm.sendDirectMessage(
                                                partnerUserId = partnerUserId,
                                                text = textToSend,
                                                replyToId = currentReply?.id,
                                                replyToUsername = currentReply?.displayName?.ifBlank { null } ?: currentReply?.username ?: "Otaku",
                                                replyToText = currentReply?.message?.take(100)
                                            )
                                        }
                                    }
                                )
                            )
                        }

                        // Send Button
                        val hasContent = inputText.isNotBlank() || selectedRecAnime != null || selectedGifItem != null || selectedImageUrl != null
                        IconButton(
                            onClick = {
                                if (hasContent && !vm.isSendingDirectMessage) {
                                    val textToSend = when {
                                        selectedRecAnime != null -> {
                                            val a = selectedRecAnime!!
                                            val scoreStr = if ((a.score ?: 0) > 0) a.score.toString() else ""
                                            val encoded = "[ANIME_REC|${a.id}|${a.title}|${a.cover}|$scoreStr|${a.format}] $inputText".trim()
                                            selectedRecAnime = null
                                            encoded
                                        }
                                        selectedGifItem != null -> {
                                            val g = selectedGifItem!!
                                            val encoded = "[GIF|${g.url}|${g.title}] $inputText".trim()
                                            selectedGifItem = null
                                            encoded
                                        }
                                        selectedImageUrl != null -> {
                                            val url = selectedImageUrl!!
                                            val encoded = if (isSpoilerMessage) "[SPOILER] [IMG|$url] $inputText".trim() else "[IMG|$url] $inputText".trim()
                                            selectedImageUrl = null
                                            encoded
                                        }
                                        isSpoilerMessage -> "[SPOILER] $inputText"
                                        else -> inputText
                                    }
                                    val currentReply = replyingToMessage
                                    inputText = ""
                                    isSpoilerMessage = false
                                    replyingToMessage = null
                                    vm.sendDirectMessage(
                                        partnerUserId = partnerUserId,
                                        text = textToSend,
                                        replyToId = currentReply?.id,
                                        replyToUsername = currentReply?.displayName?.ifBlank { null } ?: currentReply?.username ?: "Otaku",
                                        replyToText = currentReply?.message?.take(100)
                                    )
                                }
                            },
                            enabled = hasContent,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (hasContent) Color(0xFF2E3340) else Color.Transparent)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (hasContent) Color.White else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // AniList Anime Picker Sheet for Recommendations
        if (showAnimePickerForRec) {
            DirectChatAnimePickerModal(
                onDismiss = { showAnimePickerForRec = false },
                onAnimeSelected = { anime ->
                    selectedRecAnime = anime
                    showAnimePickerForRec = false
                },
                vm = vm
            )
        }

        // Image Attachment Dialog
        if (showImageUrlDialog) {
            AlertDialog(
                onDismissRequest = { showImageUrlDialog = false },
                containerColor = Color(0xFF131722),
                shape = RoundedCornerShape(20.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Attach Image URL", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Paste a direct link to an image (JPEG, PNG, WebP, GIF):",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = tempImageUrlInput,
                            onValueChange = { tempImageUrlInput = it },
                            placeholder = { Text("https://example.com/image.jpg", color = Color.Gray, fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF38BDF8),
                                unfocusedBorderColor = Color(0x30FFFFFF)
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (tempImageUrlInput.isNotBlank()) {
                                selectedImageUrl = tempImageUrlInput.trim()
                                tempImageUrlInput = ""
                            }
                            showImageUrlDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                        enabled = tempImageUrlInput.isNotBlank()
                    ) {
                        Text("Attach", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = {
                            showImageUrlDialog = false
                            tempImageUrlInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x22FFFFFF))
                    ) {
                        Text("Cancel", color = Color(0xFF94A3B8))
                    }
                }
            )
        }

        // GIF Picker Bottom Sheet
        if (showGifPicker) {
            GifPickerModal(
                onDismiss = { showGifPicker = false },
                onSelectGif = { gif ->
                    selectedGifItem = gif
                    showGifPicker = false
                }
            )
        }

        // Message Actions Sheet
        if (messageForActions != null) {
            val targetMsg = messageForActions!!
            val isAuthor = myUserId != null && myUserId == targetMsg.userId

            AlertDialog(
                onDismissRequest = { messageForActions = null },
                containerColor = Color(0xFF131722),
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "Message Actions",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Reply
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF161F30))
                                .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(14.dp))
                                .clickable {
                                    val m = targetMsg
                                    messageForActions = null
                                    replyingToMessage = m
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = "Reply",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Reply to Message",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Delete
                        if (isAuthor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x22EF4444))
                                    .border(1.dp, Color(0x55EF4444), RoundedCornerShape(14.dp))
                                    .clickable {
                                        val m = targetMsg
                                        messageForActions = null
                                        messageToDelete = m
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Message",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Delete Message",
                                    color = Color(0xFFEF4444),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    Button(
                        onClick = { messageForActions = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x22FFFFFF))
                    ) {
                        Text("Close", color = Color(0xFF94A3B8))
                    }
                }
            )
        }

        // Delete Confirmation Dialog
        if (messageToDelete != null) {
            AlertDialog(
                onDismissRequest = { messageToDelete = null },
                containerColor = Color(0xFF131722),
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text("Delete Message", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                },
                text = {
                    Text(
                        "Are you sure you want to delete this message? This action cannot be undone.",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val m = messageToDelete ?: return@Button
                            messageToDelete = null
                            vm.deleteDirectMessage(m.id, partnerUserId)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                    ) {
                        Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { messageToDelete = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x22FFFFFF))
                    ) {
                        Text("Cancel", color = Color(0xFF94A3B8))
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DirectChatMessageItem(
    message: CommunityMessage,
    isCurrentUser: Boolean,
    partnerProfile: CloudProfile? = null,
    myProfile: com.nyyrox.aniverse.data.UserProfile? = null,
    onAnimeClick: (Int) -> Unit = {},
    onMessageHold: (CommunityMessage) -> Unit = {},
    onCallBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bubbleShape = if (isCurrentUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
    }

    val bubbleBg = if (isCurrentUser) Color(0xFF262930) else Color(0xFF14171E)
    val bubbleBorder = if (isCurrentUser) Color(0x33FFFFFF) else Color(0x22FFFFFF)
    val contentColor = Color(0xFFF1F5F9)

    val rawMsg = message.message
    val isSpoiler = rawMsg.contains("[SPOILER]") || rawMsg.startsWith("||")
    var isSpoilerRevealed by remember(message.id) { mutableStateOf(!isSpoiler) }
    val animatedBlur by animateDpAsState(
        targetValue = if (isSpoiler && !isSpoilerRevealed) 16.dp else 0.dp,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "dm_spoiler_blur"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (message.isPending) 0.55f else 1.0f),
        horizontalArrangement = if (isCurrentUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            horizontalAlignment = if (isCurrentUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(min = 20.dp, max = 280.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Box(
                    modifier = Modifier
                        .clip(bubbleShape)
                        .background(bubbleBg, bubbleShape)
                        .border(1.dp, bubbleBorder, bubbleShape)
                        .combinedClickable(
                            onClick = {
                                if (isSpoiler) isSpoilerRevealed = !isSpoilerRevealed
                            },
                            onLongClick = {
                                onMessageHold(message)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                val cleanText = rawMsg.replace("[SPOILER]", "").trim()
                val callLog = remember(cleanText) { parseCallMessage(cleanText) }
                val animeRec = remember(cleanText) { parseAnimeRecommendation(cleanText) }
                val gifData = remember(cleanText) { parseGifComment(cleanText) }
                val imgData = remember(cleanText) { parseImageComment(cleanText) }

                Column(
                    modifier = Modifier
                        .then(if (animeRec != null || gifData != null || imgData != null) Modifier.fillMaxWidth() else Modifier)
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (isSpoiler) Modifier.blur(animatedBlur) else Modifier)
                ) {
                    // Discord-style quote reference
                    if (!message.replyToUsername.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x2238BDF8))
                                .border(0.5.dp, Color(0x4438BDF8), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "@${message.replyToUsername}",
                                color = Color(0xFF38BDF8),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (!message.replyToText.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = message.replyToText.replace("[SPOILER]", "").trim(),
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    when {
                        callLog != null -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (callLog.status == "ended") Color(0x1F10B981) else Color(0x1FEF4444))
                                    .border(
                                        1.dp,
                                        if (callLog.status == "ended") Color(0x4410B981) else Color(0x44EF4444),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = !isCurrentUser && onCallBack != null) {
                                        onCallBack?.invoke()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (callLog.status == "ended") Color(0x3310B981) else Color(0x33EF4444)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (callLog.status) {
                                            "ended" -> Icons.Default.CallEnd
                                            "missed" -> Icons.Default.PhoneMissed
                                            "declined" -> Icons.Default.PhoneDisabled
                                            else -> Icons.Default.Phone
                                        },
                                        contentDescription = null,
                                        tint = if (callLog.status == "ended") Color(0xFF10B981) else Color(0xFFEF4444),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (callLog.status) {
                                            "ended" -> "Audio Call (${callLog.formattedDuration})"
                                            "missed" -> "Missed Audio Call"
                                            "declined" -> "Call Declined"
                                            else -> "Audio Call"
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    if (!isCurrentUser) {
                                        Text(
                                            text = "Tap to call back",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF10B981)
                                        )
                                    }
                                }
                            }
                        }
                        animeRec != null -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1A202C))
                                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (animeRec.animeId > 0) onAnimeClick(animeRec.animeId)
                                        }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = animeRec.cover,
                                        contentDescription = animeRec.title,
                                        modifier = Modifier
                                            .width(52.dp)
                                            .height(74.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = animeRec.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "Tap to view anime",
                                            color = OttPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (animeRec.comment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "\"${animeRec.comment}\"",
                                        color = Color(0xFFF1F5F9),
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                        gifData != null -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AsyncImage(
                                    model = gifData.url,
                                    contentDescription = gifData.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 220.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141721)),
                                    contentScale = ContentScale.Fit
                                )
                                if (gifData.comment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = gifData.comment,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.5.sp
                                    )
                                }
                            }
                        }
                        imgData != null -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AsyncImage(
                                    model = imgData.url,
                                    contentDescription = "Attached Image",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 260.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141721)),
                                    contentScale = ContentScale.Fit
                                )
                                if (imgData.comment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = imgData.comment,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.5.sp
                                    )
                                }
                            }
                        }
                        else -> {
                            val firstUrl = remember(cleanText) {
                                Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(cleanText)?.value
                            }
                            Column {
                                Text(
                                    text = cleanText,
                                    color = if (isCurrentUser) Color.White else Color(0xFFF1F5F9),
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Normal
                                )
                                if (!firstUrl.isNullOrBlank()) {
                                    CommunitySocialMediaCard(url = firstUrl)
                                }
                            }
                        }
                    }
                }
            }
            }

            // Timestamp / Status under bubble
            if (!message.createdAt.isNullOrBlank()) {
                val formattedTime = DateTimeUtils.formatMessageTime(message.createdAt)
                if (formattedTime.isNotBlank()) {
                    Text(
                        text = formattedTime,
                        fontSize = 9.5.sp,
                        color = OttTextMuted.copy(alpha = 0.8f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatAnimePickerModal(
    onDismiss: () -> Unit,
    onAnimeSelected: (Anime) -> Unit,
    vm: MainViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length >= 2) {
            isSearching = true
            delay(400)
            val results = vm.searchAniListAnime(searchQuery)
            searchResults = results
            isSearching = false
        } else {
            searchResults = emptyList()
            isSearching = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131722),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0x40FFFFFF)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Recommend,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Recommend an Anime", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search anime by title...", color = Color.Gray, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFFF59E0B),
                    unfocusedBorderColor = Color(0x30FFFFFF)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFFF59E0B), modifier = Modifier.size(28.dp))
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (searchQuery.trim().length < 2) "Type at least 2 letters to search" else "No anime found",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchResults) { anime ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .mochyPress { onAnimeSelected(anime) }
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1C2230))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = anime.cover,
                                contentDescription = anime.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 44.dp, height = 60.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = anime.title ?: "Unknown",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${anime.format ?: "TV"} • ⭐ ${anime.score ?: "N/A"}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
