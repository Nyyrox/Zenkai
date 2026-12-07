package com.nyyrox.aniverse.party

import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Wire-compatible port of the web Watch Together protocol
 * (webrtcWatchTogether.ts + watchRooms.ts + partySync.ts + share.ts).
 *
 * INTEROP NOTES (important, read before changing anything):
 *
 * 1. Web's broadcast fallback for SYNC is received by `handleIncomingData(payload)`, which switches on
 *    `data.kind`. Web sends the bare SyncPayload on `p2p:sync`, so web guests would ignore it.
 *    => Android therefore sends SYNC on `p2p:sync` WRAPPED as {kind:"SYNC", senderId, payload:{...}}.
 *       Web accepts that. Android accepts both wrapped and bare (see [WtWire.parseIncomingSync]).
 *    => CHAT / REACTION / VOICE_STATUS are sent BARE on their events (web hands the payload straight to the callback).
 *
 * 2. Web's host opens a WebRTC data channel to every peer and sends over broadcast only when no channel is open
 *    or fewer channels than peers exist. A room with 2+ web peers plus Android may therefore skip broadcast
 *    for Android. Room-level fix needs a real data channel on Android (org.webrtc) - handled in a later file.
 *
 * 3. Presence key == peerId == Supabase user id when signed in, else "peer_<random>".
 */

// ───────────────────────── constants ─────────────────────────

object WtProtocol {
    const val CHANNEL_PREFIX = "wt_room_"
    fun channelName(roomId: String) = "$CHANNEL_PREFIX${roomId.trim().lowercase()}"

    const val EV_SIGNAL_OFFER = "signal:offer"
    const val EV_SIGNAL_ANSWER = "signal:answer"
    const val EV_SIGNAL_ICE = "signal:ice"
    const val EV_SYNC = "p2p:sync"
    const val EV_CHAT = "p2p:chat"
    const val EV_REACTION = "p2p:reaction"
    const val EV_VOICE_STATUS = "p2p:voice_status"

    const val KIND_SYNC = "SYNC"
    const val KIND_CHAT = "CHAT"
    const val KIND_REACTION = "REACTION"
    const val KIND_VOICE_STATUS = "VOICE_STATUS"

    /** host playback sync heartbeat period */
    const val HEARTBEAT_MS = 3_000L

    /** Supabase REST keep-alive interval for watch_rooms active check (1 minute) */
    const val TOUCH_ROOM_MS = 60_000L

    /** a guest only corrects playback when drift is above this (seconds) or play/pause differs */
    const val DRIFT_THRESHOLD_SEC = 1.4

    /** rooms older than this without a host touch are expired */
    const val ROOM_TTL_MS = 30L * 60L * 1000L

    /** table name in Supabase */
    const val TABLE_WATCH_ROOMS = "watch_rooms"

    /** web origin used for invite links (matches window.location.origin on the site) */
    val WEB_ORIGIN: String get() = com.nyyrox.aniverse.BuildConfig.SITE_URL

    /** guest-side loop guard, same as web's isExternalAction window */
    const val EXTERNAL_ACTION_GUARD_MS = 180L

    val STUN_SERVERS = listOf(
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302",
        "stun:stun2.l.google.com:19302",
        "stun:stun3.l.google.com:19302",
    )
}

// ───────────────────────── models ─────────────────────────

enum class SyncType {
    PLAY, PAUSE, SEEK, HEARTBEAT,

    /** host state without a video position (embed servers) */
    STATE,
    CHANGE_EP, CHANGE_SHOW, CHANGE_SERVER, CHANGE_AUDIO, CHANGE_AUDIO_TRACK;

    companion object {
        fun parse(s: String?): SyncType? = entries.firstOrNull { it.name == s }
    }
}

enum class ConnectionStatus { CONNECTING, CONNECTED, P2P, DISCONNECTED }

data class AudioTrackRef(val label: String, val lang: String) {
    fun toJson(): JSONObject = JSONObject().put("label", label).put("lang", lang)

    companion object {
        fun fromJson(o: JSONObject?): AudioTrackRef? {
            if (o == null) return null
            return AudioTrackRef(o.optString("label", ""), o.optString("lang", ""))
        }
    }
}

