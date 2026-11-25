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
    val targetAudioTrack = MutableStateFlow<AudioTrackRef?>(null)

    /** the screen applies remote changes through these; server is the sender's provider id */
    var onEpisode: (Int) -> Unit = {}
    var onServer: (String) -> Unit = {}
    var onDub: (Boolean) -> Unit = {}
    var onDubId: ((String) -> Unit)? = null
    var onAudioTrack: (AudioTrackRef) -> Unit = {}

    private var player: ExoPlayer? = null
    private var externalUntil = 0L
    private var known = current()
    private var authoritativeHost: HostState? = if (!isHost) {
        HostState(
            episode = record.episode,
            server = canonicalServerKey(record.server).takeIf { it.isNotBlank() },
            audio = record.audio.lowercase().takeIf { it.isNotBlank() },
        )
    } else null
    private var lastSentAudioTrack: AudioTrackRef? = null
    private var lastEpDispatchMs = 0L
    private var lastSrvDispatchMs = 0L
    private var lastAudDispatchMs = 0L
    private var lastDubDispatchMs = 0L
    private var lastTrkDispatchMs = 0L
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
            var verifyTick = 0
            while (isActive) {
                delay(WtProtocol.HEARTBEAT_MS)
                beatTick++
                verifyTick++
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
                } else {
                    // Periodically verify actual loaded player server & audio match the host after async loads settle
                    authoritativeHost?.let { hostTarget ->
                        launch(Dispatchers.Main) {
                            verifyAndReconcile(hostTarget, forceImmediate = (verifyTick % 2 == 0))
                        }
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
                episode = s?.episode,
                server = s?.server?.let { canonicalServerKey(it) },
                audio = s?.audio,
                dub = s?.dub,
                audioTrack = s?.audioTrack,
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

    fun localAudioTrack(track: AudioTrackRef?) {
        if (track == null || (track.label.isBlank() && track.lang.isBlank())) return
        if (PartySync.sameTrack(lastSentAudioTrack, track) && known.audioTrack != null) return
        lastSentAudioTrack = track
        val inferred = PartySync.inferAudioModeFromTrack(track)
        known = known.copy(audioTrack = track, audio = inferred ?: known.audio)
        if (!canSend) return
        val audioStr = inferred ?: current().audio
        room.sendSync(
            SyncPayload(
                type = SyncType.CHANGE_AUDIO_TRACK,
                audio = audioStr,
                audioTrack = track,
                senderId = room.peerId,
            )
        )
        if (inferred != null && inferred != record.audio.lowercase()) {
            persist { WatchRoomRepository.updateWatchRoom(roomId, audio = inferred) }
        }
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
                SyncType.CHANGE_EP -> p.episode?.let { ep ->
                    authoritativeHost = (authoritativeHost ?: current()).copy(episode = ep)
                    if (ep != current().episode) applyEpisode(ep)
                }
                SyncType.CHANGE_SERVER -> p.server?.let { raw ->
                    val srv = canonicalServerKey(raw)
                    if (srv.isNotBlank()) {
                        authoritativeHost = (authoritativeHost ?: current()).copy(server = srv)
                        if (srv != canonicalServerKey(current().server)) applyServer(srv)
                    }
                }
                SyncType.CHANGE_AUDIO -> {
                    val aud = p.audio?.lowercase()?.takeIf { it.isNotBlank() }
                    val dub = p.dub?.takeIf { it.isNotBlank() }
                    authoritativeHost = (authoritativeHost ?: current()).copy(
                        audio = aud ?: authoritativeHost?.audio,
                        dub = dub ?: authoritativeHost?.dub,
                    )
                    if (aud != null && aud != current().audio?.lowercase()) applyAudio(aud)
                    if (dub != null && dub != current().dub) applyDubId(dub)
                }
                SyncType.CHANGE_AUDIO_TRACK -> p.audioTrack?.let { tr ->
                    val inferred = PartySync.inferAudioModeFromTrack(tr)
                    val targetAudio = p.audio?.lowercase()?.takeIf { it.isNotBlank() } ?: inferred
                    authoritativeHost = (authoritativeHost ?: current()).copy(
                        audioTrack = tr,
                        audio = targetAudio ?: authoritativeHost?.audio,
                    )
                    applyAudioTrack(tr)
                    val actual = current()
                    if (!actual.isMultiAudioStream && targetAudio != null && targetAudio != actual.audio?.lowercase()) {
                        applyAudio(targetAudio)
                    }
                }
                SyncType.CHANGE_SHOW -> Unit
                SyncType.HEARTBEAT, SyncType.STATE -> {
                    val existing = authoritativeHost
                    authoritativeHost = HostState(
                        episode = p.episode ?: existing?.episode,
                        server = p.server?.let { canonicalServerKey(it) }?.takeIf { it.isNotBlank() } ?: existing?.server,
                        audio = p.audio?.lowercase()?.takeIf { it.isNotBlank() } ?: existing?.audio,
                        dub = p.dub?.takeIf { it.isNotBlank() } ?: existing?.dub,
                        audioTrack = p.audioTrack ?: existing?.audioTrack,
                    )
                    if (!followState(p)) playback(p)
                }
                else -> playback(p)
            }
        }
    }

    private fun applyEpisode(ep: Int) {
        lastEpDispatchMs = System.currentTimeMillis()
        known = known.copy(episode = ep)
        room.episodeForLink = ep
        onEpisode(ep)
    }

    private fun applyServer(id: String) {
        val canonical = canonicalServerKey(id)
        lastSrvDispatchMs = System.currentTimeMillis()
        known = known.copy(server = canonical)
        onServer(canonical)
    }

    private fun applyAudio(a: String) {
        val aud = a.lowercase()
        lastAudDispatchMs = System.currentTimeMillis()
        known = known.copy(audio = aud)
        onDub(aud == "dub")
    }

    private fun applyDubId(d: String) {
        lastDubDispatchMs = System.currentTimeMillis()
        known = known.copy(dub = d)
        onDubId?.invoke(d)
    }

    private fun applyAudioTrack(tr: AudioTrackRef) {
        lastTrkDispatchMs = System.currentTimeMillis()
        known = known.copy(audioTrack = tr)
        targetAudioTrack.value = tr
        onAudioTrack(tr)
    }

    /**
     * Checks live active player state against the authoritative host state (`authoritativeHost`).
     * Ensures server switches, external dub/MP4 audio switches, and single-HLS track switches settle and match.
     */
    private fun verifyAndReconcile(target: HostState, forceImmediate: Boolean = false) {
        if (isHost && hostOnly.value) return
        val actual = current()
        val now = System.currentTimeMillis()
        val cooldown = 5_000L

        // Let in-flight stream fetches finish (up to 15s) before re-triggering a switch
        if (actual.isLoadingStream && (now - lastSrvDispatchMs < 15_000L) && (now - lastAudDispatchMs < 15_000L)) {
            return
        }

        val hEp = target.episode
        if (hEp != null && hEp != actual.episode && (now - lastEpDispatchMs >= cooldown)) {
            applyEpisode(hEp)
            return
        }

        val hServer = canonicalServerKey(target.server)
        val aServer = canonicalServerKey(actual.server)
        if (hServer.isNotBlank() && hServer != aServer) {
            if (forceImmediate && now - lastSrvDispatchMs >= cooldown || now - lastSrvDispatchMs >= cooldown) {
                applyServer(hServer)
            }
            return
        }

        val hDub = target.dub?.takeIf { it.isNotBlank() }
        if (hDub != null && hDub != actual.dub && (now - lastDubDispatchMs >= cooldown)) {
            applyDubId(hDub)
        }

        val hTrack = target.audioTrack
        val hAudio = target.audio?.lowercase()?.takeIf { it.isNotBlank() }
            ?: PartySync.inferAudioModeFromTrack(hTrack)
        val aAudio = actual.audio?.lowercase()

        if (hTrack != null && (actual.isMultiAudioStream || actual.audioTrack != null)) {
            if (!PartySync.sameTrack(actual.audioTrack, hTrack) && (now - lastTrkDispatchMs >= 3_500L)) {
                applyAudioTrack(hTrack)
            }
        } else if (hAudio != null && hAudio != aAudio) {
            if (actual.isMultiAudioStream) {
                val synTrack = AudioTrackRef(
                    label = if (hAudio == "dub") "English" else "Japanese",
                    lang = if (hAudio == "dub") "en" else "ja"
                )
                if (!PartySync.sameTrack(actual.audioTrack, synTrack) && (now - lastTrkDispatchMs >= 3_500L)) {
                    applyAudioTrack(synTrack)
                }
            } else if (now - lastAudDispatchMs >= cooldown) {
                applyAudio(hAudio)
            }
        }
    }

    /** true while the host is on a different episode, so position is not worth correcting yet */
    private fun followState(p: SyncPayload): Boolean {
        val actual = current()
        val pEp = p.episode
        val pServer = canonicalServerKey(p.server)
        val pAudio = p.audio?.lowercase()?.takeIf { it.isNotBlank() } ?: PartySync.inferAudioModeFromTrack(p.audioTrack)
        val pDub = p.dub?.takeIf { it.isNotBlank() }
        val pTrack = p.audioTrack
        val aServer = canonicalServerKey(actual.server)
        val aAudio = actual.audio?.lowercase()

        val epDiff = pEp != null && pEp != actual.episode
        val srvDiff = pServer.isNotBlank() && pServer != aServer
        val dubDiff = pDub != null && pDub != actual.dub
        val trkDiff = !srvDiff && pTrack != null && (actual.isMultiAudioStream || actual.audioTrack != null) &&
            !PartySync.sameTrack(actual.audioTrack, pTrack)
        val audDiff = !pAudio.isNullOrBlank() && pAudio != aAudio &&
            (!actual.isMultiAudioStream || pTrack == null)

        val diff = listOfNotNull(
            if (epDiff) "e$pEp" else null,
            if (srvDiff) "s$pServer" else null,
            if (audDiff) "a$pAudio" else null,
            if (dubDiff) "d$pDub" else null,
            if (trkDiff) "t${pTrack?.lang}:${pTrack?.label}" else null
        ).joinToString("|")

        val now = System.currentTimeMillis()
        if (diff.isNotEmpty() && drift.check(diff)) {
            if (epDiff && now - lastEpDispatchMs >= 4_000L) applyEpisode(pEp!!)
            if (srvDiff && now - lastSrvDispatchMs >= 5_000L) applyServer(pServer)
            if (dubDiff && now - lastDubDispatchMs >= 5_000L) applyDubId(pDub!!)
            if (trkDiff && now - lastTrkDispatchMs >= 3_500L) {
                applyAudioTrack(pTrack!!)
            } else if (audDiff) {
                if (actual.isMultiAudioStream) {
                    val synTrack = AudioTrackRef(
                        label = if (pAudio == "dub") "English" else "Japanese",
                        lang = if (pAudio == "dub") "en" else "ja"
                    )
                    if (!PartySync.sameTrack(actual.audioTrack, synTrack) && now - lastTrkDispatchMs >= 3_500L) {
                        applyAudioTrack(synTrack)
                    }
                } else if (now - lastAudDispatchMs >= 5_000L) {
                    applyAudio(pAudio!!)
                }
            }
        }
        // ONLY block playback sync while host is loading a different episode!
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
                s == "hdhub4u" -> "hdhub4u"
                s == "moviesdrive" -> "moviesdrive"
                s == "bollyflix" -> "bollyflix"
                s == "rogmovies" -> "rogmovies"
                s == "moviebox" -> "moviebox"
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
