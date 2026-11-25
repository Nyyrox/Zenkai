package com.nyyrox.aniverse.party

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.nyyrox.aniverse.player.PlayerPlaybackPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Glue between [WatchTogetherRoom] and the player screen.
 * Host: sends PLAY/PAUSE/SEEK, a heartbeat every 3s (with episode/server/audio), and keeps the DB row alive.
 * Guest: follows the host, corrects drift > 1.4s, and re-syncs episode/server/audio from heartbeats.
 * Free mode (hostOnly = false): everybody sends and everybody follows.
 * Supports Host Promotion: if the host leaves, the next joined member becomes host.
 */
class WatchPartyController private constructor(
    private val scope: CoroutineScope,
    val room: WatchTogetherRoom,
    private var record: WatchRoomRecord,
    private val current: () -> HostState,
) {
    val roomId get() = record.id
    val isHost get() = room.isHost
    val animeTitle get() = record.animeTitle
    val animeId get() = record.animeId
    val episode get() = record.episode
    val isPartyGuest get() = !isHost && hostOnly.value
    val hostOnly = MutableStateFlow(record.hostOnlyControl)
    val chat = MutableStateFlow<List<WatchChatMessage>>(emptyList())
    val reactions = MutableSharedFlow<WatchReaction>(extraBufferCapacity = 16)

    /** the screen applies remote changes through these; server is the sender's provider id */
    var onEpisode: (Int) -> Unit = {}
    var onServer: (String) -> Unit = {}
    var onDub: (Boolean) -> Unit = {}
    var onDubId: ((String) -> Unit)? = null

    private var player: ExoPlayer? = null
    private var externalUntil = 0L
    private var known = current()
    private val drift = DriftCheck()

    private val canSend get() = isHost || !hostOnly.value

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!external() && canSend) send(if (playWhenReady) SyncType.PLAY else SyncType.PAUSE)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK && !external() && canSend) send(SyncType.SEEK)
        }
    }

    init {
        room.hostOnlyControl = record.hostOnlyControl
        room.animeIdForLink = record.animeId
        room.episodeForLink = record.episode
        room.onChat = { m -> chat.value = (chat.value + m).takeLast(200) }
        room.onReaction = { r -> reactions.tryEmit(r) }
        room.onSync = ::receive
        room.onHostPromoted = {
            hostOnly.value = true
            persist {
                WatchRoomRepository.updateWatchRoom(
                    roomId = roomId,
                    hostId = WatchRoomRepository.myHostIdentifier(room.peerId),
                    hostOnlyControl = true
                )
            }
        }
        scope.launch {
            var lastTouchMs = System.currentTimeMillis()
            var beatTick = 0
            while (isActive) {
                delay(WtProtocol.HEARTBEAT_MS)
                beatTick++
                if (isHost) {
                    // When P2P DataChannels cover all peers, 3s heartbeats are free;
                    // when using Supabase Broadcast fallback, send heartbeat every 9s to save Realtime egress.
                    if (room.hasAllPeersP2P() || beatTick % 3 == 0) {
                        send(SyncType.HEARTBEAT, withState = true)
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastTouchMs >= WtProtocol.TOUCH_ROOM_MS) {
                        lastTouchMs = now
                        launch(Dispatchers.IO) { WatchRoomRepository.touchWatchRoom(roomId) }
                    }
                }
            }
        }
        room.connect()
    }

    // ── player binding ──

    fun bindPlayer(p: ExoPlayer?) {
        player?.removeListener(listener)
        player = p
        p?.addListener(listener)
    }

    private fun external() = System.currentTimeMillis() < externalUntil

    private inline fun asRemote(block: () -> Unit) {
        externalUntil = System.currentTimeMillis() + 400L
        block()
    }

    private fun send(type: SyncType, withState: Boolean = false) {
        val p = player ?: return
        val s = if (withState) current() else null
        room.sendSync(
            SyncPayload(
                type = type,
                currentTime = p.currentPosition / 1000.0,
                paused = !p.playWhenReady,
                episode = s?.episode, server = s?.server, audio = s?.audio, dub = s?.dub,
                senderId = room.peerId,
            )
        )
    }

    val initialServer get() = canonicalServerKey(record.server)
    val initialAudio get() = record.audio.lowercase()
    val initialEpisode get() = record.episode
    val movieRef: MovieRoomRef?
        get() = MovieRooms.of(record.server, record.animeId, known.episode ?: record.episode)
            ?: MovieRooms.of(known.server, record.animeId, known.episode ?: record.episode)
    val currentPackedEpisode: Int get() = known.episode ?: record.episode

    // ── local changes made on this device (call from the screen) ──

    fun localEpisode(ep: Int) {
        if (ep == known.episode) return
        known = known.copy(episode = ep)
        room.episodeForLink = ep
        if (!canSend) return
        room.sendSync(SyncPayload(SyncType.CHANGE_EP, episode = ep, senderId = room.peerId))
        persist { WatchRoomRepository.updateWatchRoom(roomId, episode = ep) }
    }

    fun localServer(id: String) {
        val canonical = canonicalServerKey(id)
        if (canonical.isBlank() || canonical == canonicalServerKey(known.server)) return
        known = known.copy(server = canonical)
        if (!canSend) return
        room.sendSync(SyncPayload(SyncType.CHANGE_SERVER, server = canonical, senderId = room.peerId))
        persist { WatchRoomRepository.updateWatchRoom(roomId, server = canonical) }
    }

    fun localAudio(dub: Boolean) {
        val a = if (dub) "dub" else "sub"
        if (a == known.audio?.lowercase()) return
        known = known.copy(audio = a)
        if (!canSend) return
        room.sendSync(SyncPayload(SyncType.CHANGE_AUDIO, audio = a, senderId = room.peerId))
        persist { WatchRoomRepository.updateWatchRoom(roomId, audio = a) }
    }

    fun localDub(dubId: String?) {
        val clean = dubId?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (clean == known.dub) return
        known = known.copy(dub = clean)
        if (!canSend) return
        room.sendSync(SyncPayload(SyncType.CHANGE_AUDIO, audio = known.audio ?: "dub", dub = clean, senderId = room.peerId))
    }

    fun setHostOnly(v: Boolean) {
        if (!isHost) return
        hostOnly.value = v
        room.hostOnlyControl = v
        persist { WatchRoomRepository.updateWatchRoom(roomId, hostOnlyControl = v) }
    }

    private fun persist(block: suspend () -> Unit) {
        scope.launch(Dispatchers.IO) { block() }
    }

    fun sendChat(text: String) {
        if (text.isBlank()) return
        chat.value = (chat.value + room.sendChat(text)).takeLast(200)
    }

    fun sendReaction(emoji: String) {
        reactions.tryEmit(room.sendReaction(emoji))
    }

    fun toggleMic(): Boolean = room.toggleMic()

    fun setMicEnabled(enabled: Boolean) = room.setMicEnabled(enabled)

    fun toggleMutePeer(peerId: String): Boolean = room.toggleMutePeer(peerId)

    // ── remote packets ──

    private fun receive(p: SyncPayload) {
        scope.launch(Dispatchers.Main) {
            when (p.type) {
                SyncType.CHANGE_EP -> p.episode?.let { if (it != known.episode) applyEpisode(it) }
                SyncType.CHANGE_SERVER -> p.server?.let {
                    val srv = canonicalServerKey(it)
                    if (srv != canonicalServerKey(known.server)) applyServer(srv)
                }
                SyncType.CHANGE_AUDIO -> {
                    p.audio?.let {
                        val aud = it.lowercase()
                        if (aud != known.audio?.lowercase()) applyAudio(aud)
                    }
                    p.dub?.takeIf { it.isNotBlank() }?.let { d ->
                        if (d != known.dub) applyDubId(d)
                    }
                }
                SyncType.CHANGE_SHOW, SyncType.CHANGE_AUDIO_TRACK -> Unit
                SyncType.HEARTBEAT, SyncType.STATE -> {
                    if (!followState(p)) playback(p)
                }
                else -> playback(p)
            }
        }
    }

    private fun applyEpisode(ep: Int) { known = known.copy(episode = ep); room.episodeForLink = ep; onEpisode(ep) }
    private fun applyServer(id: String) { val canonical = canonicalServerKey(id); known = known.copy(server = canonical); onServer(canonical) }
    private fun applyAudio(a: String) { val aud = a.lowercase(); known = known.copy(audio = aud); onDub(aud == "dub") }
    private fun applyDubId(d: String) { known = known.copy(dub = d); onDubId?.invoke(d) }

    /** true while the host is on a different episode/server/audio, so position is not worth correcting yet */
    private fun followState(p: SyncPayload): Boolean {
        val pEp = p.episode
        val pServer = canonicalServerKey(p.server)
        val pAudio = p.audio?.lowercase()
        val pDub = p.dub?.takeIf { it.isNotBlank() }
        val kServer = canonicalServerKey(known.server)
        val kAudio = known.audio?.lowercase()

        val epDiff = pEp != null && pEp != known.episode
        val srvDiff = pServer.isNotBlank() && pServer != kServer
        val audDiff = !pAudio.isNullOrBlank() && pAudio != kAudio
        val dubDiff = pDub != null && pDub != known.dub

        val diff = listOfNotNull(
            if (epDiff) "e$pEp" else null,
            if (srvDiff) "s$pServer" else null,
            if (audDiff) "a$pAudio" else null,
            if (dubDiff) "d$pDub" else null
        ).joinToString("|")

        if (diff.isNotEmpty() && drift.check(diff)) {
            if (epDiff) applyEpisode(pEp!!)
            if (srvDiff) applyServer(pServer)
            if (audDiff) applyAudio(pAudio!!)
            if (dubDiff) applyDubId(pDub!!)
        }
        // ONLY block playback sync while host is loading a different episode!
        // Server or audio differences must NEVER prevent time/playback synchronization.
        return epDiff
    }

    private fun playback(p: SyncPayload) {
        val pl = player ?: return
        if (p.type == SyncType.STATE && p.currentTime <= 0.0) return
        val hostPaused = p.paused ?: (p.type == SyncType.PAUSE)
        val expected = PartySync.expectedPosition(p.copy(paused = hostPaused))
        val local = pl.currentPosition / 1000.0
        val localPaused = !pl.playWhenReady
        val fix = when (p.type) {
            SyncType.SEEK, SyncType.PLAY, SyncType.PAUSE -> true
            else -> PartySync.needsCorrection(expected, local, hostPaused, localPaused)
        }
        if (!fix) return
        asRemote {
            if (kotlin.math.abs(expected - local) > WtProtocol.DRIFT_THRESHOLD_SEC) {
                PlayerPlaybackPlugin.seekTo(pl, (expected * 1000).toLong())
            }
            if (hostPaused != localPaused) pl.playWhenReady = !hostPaused
        }
    }

    fun destroy() {
        bindPlayer(null)
        room.destroy()
    }

    companion object {
        fun canonicalServerKey(server: String?): String {
            if (server.isNullOrBlank()) return ""
            val s = server.lowercase().trim()
            return when {
                s.contains("flixcloud") || s == "hd-1" -> "flixcloud"
                s.contains("vidstream") || s == "hd-3" -> "vidstream"
                s.contains("megaplay") || s == "hd-2" -> "megaplay"
                s.contains("acdn") || s.contains("salt") -> "acdn"
                else -> s
            }
        }

        /** guest: join an existing room with fallback */
        suspend fun join(
            scope: CoroutineScope,
            cfg: SupabaseConfig,
            user: PartyUser,
            roomId: String,
            animeId: Int? = null,
            current: () -> HostState,
        ): WatchPartyController {
            val cleanRoomId = roomId.trim().lowercase()
            val fetched = WatchRoomRepository.getWatchRoom(cleanRoomId)
            val s = current()
            val fallbackAnimeId = animeId ?: s.episode ?: 0
            val rec = fetched ?: WatchRoomRecord(
                id = cleanRoomId,
                hostId = "",
                hostUsername = "Host",
                hostDisplayName = "Host",
                hostAvatar = null,
                animeId = fallbackAnimeId,
                animeTitle = "",
                episode = s.episode ?: 1,
                server = s.server.orEmpty(),
                audio = s.audio ?: "sub",
                hostOnlyControl = true,
                createdAt = null,
                updatedAt = null
            )
            val host = fetched?.let { WatchRoomRepository.isUserRoomHost(it, user.id) } ?: false
            return WatchPartyController(scope, WatchTogetherRoom(rec.id, host, user, cfg, scope), rec, current)
        }

        /** host: create a fresh room for what is playing now */
        suspend fun host(
            scope: CoroutineScope, cfg: SupabaseConfig, user: PartyUser,
            animeId: Int, animeTitle: String, current: () -> HostState,
        ): WatchPartyController? {
            val s = current()
            val rec = WatchRoomRepository.createWatchRoom(
                roomId = RoomCodes.generate(),
                hostId = WatchRoomRepository.myHostIdentifier(user.id),
                hostUsername = user.username,
                hostDisplayName = user.displayName,
                hostAvatar = user.avatar,
                animeId = animeId,
                animeTitle = animeTitle,
                episode = s.episode ?: 1,
                server = s.server.orEmpty(),
                audio = s.audio ?: "sub",
            ) ?: return null
            return WatchPartyController(scope, WatchTogetherRoom(rec.id, true, user, cfg, scope), rec, current)
        }
    }
}
