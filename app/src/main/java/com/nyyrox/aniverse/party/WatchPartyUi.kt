@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.nyyrox.aniverse.party

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private val BgDark = Color(0xFF0E0F12)
private val CardBg = Color(0xFF1A1C21)
private val SurfaceGrey = Color(0xFF22252C)
private val BubbleSelfGrey = Color(0xFF323640)
private val BubblePeerGrey = Color(0xFF1D1F25)
private val BorderDark = Color(0xFF2D303A)
private val BorderLightGrey = Color(0xFF434856)
private val TextDim = Color(0xFF9396A1)
private val RedAccent = Color(0xFFE11D48)
private val EMOJIS = listOf("🔥", "😱", "❤️", "😂", "👏", "⚡", "🍿", "⚔️")

// ───────────────────────── Entry Chip & Floating Reactions ─────────────────────────

@Composable
fun PartyEntryChip(party: WatchPartyController?, busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val peers = party?.room?.peers?.collectAsState()?.value.orEmpty()
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CardBg)
            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
        else Icon(Icons.Default.Groups, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(
            if (party == null) "Watch Together" else "Party · ${peers.size} watching",
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
        if (party != null) Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF34D399)))
    }
}

@Composable
fun PartyReactionsOverlay(party: WatchPartyController?, modifier: Modifier = Modifier) {
    if (party == null) return
    val live = remember { mutableStateListOf<WatchReaction>() }
    LaunchedEffect(party) {
        party.reactions.collect { r ->
            live.add(r)
            if (live.size > 14) live.removeAt(0)
        }
    }
    Box(modifier.fillMaxSize()) {
        live.forEach { r -> key(r.id) { FloatingReaction(r, Modifier.align(Alignment.BottomEnd)) { live.remove(r) } } }
    }
}

@Composable
private fun FloatingReaction(r: WatchReaction, modifier: Modifier, done: () -> Unit) {
    val y = remember { Animatable(0f) }
    val a = remember { Animatable(1f) }
    val dx = remember { Random.nextInt(-32, 8) }
    LaunchedEffect(Unit) {
        launch { a.animateTo(0f, tween(2400)) }
        y.animateTo(-280f, tween(2400))
        done()
    }
    Column(
        modifier.offset { IntOffset((dx * density).toInt(), (y.value * density).toInt()) }.alpha(a.value).padding(end = 24.dp, bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(r.emoji, fontSize = 32.sp)
        Text(r.senderName.take(12), color = Color.White, fontSize = 9.5.sp)
    }
}

private val androidx.compose.ui.unit.Density.density get() = this.density

// ───────────────────────── Main Bottom Sheet ─────────────────────────

@Composable
fun PartySheet(
    party: WatchPartyController?,
    busy: Boolean,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = BgDark,
        contentColor = Color.White,
        dragHandle = null,
    ) {
        if (party == null) {
            StartPartyPane(busy, onStart, onDismiss)
        } else {
            ActivePartyPane(party, onLeave, onDismiss)
        }
    }
}