data class SyncPayload(
    val type: SyncType,
    val currentTime: Double = 0.0,
    val paused: Boolean? = null,
    val episode: Int? = null,
    val animeId: Int? = null,
    val animeTitle: String? = null,
    val server: String? = null,
    /** "sub" | "dub" */
    val audio: String? = null,
    /** movies / TV: selected dub id */
    val dub: String? = null,
    val audioTrack: AudioTrackRef? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val senderId: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type.name)
        put("currentTime", currentTime)
        paused?.let { put("paused", it) }
        episode?.let { put("episode", it) }
        animeId?.let { put("animeId", it) }
        animeTitle?.let { put("animeTitle", it) }
        server?.let { put("server", it) }
        audio?.let { put("audio", it) }
        dub?.let { put("dub", it) }
        audioTrack?.let { put("audioTrack", it.toJson()) }
        put("timestamp", timestamp)
        put("senderId", senderId)
    }

    /** the envelope web's handleIncomingData expects */
    fun toWire(): JSONObject = JSONObject()
        .put("kind", WtProtocol.KIND_SYNC)
        .put("senderId", senderId)
        .put("payload", toJson())

    companion object {
        fun fromJson(o: JSONObject): SyncPayload? {
            val type = SyncType.parse(o.optString("type")) ?: return null
            return SyncPayload(
                type = type,
                currentTime = o.optDouble("currentTime", 0.0).let { if (it.isNaN()) 0.0 else it },
                paused = if (o.has("paused") && !o.isNull("paused")) o.optBoolean("paused") else null,
                episode = if (o.has("episode") && !o.isNull("episode")) o.optInt("episode") else null,
                animeId = if (o.has("animeId") && !o.isNull("animeId")) o.optInt("animeId") else null,
                animeTitle = o.optStringOrNull("animeTitle"),
                server = o.optStringOrNull("server"),
                audio = o.optStringOrNull("audio"),
                dub = o.optStringOrNull("dub"),
                audioTrack = AudioTrackRef.fromJson(o.optJSONObject("audioTrack")),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                senderId = o.optString("senderId", ""),
            )
        }
    }
}

/** what the host's heartbeat says everyone should be on */
data class HostState(
    val episode: Int?,
    val server: String?,
    val audio: String?,
    val dub: String? = null,
    val audioTrack: AudioTrackRef? = null,
    val isMultiAudioStream: Boolean = false,
    val isLoadingStream: Boolean = false,
)

data class PeerMember(
    val peerId: String,
    val userId: String? = null,
    val username: String,
    val displayName: String,
    val avatar: String? = null,
    val effectId: String? = null,
    val fontId: String? = null,
    val colorId: String? = null,
    val isHost: Boolean = false,
    val p2pConnected: Boolean = false,
    val latencyMs: Int? = null,
    val isMicActive: Boolean = false,
    val isLocallyMuted: Boolean = false,
)

data class WatchChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val avatar: String?,
    val text: String,
    val effectId: String? = null,
    val fontId: String? = null,
    val colorId: String? = null,
    val timestamp: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("senderId", senderId)
        put("senderName", senderName)
        put("avatar", avatar ?: JSONObject.NULL)
        put("text", text)
        effectId?.let { put("effectId", it) }
        fontId?.let { put("fontId", it) }
        colorId?.let { put("colorId", it) }
        put("timestamp", timestamp)
    }

    companion object {
        fun fromJson(o: JSONObject) = WatchChatMessage(
            id = o.optString("id", ""),
            senderId = o.optString("senderId", ""),
            senderName = o.optString("senderName", "Otaku"),
            avatar = o.optStringOrNull("avatar"),
            text = o.optString("text", ""),
            effectId = o.optStringOrNull("effectId"),
            fontId = o.optStringOrNull("fontId"),
            colorId = o.optStringOrNull("colorId"),
            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
        )

        fun create(
            senderId: String,
            senderName: String,
            avatar: String?,
            text: String,
            effectId: String? = null,
            fontId: String? = null,
            colorId: String? = null
        ) = WatchChatMessage(
            id = "msg_${System.currentTimeMillis()}_${randomSuffix(4)}",
            senderId = senderId,
            senderName = senderName,
            avatar = avatar,
            text = text.trim(),
            effectId = effectId,
            fontId = fontId,
            colorId = colorId,
            timestamp = System.currentTimeMillis(),
        )
    }
}

