package com.nyyrox.aniverse.party

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Kotlin twin of the channel half of webrtcWatchTogether.ts.
 * Speaks the Supabase Realtime (Phoenix, vsn 1.0.0) protocol directly, so it joins the same
 * `wt_room_<id>` channel as web: same presence key/meta, same broadcast events.
 *
 * Fixed connection handling:
 * 1. Uses non-expiring anonKey for realtime join to prevent token expiration disconnects.
 * 2. 15-second ping interval to prevent mobile NAT connection drop.
 * 3. Proper join_ref tracking.
 * 4. Automatic Host Handoff / Promotion when previous host leaves.
 */
class WatchTogetherRoom(
    rawRoomId: String,
    initialIsHost: Boolean,
    private val user: PartyUser,
    private val cfg: SupabaseConfig,
    private val scope: CoroutineScope,
) {
    val roomId: String = rawRoomId.trim().lowercase()
    var isHost: Boolean = initialIsHost
        private set

    var animeIdForLink: Int = 0
    var episodeForLink: Int = 1
    val peerId: String = user.id?.takeIf { it.isNotBlank() } ?: WtWire.newGuestPeerId()
    val status = MutableStateFlow(ConnectionStatus.CONNECTING)
    val peers = MutableStateFlow<List<PeerMember>>(emptyList())

    /** guests only accept sync from the host while this is true (same rule as web) */
    @Volatile var hostOnlyControl = true

    var onSync: ((SyncPayload) -> Unit)? = null
    var onChat: ((WatchChatMessage) -> Unit)? = null
    var onReaction: ((WatchReaction) -> Unit)? = null
    var onHostPromoted: (() -> Unit)? = null

    private val topic = "realtime:${WtProtocol.channelName(roomId)}"
    private val http = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var ws: WebSocket? = null
    private var beat: Job? = null
    private var destroyed = false
    private var refN = 0
    private var joinRef: String? = null
    private var hasTracked = false
    private val presence = LinkedHashMap<String, JSONObject>()

    init {
        publishPeers()
    }

    fun connect() {
        if (destroyed) return
        status.value = ConnectionStatus.CONNECTING
        val base = cfg.url.trimEnd('/').replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val req = Request.Builder()
            .url("$base/realtime/v1/websocket?apikey=${cfg.anonKey}&vsn=2.0.0")
            .build()
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                ws = webSocket
                scope.launch { join() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch { handle(text) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                android.util.Log.e("WatchTogetherRoom", "WS failure: ${t.message}")
                lost(webSocket)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                android.util.Log.d("WatchTogetherRoom", "WS closed: $code $reason")
                lost(webSocket)
            }
        })
    }

    private fun lost(socket: WebSocket) {
        scope.launch {
            if (socket !== ws || destroyed) return@launch
            beat?.cancel()
            status.value = ConnectionStatus.DISCONNECTED
            delay(2_000)
            if (!destroyed && socket === ws) connect()
        }
    }

    private fun push(event: String, payload: JSONObject, topicName: String = topic) {
        val ref = (++refN).toString()
        val frame = org.json.JSONArray().apply {
            put(if (topicName == topic) (joinRef ?: org.json.JSONObject.NULL) else org.json.JSONObject.NULL)
            put(ref)
            put(topicName)
            put(event)
            put(payload)
        }
        ws?.send(frame.toString())
    }

    private fun join() {
        hasTracked = false
        val cfgJson = JSONObject()
            .put("broadcast", JSONObject().put("self", false).put("ack", false))
            .put("presence", JSONObject().put("key", peerId).put("enabled", true))
            .put("postgres_changes", org.json.JSONArray())
            .put("private", false)

        val ref = (++refN).toString()
        joinRef = ref

        val frame = org.json.JSONArray().apply {
            put(ref)
            put(ref)
            put(topic)
            put("phx_join")
            put(JSONObject().put("config", cfgJson).put("access_token", cfg.anonKey))
        }

        ws?.send(frame.toString())

        beat?.cancel()
        beat = scope.launch {
            while (isActive) {
                delay(25_000)
                val hbRef = (++refN).toString()
                val hbFrame = org.json.JSONArray().apply {
                    put(org.json.JSONObject.NULL)
                    put(hbRef)
                    put("phoenix")
                    put("heartbeat")
                    put(JSONObject())
                }
                ws?.send(hbFrame.toString())
            }
        }
    }

    private fun trackPresence() {
        push("presence", JSONObject()
            .put("type", "presence").put("event", "track")
            .put("payload", user.presenceJson(isHost)))
    }

    private fun handle(text: String) {
        val arr = try { org.json.JSONArray(text) } catch (_: Exception) { return }
        if (arr.length() < 5) return
        val refReceived = if (arr.isNull(1)) null else arr.optString(1)
        val msgTopic = arr.optString(2)
        val event = arr.optString(3)
        val payload = arr.optJSONObject(4) ?: JSONObject()

        if (msgTopic != topic) return

        when (event) {
            "phx_reply" -> {
                val st = payload.optString("status")
                if (st == "ok") {
                    if (refReceived == joinRef && !hasTracked) {
                        hasTracked = true
                        status.value = ConnectionStatus.CONNECTED
                        trackPresence()
                    }
                } else if (st == "error" && refReceived == joinRef) {
                    android.util.Log.e("WatchTogetherRoom", "Join rejected: $payload")
                    status.value = ConnectionStatus.DISCONNECTED
                }
            }

            "presence_state" -> {
                presence.clear()
                payload.keys().forEach { k -> firstMeta(payload.optJSONObject(k))?.let { presence[k] = it } }
                publishPeers()
                checkHostMigration()
            }

            "presence_diff" -> {
                payload.optJSONObject("leaves")?.keys()?.forEach { presence.remove(it) }
                payload.optJSONObject("joins")?.let { j ->
                    j.keys().forEach { k -> firstMeta(j.optJSONObject(k))?.let { presence[k] = it } }
                }
                publishPeers()
                checkHostMigration()
            }

            "broadcast" -> {
                val ev = payload.optString("event")
                val body = payload.optJSONObject("payload") ?: return
                when (ev) {
                    WtProtocol.EV_SYNC -> WtWire.parseIncomingSync(body)?.let { accept(it) }
                    WtProtocol.EV_CHAT -> onChat?.invoke(WatchChatMessage.fromJson(body))
                    WtProtocol.EV_REACTION -> onReaction?.invoke(WatchReaction.fromJson(body))
                    "host_promoted" -> {
                        val newHostPeerId = body.optString("peerId")
                        if (newHostPeerId == peerId && !isHost) {
                            becomeHost()
                        }
                    }
                }
            }
        }
    }

    private fun firstMeta(o: JSONObject?): JSONObject? = o?.optJSONArray("metas")?.optJSONObject(0)

    private fun accept(p: SyncPayload) {
        if (p.senderId == peerId) return
        if (hostOnlyControl && !isHost) {
            val sender = peers.value.firstOrNull { it.peerId == p.senderId }
            if (sender != null && !sender.isHost) {
                android.util.Log.d("WatchTogetherRoom", "Sync rejected: sender ${p.senderId} is not host")
                return
            }
        }
        android.util.Log.d("WatchTogetherRoom", "Sync accepted: ${p.type} pos=${p.currentTime} paused=${p.paused} from=${p.senderId}")
        onSync?.invoke(p)
    }

    private fun publishPeers() {
        val others = presence.filterKeys { it != peerId }.map { (k, v) -> WtWire.peerFromPresence(k, v) }
        val me = PeerMember(
            peerId = peerId, userId = user.id, username = user.username,
            displayName = user.displayName, avatar = user.avatar,
            effectId = user.effectId, fontId = user.fontId, colorId = user.colorId,
            isHost = isHost, p2pConnected = true,
        )
        peers.value = listOf(me) + others
    }

    /**
     * Automatic Host Promotion:
     * If the host leaves, the earliest joined remaining member takes over as the new host!
     */
    private fun checkHostMigration() {
        if (isHost) return
        val hasActiveHost = presence.values.any { it.optBoolean("isHost", false) }
        if (!hasActiveHost && presence.isNotEmpty()) {
            val allCandidates = (presence.entries.map { it.key to it.value.optLong("joinedAt", Long.MAX_VALUE) } + (peerId to System.currentTimeMillis()))
                .sortedWith(compareBy({ it.second }, { it.first }))
            if (allCandidates.firstOrNull()?.first == peerId) {
                becomeHost()
            }
        }
    }

    private fun becomeHost() {
        if (isHost) return
        isHost = true
        trackPresence()
        publishPeers()
        broadcast("host_promoted", JSONObject().put("peerId", peerId))
        onHostPromoted?.invoke()
    }

    private fun broadcast(event: String, body: JSONObject) = push(
        "broadcast",
        JSONObject().put("type", "broadcast").put("event", event).put("payload", body),
    )

    fun sendSync(p: SyncPayload) {
        if (hostOnlyControl && !isHost) return
        broadcast(WtProtocol.EV_SYNC, p.toWire())
    }

    fun sendChat(text: String): WatchChatMessage {
        val msg = WatchChatMessage.create(
            peerId, user.displayName, user.avatar, text,
            user.effectId, user.fontId, user.colorId
        )
        broadcast(WtProtocol.EV_CHAT, msg.toJson())
        return msg
    }

    fun sendReaction(emoji: String): WatchReaction {
        val r = WatchReaction.create(emoji, user.displayName, user.avatar)
        broadcast(WtProtocol.EV_REACTION, r.toJson())
        return r
    }

    fun destroy() {
        destroyed = true
        beat?.cancel()
        ws?.let {
            push("presence", JSONObject().put("type", "presence").put("event", "untrack"))
            push("phx_leave", JSONObject())
            it.close(1000, null)
        }
        ws = null
        status.value = ConnectionStatus.DISCONNECTED
    }
}