@Composable
private fun StartPartyPane(busy: Boolean, onStart: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, "Close", tint = TextDim, modifier = Modifier.size(20.dp))
            }
        }
        Icon(Icons.Default.Groups, null, tint = Color.White, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(14.dp))
        Text("Watch Together", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            "Start a room, share the code or link, and everyone stays in sync with chat and reactions.",
            color = TextDim, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .clickable(enabled = !busy, onClick = onStart),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.dp)
            else Text("Start party", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ActivePartyPane(party: WatchPartyController, onLeave: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val peers by party.room.peers.collectAsState()
    val chat by party.chat.collectAsState()
    val hostOnly by party.hostOnly.collectAsState()
    val micActive by party.room.micActive.collectAsState()
    val voiceError by party.room.voiceError.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Room, 1 = Chat

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            party.setMicEnabled(true)
        } else {
            Toast.makeText(ctx, "Microphone permission is required for voice chat", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(voiceError) {
        if (!voiceError.isNullOrBlank()) {
            Toast.makeText(ctx, voiceError, Toast.LENGTH_SHORT).show()
        }
    }

    val handleToggleMic: () -> Unit = {
        if (micActive) {
            party.setMicEnabled(false)
        } else {
            val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                party.setMicEnabled(true)
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val movieRef = remember(party.roomId, party.animeId, party.episode) { party.movieRef }
    val inviteUrl = remember(party.roomId, party.animeId, party.episode, movieRef) {
        if (movieRef != null) {
            PartyLinks.movieInvite(movieRef, party.roomId, "Friend", party.animeTitle)
        } else {
            PartyLinks.invite(party.animeId, party.episode, party.roomId, "Friend", party.animeTitle)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .height(580.dp)
            .navigationBarsPadding()
    ) {
        // ── Top Header ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "WATCH TOGETHER",
                color = RedAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${peers.size} watching",
                color = TextDim,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = TextDim, modifier = Modifier.size(18.dp))
            }
        }

        // ── Tabs Bar (Room | Chat) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 0.5.dp, color = BorderDark)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedTab = 0 }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Room",
                        fontSize = 13.sp,
                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedTab == 0) Color.White else TextDim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(64.dp)
                            .height(2.dp)
                            .background(if (selectedTab == 0) Color.White else Color.Transparent)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedTab = 1 }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Chat",
                        fontSize = 13.sp,
                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedTab == 1) Color.White else TextDim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(64.dp)
                            .height(2.dp)
                            .background(if (selectedTab == 1) Color.White else Color.Transparent)
                    )
                }
            }
        }

        // ── Tab Content ──
        if (selectedTab == 0) {
            RoomTabContent(
                party = party,
                peers = peers,
                hostOnly = hostOnly,
                inviteUrl = inviteUrl,
                micActive = micActive,
                onToggleMic = handleToggleMic,
                onLeave = onLeave,
            )
        } else {
            ChatTabContent(
                party = party,
                chat = chat,
            )
        }
    }
}

// ───────────────────────── Room Tab ─────────────────────────