data class WatchReaction(
    val id: String,
    val emoji: String,
    val senderName: String,
    val avatar: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("emoji", emoji)
        put("senderName", senderName)
        put("avatar", avatar ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject) = WatchReaction(
            id = o.optString("id", ""),
            emoji = o.optString("emoji", ""),
            senderName = o.optString("senderName", ""),
            avatar = o.optStringOrNull("avatar"),
        )

        fun create(emoji: String, senderName: String, avatar: String?) = WatchReaction(
            id = "rx_${System.currentTimeMillis()}_${randomSuffix(4)}",
            emoji = emoji,
            senderName = senderName,
            avatar = avatar,
        )
    }
}

/** the identity we put in presence (`channel.track(...)`) */
data class PartyUser(
    val id: String?,
    val username: String,
    val displayName: String,
    val avatar: String?,
    val effectId: String? = null,
    val fontId: String? = null,
    val colorId: String? = null,
) {
    fun presenceJson(isHost: Boolean): JSONObject = JSONObject().apply {
        put("userId", id ?: JSONObject.NULL)
        put("username", username)
        put("displayName", displayName)
        put("avatar", avatar ?: JSONObject.NULL)
        effectId?.let { put("effectId", it) }
        fontId?.let { put("fontId", it) }
        colorId?.let { put("colorId", it) }
        put("isHost", isHost)
        put("joinedAt", System.currentTimeMillis())
    }
}

// ───────────────────────── wire helpers ─────────────────────────

object WtWire {
    /**
     * Accepts a `p2p:sync` broadcast body in either shape:
     *  - wrapped  {kind:"SYNC", senderId, payload:{...}}  (Android, and web over the data channel)
     *  - bare     {type, currentTime, ..., senderId}      (web broadcast fallback)
     * Returns null for anything that is not a sync packet.
     */
    fun parseIncomingSync(body: JSONObject): SyncPayload? {
        val kind = body.optString("kind", "")
        return if (kind == WtProtocol.KIND_SYNC) {
            body.optJSONObject("payload")?.let { SyncPayload.fromJson(it) }
        } else if (kind.isEmpty() && body.has("type")) {
            SyncPayload.fromJson(body)
        } else null
    }

    /** `p2p:voice_status` body */
    fun voiceStatus(peerId: String, micActive: Boolean): JSONObject =
        JSONObject().put("peerId", peerId).put("micActive", micActive)

    /** presence entry -> PeerMember (mirrors web's presence sync handler) */
    fun peerFromPresence(key: String, p: JSONObject, existing: PeerMember? = null) = PeerMember(
        peerId = key,
        userId = p.optStringOrNull("userId"),
        username = p.optStringOrNull("username") ?: "User",
        displayName = p.optStringOrNull("displayName") ?: p.optStringOrNull("username") ?: "Otaku",
        avatar = p.optStringOrNull("avatar"),
        effectId = p.optStringOrNull("effectId") ?: existing?.effectId,
        fontId = p.optStringOrNull("fontId") ?: existing?.fontId,
        colorId = p.optStringOrNull("colorId") ?: existing?.colorId,
        isHost = p.optBoolean("isHost", false),
        p2pConnected = existing?.p2pConnected ?: false,
        latencyMs = existing?.latencyMs,
    )

    /** peerId for signed-out users, same shape as web */
    fun newGuestPeerId() = "peer_${randomSuffix(7)}"
}

// ───────────────────────── room record (Supabase `watch_rooms`) ─────────────────────────

data class WatchRoomRecord(
    val id: String,
    val hostId: String,
    val hostUsername: String,
    val hostDisplayName: String,
    val hostAvatar: String?,
    val animeId: Int,
    val animeTitle: String,
    val episode: Int,
    val server: String,
    val audio: String,
    val hostOnlyControl: Boolean,
    val createdAt: String?,
    val updatedAt: String?,
) {
    /** body for upsert, same columns as web's createWatchRoom */
    fun toUpsertJson(updatedAtIso: String): JSONObject = JSONObject().apply {
        put("id", id)
        put("host_id", hostId)
        put("host_username", hostUsername)
        put("host_display_name", hostDisplayName)
        put("host_avatar", hostAvatar ?: JSONObject.NULL)
        put("anime_id", animeId)
        put("anime_title", animeTitle)
        put("episode", episode)
        put("server", server)
        put("audio", audio)
        put("host_only_control", hostOnlyControl)
        put("updated_at", updatedAtIso)
    }

    companion object {
        fun fromJson(o: JSONObject) = WatchRoomRecord(
            id = o.optString("id"),
            hostId = o.optString("host_id"),
            hostUsername = o.optString("host_username"),
            hostDisplayName = o.optString("host_display_name"),
            hostAvatar = o.optStringOrNull("host_avatar"),
            animeId = o.optInt("anime_id"),
            animeTitle = o.optString("anime_title"),
            episode = o.optInt("episode", 1),
            server = o.optString("server"),
            audio = o.optString("audio", "sub"),
            hostOnlyControl = o.optBoolean("host_only_control", true),
            createdAt = o.optStringOrNull("created_at"),
            updatedAt = o.optStringOrNull("updated_at"),
        )
    }
}

