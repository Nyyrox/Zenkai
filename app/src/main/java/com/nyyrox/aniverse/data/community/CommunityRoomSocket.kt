package com.nyyrox.aniverse.data.community

import android.net.Uri
import android.util.Log
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.ui.screens.CmReaction
import com.nyyrox.aniverse.ui.screens.CommunityMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.math.min

data class RoomOnlineUser(
    val id: String,
    val username: String?,
    val displayName: String?,
    val avatarUrl: String?,
    val frame: String?,
    val nameColor: String?,
    val equippedTextEffect: String?,
    val level: Int,
    val isVerified: Boolean
)

data class RoomTypingUser(
    val id: String,
    val displayName: String,
    val avatarUrl: String?,
    val expiresAtMs: Long
)

data class PinnedRoomMessage(
    val id: String,
    val uid: String,
    val author: String,
    val text: String,
    val pinnedAt: Long,
    val pinnedBy: String?
)

class CommunityRoomSocket(
    private val scope: CoroutineScope,
    private val channelSlug: String,
    private val channelId: String,
    private val myUserIdProvider: () -> String?,
    private val tokenProvider: suspend (forceRefresh: Boolean) -> String?
) {
    companion object {
        private const val TAG = "CommunityRoomSocket"
        const val CHAT_WS_URL = "wss://zenkai-chat-worker.alammahfooz9276.workers.dev"
        private val cachedHistoryByChannel = java.util.concurrent.ConcurrentHashMap<String, List<CommunityMessage>>()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _messages = MutableStateFlow(cachedHistoryByChannel[channelSlug.lowercase()].orEmpty())
    val messages: StateFlow<List<CommunityMessage>> = _messages.asStateFlow()

    private val _pins = MutableStateFlow<List<PinnedRoomMessage>>(emptyList())
    val pins: StateFlow<List<PinnedRoomMessage>> = _pins.asStateFlow()

    private val _reactions = MutableStateFlow<Map<String, List<CmReaction>>>(emptyMap())
    val reactions: StateFlow<Map<String, List<CmReaction>>> = _reactions.asStateFlow()

    private val _onlineUsers = MutableStateFlow<List<RoomOnlineUser>>(emptyList())
    val onlineUsers: StateFlow<List<RoomOnlineUser>> = _onlineUsers.asStateFlow()

    private val _typingUsers = MutableStateFlow<List<RoomTypingUser>>(emptyList())
    val typingUsers: StateFlow<List<RoomTypingUser>> = _typingUsers.asStateFlow()

    private val _profiles = MutableStateFlow<Map<String, CloudProfile>>(emptyMap())
    val profiles: StateFlow<Map<String, CloudProfile>> = _profiles.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private var activeSocket: WebSocket? = null
    private var connectJob: Job? = null
    private var expireJob: Job? = null
    private var idleTypingJob: Job? = null
    private var lastTypingSentMs = 0L
    private var closed = false
    private var retryAttempt = 0
    @Volatile private var forceTokenRefresh = false
    @Volatile private var consecutiveAuthFailures = 0

    // Raw reactions map: msgId -> (emoji -> set of uids)
    private val rawReactions = mutableMapOf<String, MutableMap<String, MutableSet<String>>>()
    private val typingMap = mutableMapOf<String, RoomTypingUser>()

    init {
        startExpireTicker()
        connect(0L)
    }

    private fun startExpireTicker() {
        expireJob = scope.launch(Dispatchers.Default) {
            while (isActive && !closed) {
                delay(1000L)
                val now = System.currentTimeMillis()
                synchronized(typingMap) {
                    val removed = typingMap.entries.removeIf { it.value.expiresAtMs <= now }
                    if (removed) {
                        _typingUsers.value = typingMap.values.toList()
                    }
                }
            }
        }
    }

    private fun connect(delayMs: Long) {
        if (closed) return
        connectJob?.cancel()
        connectJob = scope.launch(Dispatchers.IO) {
            if (delayMs > 0L) delay(delayMs)
            if (closed) return@launch

            val useGuestFallback = consecutiveAuthFailures >= 2
            val token = if (useGuestFallback) {
                ""
            } else {
                try {
                    val refresh = forceTokenRefresh
                    forceTokenRefresh = false
                    tokenProvider(refresh)?.trim().orEmpty()
                } catch (_: Exception) {
                    ""
                }
            }
            if (closed) return@launch

            val query = if (token.isNotEmpty()) "?t=${Uri.encode(token)}" else ""
            val url = "$CHAT_WS_URL/ws/${Uri.encode(channelSlug)}$query"
            val sha = CommentsRepository.getApkSha256Hex()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
                .build()

            activeSocket?.cancel()
            activeSocket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (closed || webSocket !== activeSocket) return
                    retryAttempt = 0
                    consecutiveAuthFailures = 0
                    _isConnected.value = true
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (closed || webSocket !== activeSocket) return
                    handleIncoming(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (closed || webSocket !== activeSocket) return
                    _isConnected.value = false
                    _isLoading.value = false
                    scheduleReconnect()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (closed || webSocket !== activeSocket) return
                    Log.w(TAG, "WebSocket failure ($channelSlug, code=${response?.code}): ${t.message}")
                    if (response?.code == 401) {
                        forceTokenRefresh = true
                        consecutiveAuthFailures++
                    }
                    _isConnected.value = false
                    _isLoading.value = false
                    scheduleReconnect()
                }
            })
        }
    }

    private fun scheduleReconnect() {
        if (closed) return
        val backoff = min(1000L * (1L shl min(retryAttempt, 4)), 15_000L)
        retryAttempt++
        connect(backoff)
    }

    private fun handleIncoming(raw: String) {
        val obj = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return
        }
        when (obj.optString("t")) {
            "init" -> {
                val histArr = obj.optJSONArray("history") ?: JSONArray()
                val parsed = mutableListOf<CommunityMessage>()
                val profs = _profiles.value.toMutableMap()
                for (i in 0 until histArr.length()) {
                    val row = histArr.optJSONObject(i) ?: continue
                    val msg = rowToMessage(row)
                    parsed.add(msg)
                    row.optString("uid").takeIf { it.isNotBlank() }?.let { uid ->
                        profs[uid] = rowToProfile(row, uid)
                    }
                }

                val onlArr = obj.optJSONArray("online") ?: JSONArray()
                val onlineList = mutableListOf<RoomOnlineUser>()
                for (i in 0 until onlArr.length()) {
                    val uObj = onlArr.optJSONObject(i) ?: continue
                    val u = jsonToOnlineUser(uObj) ?: continue
                    onlineList.add(u)
                    profs[u.id] = userToProfile(u)
                }

                synchronized(rawReactions) {
                    rawReactions.clear()
                    val rxObj = obj.optJSONObject("reactions")
                    if (rxObj != null) {
                        val msgKeys = rxObj.keys()
                        while (msgKeys.hasNext()) {
                            val msgId = msgKeys.next()
                            val emojiObj = rxObj.optJSONObject(msgId) ?: continue
                            val emojiMap = mutableMapOf<String, MutableSet<String>>()
                            val emojis = emojiObj.keys()
                            while (emojis.hasNext()) {
                                val emoji = emojis.next()
                                val uidArr = emojiObj.optJSONArray(emoji) ?: continue
                                val uidSet = mutableSetOf<String>()
                                for (k in 0 until uidArr.length()) {
                                    uidArr.optString(k).takeIf { it.isNotBlank() }?.let { uidSet.add(it) }
                                }
                                if (uidSet.isNotEmpty()) emojiMap[emoji] = uidSet
                            }
                            if (emojiMap.isNotEmpty()) rawReactions[msgId] = emojiMap
                        }
                    }
                    _reactions.value = buildReactionMapLocked()
                }

                _profiles.value = profs
                _onlineUsers.value = onlineList
                _messages.value = parsed
                cachedHistoryByChannel[channelSlug.lowercase()] = parsed

                val pinsArr = obj.optJSONArray("pins") ?: JSONArray()
                val parsedPins = mutableListOf<PinnedRoomMessage>()
                for (i in 0 until pinsArr.length()) {
                    val p = pinsArr.optJSONObject(i) ?: continue
                    val pId = p.opt("id")?.toString()?.takeIf { it.isNotBlank() } ?: continue
                    parsedPins.add(
                        PinnedRoomMessage(
                            id = pId,
                            uid = p.optString("uid"),
                            author = p.optString("dname").takeIf { it.isNotBlank() && it != "null" }
                                ?: p.optString("uname").takeIf { it.isNotBlank() && it != "null" }
                                ?: "Otaku",
                            text = p.optString("text"),
                            pinnedAt = p.optLong("pinned_at", p.optLong("ts", System.currentTimeMillis())),
                            pinnedBy = p.optString("pinned_by").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
                _pins.value = parsedPins
                _isLoading.value = false
            }

            "msg" -> {
                val row = obj.optJSONObject("msg") ?: return
                val msg = rowToMessage(row)
                val uid = row.optString("uid")
                if (uid.isNotBlank()) {
                    _profiles.value = _profiles.value + (uid to rowToProfile(row, uid))
                    synchronized(typingMap) {
                        if (typingMap.remove(uid) != null) {
                            _typingUsers.value = typingMap.values.toList()
                        }
                    }
                }
                val current = _messages.value
                if (current.none { it.id == msg.id }) {
                    _messages.value = current + msg
                }
            }

            "edit" -> {
                val id = obj.opt("id")?.toString() ?: return
                val text = obj.optString("text")
                if (id.isNotBlank() && text.isNotBlank()) {
                    _messages.value = _messages.value.map {
                        if (it.id == id) it.copy(content = text, edited = true) else it
                    }
                }
            }

            "pin" -> {
                val id = obj.opt("id")?.toString() ?: return
                val isPinned = obj.optBoolean("pinned", false)
                _messages.value = _messages.value.map {
                    if (it.id == id) it.copy(pinned = isPinned) else it
                }
                val without = _pins.value.filter { it.id != id }
                val p = obj.optJSONObject("pin")
                _pins.value = if (isPinned && p != null) {
                    listOf(
                        PinnedRoomMessage(
                            id = id,
                            uid = p.optString("uid"),
                            author = p.optString("dname").takeIf { it.isNotBlank() && it != "null" }
                                ?: p.optString("uname").takeIf { it.isNotBlank() && it != "null" }
                                ?: "Otaku",
                            text = p.optString("text"),
                            pinnedAt = p.optLong("pinned_at", System.currentTimeMillis()),
                            pinnedBy = p.optString("pinned_by").takeIf { it.isNotBlank() && it != "null" }
                        )
                    ) + without
                } else {
                    without
                }
            }

            "delete" -> {
                val id = obj.opt("id")?.toString() ?: return
                _messages.value = _messages.value.filter { it.id != id }
                _pins.value = _pins.value.filter { it.id != id }
            }

            "react" -> {
                val msgId = obj.opt("msg_id")?.toString() ?: return
                val uid = obj.optString("uid")
                val emoji = obj.optString("emoji")
                val added = obj.optBoolean("added")
                if (msgId.isBlank() || uid.isBlank() || emoji.isBlank()) return
                synchronized(rawReactions) {
                    val byEmoji = rawReactions.getOrPut(msgId) { mutableMapOf() }
                    val uids = byEmoji.getOrPut(emoji) { mutableSetOf() }
                    if (added) uids.add(uid) else uids.remove(uid)
                    if (uids.isEmpty()) byEmoji.remove(emoji)
                    _reactions.value = buildReactionMapLocked()
                }
            }

            "join" -> {
                val uObj = obj.optJSONObject("user") ?: return
                val u = jsonToOnlineUser(uObj) ?: return
                _onlineUsers.value = _onlineUsers.value.filter { it.id != u.id } + u
                _profiles.value = _profiles.value + (u.id to userToProfile(u))
            }

            "leave" -> {
                val uid = obj.optString("uid")
                if (uid.isBlank()) return
                _onlineUsers.value = _onlineUsers.value.filter { it.id != uid }
                synchronized(typingMap) {
                    if (typingMap.remove(uid) != null) {
                        _typingUsers.value = typingMap.values.toList()
                    }
                }
            }

            "typing" -> {
                val uid = obj.optString("uid")
                if (uid.isBlank() || uid == myUserIdProvider()) return
                val on = obj.optBoolean("on")
                val uObj = obj.optJSONObject("user")
                val displayName = uObj?.optString("display_name")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: uObj?.optString("username")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: "Someone"
                val avatar = uObj?.optString("avatar_url")?.takeIf { it.isNotBlank() && it != "null" }
                synchronized(typingMap) {
                    if (on) {
                        typingMap[uid] = RoomTypingUser(
                            id = uid,
                            displayName = displayName,
                            avatarUrl = avatar,
                            expiresAtMs = System.currentTimeMillis() + 5000L
                        )
                    } else {
                        typingMap.remove(uid)
                    }
                    _typingUsers.value = typingMap.values.toList()
                }
            }
        }
    }

    private fun buildReactionMapLocked(): Map<String, List<CmReaction>> {
        val myUid = myUserIdProvider()
        val out = mutableMapOf<String, List<CmReaction>>()
        for ((msgId, byEmoji) in rawReactions) {
            val list = byEmoji.entries
                .filter { it.value.isNotEmpty() }
                .map { (emoji, uids) ->
                    CmReaction(
                        emoji = emoji,
                        count = uids.size,
                        mine = myUid != null && uids.contains(myUid)
                    )
                }
            if (list.isNotEmpty()) out[msgId] = list
        }
        return out
    }

    private fun rowToMessage(row: JSONObject): CommunityMessage {
        val id = row.opt("id")?.toString() ?: ""
        val uid = row.optString("uid").takeIf { it.isNotBlank() && it != "null" }
        val uname = row.optString("uname").takeIf { it.isNotBlank() && it != "null" }
        val dname = row.optString("dname").takeIf { it.isNotBlank() && it != "null" }
        val display = dname ?: uname ?: "Otaku"
        val usernameStr = if (uname != null) "$display (@$uname)" else display
        val ts = row.optLong("ts", System.currentTimeMillis())
        val createdAt = try {
            Instant.ofEpochMilli(ts).toString()
        } catch (_: Exception) {
            ""
        }
        val replyTo = row.opt("reply_to")?.takeIf { it != JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() && it != "null" }
        val replyUser = row.optString("reply_user").takeIf { it.isNotBlank() && it != "null" }
        val replyText = row.optString("reply_text").takeIf { it.isNotBlank() && it != "null" }

        return CommunityMessage(
            id = id,
            userId = uid,
            username = usernameStr,
            avatarUrl = row.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
            frame = row.optString("frame").takeIf { it.isNotBlank() && it != "null" },
            category = channelId,
            title = row.optString("text").take(60),
            content = row.optString("text"),
            animeId = row.optString("anime_id").takeIf { it.isNotBlank() && it != "null" },
            animeTitle = row.optString("anime_title").takeIf { it.isNotBlank() && it != "null" },
            animeImage = row.optString("anime_image").takeIf { it.isNotBlank() && it != "null" },
            likes = 0,
            isLikedByMe = false,
            pinned = false,
            edited = row.optInt("edited", 0) == 1 || row.optBoolean("edited", false),
            createdAt = createdAt,
            isPending = false,
            replyTo = replyTo,
            replyName = replyUser,
            replyText = replyText
        )
    }

    private fun rowToProfile(row: JSONObject, uid: String): CloudProfile {
        return CloudProfile(
            id = uid,
            username = row.optString("uname").takeIf { it.isNotBlank() && it != "null" },
            displayName = row.optString("dname").takeIf { it.isNotBlank() && it != "null" },
            avatarUrl = row.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
            frame = row.optString("frame").takeIf { it.isNotBlank() && it != "null" },
            nameColor = row.optString("ncolor").takeIf { it.isNotBlank() && it != "null" },
            equippedTextEffect = row.optString("teffect").takeIf { it.isNotBlank() && it != "null" },
            level = row.optInt("lvl", 1),
            isVerified = row.optInt("verified", 0) == 1 || row.optBoolean("verified", false)
        )
    }

    private fun jsonToOnlineUser(obj: JSONObject): RoomOnlineUser? {
        val id = obj.optString("id").takeIf { it.isNotBlank() && it != "null" } ?: return null
        return RoomOnlineUser(
            id = id,
            username = obj.optString("username").takeIf { it.isNotBlank() && it != "null" },
            displayName = obj.optString("display_name").takeIf { it.isNotBlank() && it != "null" },
            avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
            frame = obj.optString("frame").takeIf { it.isNotBlank() && it != "null" },
            nameColor = obj.optString("name_color").takeIf { it.isNotBlank() && it != "null" },
            equippedTextEffect = obj.optString("equipped_text_effect").takeIf { it.isNotBlank() && it != "null" },
            level = obj.optInt("level", 1),
            isVerified = obj.optBoolean("is_verified", false)
        )
    }

    private fun userToProfile(u: RoomOnlineUser): CloudProfile {
        return CloudProfile(
            id = u.id,
            username = u.username,
            displayName = u.displayName,
            avatarUrl = u.avatarUrl,
            frame = u.frame,
            nameColor = u.nameColor,
            equippedTextEffect = u.equippedTextEffect,
            level = u.level,
            isVerified = u.isVerified
        )
    }

    private fun sendJson(payload: JSONObject): Boolean {
        val ws = activeSocket ?: return false
        return ws.send(payload.toString())
    }

    fun onTyping() {
        val now = System.currentTimeMillis()
        if (now - lastTypingSentMs > 3000L) {
            lastTypingSentMs = now
            sendJson(JSONObject().put("t", "typing").put("on", true))
        }
        idleTypingJob?.cancel()
        idleTypingJob = scope.launch {
            delay(3000L)
            lastTypingSentMs = 0L
            sendJson(JSONObject().put("t", "typing").put("on", false))
        }
    }

    fun stopTyping() {
        idleTypingJob?.cancel()
        idleTypingJob = null
        if (lastTypingSentMs != 0L) {
            lastTypingSentMs = 0L
            sendJson(JSONObject().put("t", "typing").put("on", false))
        }
    }

    fun sendMessage(
        text: String,
        replyTo: String? = null,
        replyUser: String? = null,
        replyText: String? = null,
        animeId: String? = null,
        animeTitle: String? = null,
        animeImage: String? = null
    ): Boolean {
        stopTyping()
        val obj = JSONObject().put("t", "msg").put("text", text)
        replyTo?.toLongOrNull()?.let { obj.put("reply_to", it) }
        replyUser?.let { obj.put("reply_user", it) }
        replyText?.let { obj.put("reply_text", it) }
        animeId?.let { obj.put("anime_id", it) }
        animeTitle?.let { obj.put("anime_title", it) }
        animeImage?.let { obj.put("anime_image", it) }
        return sendJson(obj)
    }

    fun editMessage(id: String, text: String): Boolean {
        val numId = id.toLongOrNull() ?: return false
        return sendJson(JSONObject().put("t", "edit").put("id", numId).put("text", text))
    }

    fun deleteMessage(id: String): Boolean {
        val numId = id.toLongOrNull() ?: return false
        return sendJson(JSONObject().put("t", "delete").put("id", numId))
    }

    fun toggleReaction(msgId: String, emoji: String): Boolean {
        val numId = msgId.toLongOrNull() ?: return false
        return sendJson(JSONObject().put("t", "react").put("msg_id", numId).put("emoji", emoji))
    }

    fun pinMessage(id: String, pinned: Boolean): Boolean {
        val numId = id.toLongOrNull() ?: return false
        return sendJson(JSONObject().put("t", "pin").put("id", numId).put("pinned", pinned))
    }

    fun close() {
        closed = true
        stopTyping()
        connectJob?.cancel()
        expireJob?.cancel()
        activeSocket?.close(1000, "bye")
        activeSocket = null
    }
}