@Composable
private fun RoomTabContent(
    party: WatchPartyController,
    peers: List<PeerMember>,
    hostOnly: Boolean,
    inviteUrl: String,
    micActive: Boolean,
    onToggleMic: () -> Unit,
    onLeave: () -> Unit,
) {
    val ctx = LocalContext.current
    val movieRef = remember(party.roomId, party.animeId, party.episode) { party.movieRef }
    val titleText = when {
        movieRef != null && movieRef.type == "movie" ->
            party.animeTitle.ifBlank { "Movie" }
        movieRef != null ->
            if (party.animeTitle.isNotBlank()) "${party.animeTitle} · S${movieRef.season} E${movieRef.episode}"
            else "S${movieRef.season} E${movieRef.episode}"
        party.animeTitle.isNotBlank() -> "${party.animeTitle} · Ep ${party.episode}"
        else -> "Episode ${party.episode}"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(titleText, color = TextDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Room Code Box
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F0F12))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                    .clickable {
                        copyToClipboard(ctx, party.roomId.uppercase(), "Room code copied")
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    party.roomId.uppercase(),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                )
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = TextDim, modifier = Modifier.size(18.dp))
            }
        }

        // Action Buttons: Copy link & Share
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardBg)
                        .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                        .clickable { copyToClipboard(ctx, inviteUrl, "Invite link copied") }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.ContentCopy, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy link", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardBg)
                        .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                        .clickable {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join my watch party on Zenkai: $inviteUrl")
                            }
                            ctx.startActivity(Intent.createChooser(intent, "Share Watch Party"))
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Reactions & Mic Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (micActive) Color.White else CardBg)
                        .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                        .clickable { onToggleMic() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (micActive) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = "Mic",
                        tint = if (micActive) Color.Black else TextDim,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (micActive) "Mic on" else "Mic",
                        color = if (micActive) Color.Black else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(EMOJIS) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardBg)
                                .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                                .clickable { party.sendReaction(emoji) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 16.sp)
                        }
                    }
                }
            }
        }

        // Host control toggle (Only I can control playback)
        if (party.isHost) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Only I can control playback",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = hostOnly,
                        onCheckedChange = party::setHostOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color.White.copy(alpha = 0.9f),
                            uncheckedThumbColor = TextDim,
                            uncheckedTrackColor = Color(0xFF222226),
                        )
                    )
                }
            }
        }

        // Members Section Header
        item {
            Text(
                "MEMBERS (${peers.size})",
                color = TextDim,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        // Member Cards List
        items(peers) { peer ->
            val isMe = peer.peerId == party.room.peerId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBg)
                    .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(peer.avatar, peer.displayName, 34)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                            text = peer.displayName,
                            effectId = peer.effectId,
                            fontId = peer.fontId,
                            colorId = peer.colorId,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isMe) {
                            Spacer(Modifier.width(6.dp))
                            Text("you", color = TextDim, fontSize = 11.sp)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            if (peer.isHost) "Host" else "Guest",
                            color = TextDim,
                            fontSize = 11.sp,
                        )
                        if (peer.isMicActive) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x2234D399))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text("Speaking", color = Color(0xFF34D399), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (peer.isMicActive) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Mic active",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (!isMe) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (peer.isLocallyMuted) Color(0x33E11D48) else Color(0xFF1F1F25))
                            .clickable { party.toggleMutePeer(peer.peerId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (peer.isLocallyMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = if (peer.isLocallyMuted) "Unmute peer" else "Mute peer",
                            tint = if (peer.isLocallyMuted) RedAccent else Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        // Leave / End Party Button
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBg)
                    .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                    .clickable { onLeave() }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.ExitToApp, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (party.isHost) "End party" else "Leave party",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// ───────────────────────── Chat Tab ─────────────────────────

@Composable
private fun ChatTabContent(
    party: WatchPartyController,
    chat: List<WatchChatMessage>,
) {
    var messageText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(chat.size) {
        if (chat.isNotEmpty()) {
            listState.animateScrollToItem(chat.lastIndex)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Chat messages stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (chat.isEmpty()) {
                // Empty State exactly matching web
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1FEB3B5A)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, null, tint = RedAccent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("No messages yet", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Say hi or send a reaction. Everyone in the room sees it live.",
                        color = TextDim,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(chat) { msg ->
                        val isMe = msg.senderId == party.room.peerId
                        val bubbleShape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMe) 18.dp else 5.dp,
                            bottomEnd = if (isMe) 5.dp else 18.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            if (!isMe) {
                                Avatar(msg.avatar, msg.senderName, 28)
                                Spacer(Modifier.width(9.dp))
                            }
                            Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
                                if (!isMe) {
                                    com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                        text = msg.senderName,
                                        effectId = msg.effectId,
                                        fontId = msg.fontId,
                                        colorId = msg.colorId,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(bubbleShape)
                                        .background(
                                            if (isMe) {
                                                Brush.linearGradient(listOf(BubbleSelfGrey, Color(0xFF282B34)))
                                            } else {
                                                Brush.linearGradient(listOf(BubblePeerGrey, Color(0xFF17191E)))
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isMe) BorderLightGrey else BorderDark,
                                            bubbleShape,
                                        )
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        msg.text,
                                        color = Color(0xFFF3F4F6),
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Emoji reactions row & floating rounded dark-grey composer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CardBg)
                .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                items(EMOJIS) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(SurfaceGrey)
                            .border(1.dp, BorderDark, RoundedCornerShape(11.dp))
                            .clickable { party.sendReaction(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 15.sp)
                    }
                }
            }

            // Message input field + Send icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceGrey)
                        .border(1.dp, BorderDark, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (messageText.isEmpty()) {
                        Text("Message the room...", color = TextDim, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val t = messageText.trim()
                                if (t.isNotEmpty()) {
                                    party.sendChat(t)
                                    messageText = ""
                                }
                            }
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (messageText.isNotBlank()) Color(0xFFE5E7EB) else SurfaceGrey)
                        .border(
                            1.dp,
                            if (messageText.isNotBlank()) Color.Transparent else BorderDark,
                            CircleShape,
                        )
                        .clickable(enabled = messageText.isNotBlank()) {
                            party.sendChat(messageText.trim())
                            messageText = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = "Send",
                        tint = if (messageText.isNotBlank()) Color(0xFF111216) else TextDim,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// ───────────────────────── YouTube-Style Split Live Chat Panel (Inside CinePlayer) ─────────────────────────

@Composable
fun LiveStreamChatPanel(
    party: WatchPartyController,
    onOpenRoomSheet: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val peers by party.room.peers.collectAsState()
    val chat by party.chat.collectAsState()
    val micActive by party.room.micActive.collectAsState()
    val connStatus by party.room.status.collectAsState()
    val voiceError by party.room.voiceError.collectAsState()

    var messageText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var lastAutoScrolledSize by remember { mutableIntStateOf(0) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            party.setMicEnabled(true)
        } else {
            Toast.makeText(ctx, "Microphone permission is required for voice chat", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(voiceError) {
        if (!voiceError.isNullOrBlank()) {
            Toast.makeText(ctx, voiceError, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(chat.size) {
        if (chat.isNotEmpty()) {
            val isNearBottom = !listState.canScrollForward || lastAutoScrolledSize == 0
            val mineLast = chat.lastOrNull()?.senderId == party.room.peerId
            if (isNearBottom || mineLast) {
                listState.animateScrollToItem(chat.lastIndex)
            }
            lastAutoScrolledSize = chat.size
        }
    }

    val activeSpeakers = remember(peers) { peers.count { it.isMicActive } }
    val panelShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .shadow(14.dp, panelShape)
            .clip(panelShape)
            .background(Color(0xF5121317))
            .border(width = 1.dp, color = BorderDark, shape = panelShape)
            .imePadding(),
    ) {
        // ── Rounded Dark-Grey Header ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardBg)
                .border(width = 0.8.dp, color = Color(0xFF262830), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                Modifier
                    .size(7.5.dp)
                    .clip(CircleShape)
                    .background(if (connStatus == ConnectionStatus.P2P) Color(0xFF34D399) else Color(0xFFA1A1AA))
            )
            Text(
                "LIVE CHAT",
                color = Color(0xFFF4F4F6),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.9.sp,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceGrey)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    "${peers.size}",
                    color = Color(0xFFD4D4DB),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.weight(1f))

            // Quick Mic Toggle directly in split chat header
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            micActive -> Color(0xFF1F3B2E)
                            activeSpeakers > 0 -> Color(0xFF23302B)
                            else -> SurfaceGrey
                        }
                    )
                    .border(
                        1.dp,
                        if (micActive) Color(0xFF34D399) else BorderDark,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        if (micActive) {
                            party.setMicEnabled(false)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) party.setMicEnabled(true)
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    if (micActive) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = "Voice Mic",
                    tint = if (micActive) Color(0xFF6EE7B7) else Color(0xFFE4E4EA),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    if (micActive) "ON" else if (activeSpeakers > 0) "$activeSpeakers" else "Mic",
                    color = if (micActive) Color(0xFF6EE7B7) else Color(0xFFE4E4EA),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (onOpenRoomSheet != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(SurfaceGrey)
                        .border(0.8.dp, BorderDark, CircleShape)
                        .clickable { onOpenRoomSheet() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Groups,
                        contentDescription = "Room Options",
                        tint = Color(0xFFE4E4EA),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SurfaceGrey)
                    .border(0.8.dp, BorderDark, CircleShape)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close Live Chat",
                    tint = Color(0xFFE4E4EA),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // ── Scrollable Live Messages Stream (Spacious dark-grey cards) ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (chat.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceGrey)
                            .border(1.dp, BorderDark, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            tint = Color(0xFFD4D4DC),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Live stream chat",
                        color = Color(0xFFF4F4F6),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Messages send over WebRTC P2P when connected, with WebSocket fallback.",
                        color = TextDim,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.5.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(chat, key = { it.id }) { msg ->
                        val isMe = msg.senderId == party.room.peerId
                        val msgTime = remember(msg.timestamp) {
                            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestamp))
                        }
                        val bubbleShape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isMe) 16.dp else 5.dp,
                            bottomEnd = if (isMe) 5.dp else 16.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            if (!isMe) {
                                Avatar(msg.avatar, msg.senderName, 26)
                                Spacer(Modifier.width(8.dp))
                            }
                            Column(
                                modifier = Modifier.weight(1f, fill = false),
                                horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (!isMe) {
                                        com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                            text = msg.senderName,
                                            effectId = msg.effectId,
                                            fontId = msg.fontId,
                                            colorId = msg.colorId,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else {
                                        Text("You", color = Color(0xFFB8BCC8), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(msgTime, color = TextDim.copy(alpha = 0.8f), fontSize = 9.5.sp)
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(bubbleShape)
                                        .background(
                                            if (isMe) {
                                                Brush.linearGradient(listOf(BubbleSelfGrey, Color(0xFF282B34)))
                                            } else {
                                                Brush.linearGradient(listOf(BubblePeerGrey, Color(0xFF17191E)))
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isMe) BorderLightGrey else BorderDark,
                                            bubbleShape
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        msg.text,
                                        color = Color(0xFFF4F4F6),
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Quick Reactions + Rounded Dark-Grey Composer Dock ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CardBg)
                .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(EMOJIS) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceGrey)
                            .border(0.8.dp, BorderDark, RoundedCornerShape(10.dp))
                            .clickable { party.sendReaction(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, fontSize = 14.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceGrey)
                        .border(1.dp, if (messageText.isNotBlank()) BorderLightGrey else BorderDark, RoundedCornerShape(20.dp))
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (messageText.isEmpty()) {
                        Text("Write a message...", color = TextDim, fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = messageText,
                        onValueChange = { if (it.length <= 300) messageText = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(Color.White),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val t = messageText.trim()
                                if (t.isNotEmpty()) {
                                    party.sendChat(t)
                                    messageText = ""
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (messageText.isNotBlank()) Color(0xFFE5E7EB) else SurfaceGrey)
                        .border(
                            1.dp,
                            if (messageText.isNotBlank()) Color.Transparent else BorderDark,
                            CircleShape
                        )
                        .clickable(enabled = messageText.isNotBlank()) {
                            val t = messageText.trim()
                            if (t.isNotEmpty()) {
                                party.sendChat(t)
                                messageText = ""
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = "Send",
                        tint = if (messageText.isNotBlank()) Color(0xFF111216) else TextDim,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

// ───────────────────────── Helpers ─────────────────────────

@Composable
private fun Avatar(url: String?, name: String, sizeDp: Int) {
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url, contentDescription = null,
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(Color(0xFF26262B)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1).uppercase(Locale.US),
                color = Color.White,
                fontSize = (sizeDp * 0.42f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun copyToClipboard(ctx: Context, text: String, toastMsg: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Zenkai", text))
    Toast.makeText(ctx, toastMsg, Toast.LENGTH_SHORT).show()
}

// ───────────────────────── Full Watch Party Hub Screen ─────────────────────────

data class PartyHostItem(
    val animeId: Int,
    val title: String,
    val episode: Int,
    val image: String?,
    val mediaType: String = "anime",
    val season: Int = 1,
)

@Composable
fun WatchPartyScreen(
    recent: List<PartyHostItem>,
    onBack: () -> Unit,
    onBrowse: () -> Unit,
    openPlayer: (Int, Int, String?) -> Unit,
    openMoviePlayer: ((id: Int, type: String, season: Int, episode: Int, roomId: String?) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAnimeOnly = com.nyyrox.aniverse.ui.theme.LocalAnimeOnlyMode.current
    val visibleRecent = remember(recent, isAnimeOnly) {
        if (isAnimeOnly) recent.filter { it.mediaType != "movie" && it.mediaType != "tv" } else recent
    }
    var inputCode by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Close,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "Watch Together",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            // Join Room with Code Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardBg)
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .padding(20.dp),
                ) {
                    Text("Join with Room Code", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Enter or paste the room code shared by your friend (e.g. ZK-TE5R6J)",
                        color = TextDim,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0C0C0F))
                                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inputCode.isEmpty()) {
                                Text("ZK-XXXXXX or invite URL", color = Color(0xFF55555C), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                            }
                            BasicTextField(
                                value = inputCode,
                                onValueChange = { inputCode = it.trim() },
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.5.sp,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                        }

                        // Paste button
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF222228))
                                .clickable {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty().trim()
                                    if (clip.isNotEmpty()) {
                                        inputCode = clip
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Paste", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (inputCode.length >= 3 && !isChecking) Color.White else Color(0xFF27272A))
                            .clickable(enabled = inputCode.length >= 3 && !isChecking) {
                                val rawInput = inputCode.trim()
                                isChecking = true
                                scope.launch {
                                    // 1. Try parsing if user pasted a full URL (anime or movie/tv)
                                    val uri = runCatching { android.net.Uri.parse(rawInput) }.getOrNull()
                                    val urlRoom = uri?.getQueryParameter("room")?.trim()?.lowercase()
                                    val segs = uri?.pathSegments.orEmpty()
                                    val moviesWatchIdx = segs.indexOf("movies").let { mIdx ->
                                        if (mIdx >= 0 && segs.getOrNull(mIdx + 1) == "watch") mIdx else -1
                                    }
                                    val urlMovieType = if (moviesWatchIdx >= 0) segs.getOrNull(moviesWatchIdx + 2)?.lowercase() else null
                                    val urlMovieId = if (moviesWatchIdx >= 0) segs.getOrNull(moviesWatchIdx + 3)?.toIntOrNull() else null
                                    val urlSeason = uri?.getQueryParameter("s")?.toIntOrNull() ?: 1
                                    val urlMovieEp = uri?.getQueryParameter("e")?.toIntOrNull() ?: 1

                                    val urlAnimeId = uri?.getQueryParameter("animeId")?.toIntOrNull()
                                        ?: uri?.pathSegments?.firstOrNull { it.all { c -> c.isDigit() } }?.toIntOrNull()
                                    val urlEp = uri?.getQueryParameter("ep")?.toIntOrNull() ?: 1

                                    val code = (urlRoom ?: RoomCodes.extract(rawInput)).lowercase()

                                    if (urlMovieType != null && (urlMovieType == "movie" || urlMovieType == "tv") && urlMovieId != null && code.isNotBlank() && openMoviePlayer != null) {
                                        isChecking = false
                                        openMoviePlayer(urlMovieId, urlMovieType, urlSeason, urlMovieEp, code)
                                        return@launch
                                    }

                                    if (urlAnimeId != null && urlAnimeId > 0 && code.isNotBlank()) {
                                        isChecking = false
                                        openPlayer(urlAnimeId, urlEp, code)
                                        return@launch
                                    }

                                    // 2. Fetch room record from Supabase
                                    val rec = WatchRoomRepository.getWatchRoom(code)
                                    isChecking = false
                                    val movieRef = rec?.let { MovieRooms.of(it) }
                                    if (movieRef != null && openMoviePlayer != null) {
                                        openMoviePlayer(movieRef.id, movieRef.type, movieRef.season, movieRef.episode, code)
                                    } else if (rec != null && rec.animeId > 0) {
                                        openPlayer(rec.animeId, rec.episode, code)
                                    } else {
                                        android.widget.Toast.makeText(
                                            ctx,
                                            "Room code '$code' not found or expired. Ask the host to share an invite link!",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text(
                                "Join Party",
                                color = if (inputCode.length >= 3) Color.Black else TextDim,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Host a Party Section
            item {
                Text(
                    "HOST A PARTY",
                    color = TextDim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }

            if (visibleRecent.isNotEmpty()) {
                item {
                    Text("Continue watching with friends:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                items(visibleRecent) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBg)
                            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                            .clickable {
                                if (item.mediaType == "movie" || item.mediaType == "tv") {
                                    openMoviePlayer?.invoke(item.animeId, item.mediaType, item.season, item.episode, null)
                                } else {
                                    openPlayer(item.animeId, item.episode, null)
                                }
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!item.image.isNullOrBlank()) {
                            AsyncImage(
                                model = item.image,
                                contentDescription = item.title,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 68.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF222228)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Groups, null, tint = TextDim, modifier = Modifier.size(20.dp))
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            val subText = when (item.mediaType) {
                                "movie" -> "Movie"
                                "tv" -> "Series · S${item.season} Ep ${item.episode}"
                                else -> "Episode ${item.episode}"
                            }
                            Text(
                                subText,
                                color = TextDim,
                                fontSize = 11.5.sp,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text("Host", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBg)
                        .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                        .clickable { onBrowse() }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Groups, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isAnimeOnly) "Browse Anime to Host" else "Browse Shows & Movies to Host",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