// ───────────────────────── movies / TV rooms (reuse anime columns) ─────────────────────────

/** anime_id = TMDB id, episode = season * 10000 + episode, server = "tmdb:<movie|tv>:<provider>" */
data class MovieRoomRef(val type: String, val id: Int, val provider: String, val season: Int, val episode: Int)

object MovieRooms {
    fun packEp(season: Int, episode: Int) = season * 10_000 + episode

    fun unpackEp(n: Int): Pair<Int, Int> =
        if (n >= 10_000) (n / 10_000) to (n % 10_000) else 1 to n

    fun serverTag(type: String, provider: String) = "tmdb:$type:$provider"

    private val tagRegex = Regex("^tmdb:(movie|tv):(.*)$")

    fun of(server: String?, animeId: Int, episode: Int): MovieRoomRef? {
        val m = tagRegex.find(server ?: "") ?: return null
        val (s, e) = unpackEp(episode)
        return MovieRoomRef(m.groupValues[1], animeId, m.groupValues[2], s, e)
    }

    fun of(r: WatchRoomRecord) = of(r.server, r.animeId, r.episode)
}

// ───────────────────────── room codes + invite links ─────────────────────────

object RoomCodes {
    private const val ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz"

    /** "zk-" + 6 chars, same alphabet as web */
    fun generate(): String {
        val sb = StringBuilder("zk-")
        repeat(6) { sb.append(ALPHABET.random()) }
        return sb.toString()
    }

    private val roomParam = Regex("[?&]room=([a-zA-Z0-9_-]+)", RegexOption.IGNORE_CASE)

    /** accepts a bare code or a full invite link */
    fun extract(raw: String): String {
        val t = raw.trim()
        roomParam.find(t)?.let { return it.groupValues[1].lowercase() }
        return t.lowercase().replace(Regex("[^a-z0-9_-]"), "").take(12)
    }

    /** from a deep link / App Link Uri string: returns the room code or null */
    fun fromLink(url: String?): String? =
        url?.let { roomParam.find(it)?.groupValues?.get(1)?.lowercase() }
}

object PartyLinks {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** same shape as web's partyShareUrl */
    fun invite(
        animeId: Int,
        ep: Int,
        room: String,
        host: String,
        title: String,
        pfp: String? = null,
    ): String {
        val q = StringBuilder()
            .append("ep=").append(ep)
            .append("&room=").append(enc(room))
            .append("&host=").append(enc(host.take(40)))
            .append("&t=").append(enc(title.take(120)))
        if (pfp != null && Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(pfp)) {
            q.append("&pfp=").append(enc(pfp))
        }
        return "${WtProtocol.WEB_ORIGIN}/watch/$animeId?$q"
    }

    /** movie / TV room path on web, used when the APK has to hand a movie room to the browser */
    fun movieRoomUrl(ref: MovieRoomRef, room: String): String {
        val q = StringBuilder("room=${enc(room)}&s=${ref.season}&e=${ref.episode}")
        if (ref.provider.isNotEmpty()) q.append("&p=").append(enc(ref.provider))
        return "${WtProtocol.WEB_ORIGIN}/movies/watch/${ref.type}/${ref.id}?$q"
    }

    /** invite link for movies / TV shows */
    fun movieInvite(
        ref: MovieRoomRef,
        room: String,
        host: String,
        title: String,
        pfp: String? = null,
    ): String {
        val q = StringBuilder()
            .append("room=").append(enc(room))
            .append("&s=").append(ref.season)
            .append("&e=").append(ref.episode)
            .append("&host=").append(enc(host.take(40)))
            .append("&t=").append(enc(title.take(120)))
        if (ref.provider.isNotEmpty()) q.append("&p=").append(enc(ref.provider))
        if (pfp != null && Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(pfp)) {
            q.append("&pfp=").append(enc(pfp))
        }
        return "${WtProtocol.WEB_ORIGIN}/movies/watch/${ref.type}/${ref.id}?$q"
    }
}

// ───────────────────────── guest sync helpers (partySync.ts + guest logic) ─────────────────────────

/**
 * Guest-side drift check. Feed it a signature of what differs from the host ("" = in sync).
 * Returns true when the same difference was seen on two heartbeats in a row
 * (one is enough during the first 15s after joining).
 */
class DriftCheck {
    private val born = System.currentTimeMillis()
    private var last = ""
    private var n = 0

    fun check(sig: String): Boolean {
        if (sig.isEmpty()) {
            last = ""
            n = 0
            return false
        }
        n = if (sig == last) n + 1 else 1
        last = sig
        val need = if (System.currentTimeMillis() - born < 15_000L) 1 else 2
        if (n >= need) {
            n = 0
            return true
        }
        return false
    }
}

object PartySync {
    private fun norm(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]"), "")

    fun canonicalLang(raw: String?): String {
        val n = norm(raw)
        if (n.isEmpty() || n == "und") return ""
        return when {
            n == "en" || n == "eng" || n.startsWith("english") -> "en"
            n == "ja" || n == "jp" || n == "jpn" || n.startsWith("japanese") -> "ja"
            n == "hi" || n == "hin" || n.startsWith("hindi") -> "hi"
            n == "es" || n == "spa" || n.startsWith("spanish") -> "es"
            n == "fr" || n == "fre" || n == "fra" || n.startsWith("french") -> "fr"
            n == "de" || n == "ger" || n == "deu" || n.startsWith("german") -> "de"
            n == "pt" || n == "por" || n.startsWith("portuguese") -> "pt"
            n == "ko" || n == "kor" || n.startsWith("korean") -> "ko"
            n == "zh" || n == "chi" || n == "zho" || n.startsWith("chinese") || n.startsWith("mandarin") -> "zh"
            n == "ta" || n == "tam" || n.startsWith("tamil") -> "ta"
            n == "te" || n == "tel" || n.startsWith("telugu") -> "te"
            else -> n
        }
    }

    /** Infers "sub" or "dub" from an audio track's language code or label, or null for non-Japanese/English dubs/tracks. */
    fun inferAudioModeFromTrack(track: AudioTrackRef?): String? {
        if (track == null) return null
        val lang = canonicalLang(track.lang)
        val lbl = track.label.lowercase()
        return when {
            lang == "ja" || lbl.contains("native") || lbl.contains("japanese") || lbl.contains("original") || lbl.contains("(sub)") -> "sub"
            lang == "en" || lbl.contains("english") || lbl.contains("(dub)") || lbl.endsWith(" dub") -> "dub"
            else -> null
        }
    }

    /** two audio renditions are the same when canonical language or label matches */
    fun sameTrack(a: AudioTrackRef?, b: AudioTrackRef?): Boolean {
        if (a == null || b == null) return true
        val la = canonicalLang(a.lang)
        val lb = canonicalLang(b.lang)
        if (la.isNotEmpty() && lb.isNotEmpty() && la == lb) return true
        val ba = norm(a.label)
        val bb = norm(b.label)
        if (ba.isNotEmpty() && bb.isNotEmpty() && (ba == bb || ba.contains(bb) || bb.contains(ba))) return true
        val ma = inferAudioModeFromTrack(a)
        val mb = inferAudioModeFromTrack(b)
        if (ma != null && mb != null && la.isEmpty() != lb.isEmpty()) {
            return ma == mb
        }
        return false
    }

    /** where the host should be right now (seconds), compensating for packet age while playing */
    fun expectedPosition(p: SyncPayload, nowMs: Long = System.currentTimeMillis()): Double {
        val age = ((nowMs - p.timestamp).coerceAtLeast(0L)) / 1000.0
        return if (p.paused == true) p.currentTime else p.currentTime + age
    }

    /** true when a guest must seek / change play state to follow the host */
    fun needsCorrection(
        expectedSec: Double,
        localSec: Double,
        hostPaused: Boolean,
        localPaused: Boolean,
    ): Boolean = abs(expectedSec - localSec) > WtProtocol.DRIFT_THRESHOLD_SEC || hostPaused != localPaused
}

// ───────────────────────── small utils ─────────────────────────

private const val SUFFIX_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

internal fun randomSuffix(len: Int): String = buildString { repeat(len) { append(SUFFIX_ALPHABET.random()) } }

/** optString that treats missing and JSON null as null */
internal fun JSONObject.optStringOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
