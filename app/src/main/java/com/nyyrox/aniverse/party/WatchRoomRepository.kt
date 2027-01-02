package com.nyyrox.aniverse.party

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Port of watchRooms.ts. Talks to Supabase PostgREST directly over HTTPS
 * (no supabase-kt needed), table `watch_rooms`.
 *
 * Wire it once at app start:
 *
 *   WatchRoomRepository.init(
 *       context = applicationContext,
 *       config = object : SupabaseConfig {
 *           override val url = BuildConfig.SUPABASE_URL          // e.g. https://xxxx.supabase.co
 *           override val anonKey = BuildConfig.SUPABASE_ANON_KEY
 *           override fun accessToken(): String? = null            // return the signed-in user's JWT if you have one
 *       }
 *   )
 */
interface SupabaseConfig {
    val url: String
    val anonKey: String

    /** user JWT when signed in; null falls back to the anon key (same as an anonymous web visitor) */
    fun accessToken(): String?
}

object WatchRoomRepository {
    private var appContext: Context? = null
    private var config: SupabaseConfig? = AniverseSupabaseConfig

    fun init(context: Context, config: SupabaseConfig = AniverseSupabaseConfig) {
        this.appContext = context.applicationContext
        this.config = config
    }

    val isReady: Boolean get() = config != null

    private const val TABLE = WtProtocol.TABLE_WATCH_ROOMS
    private const val PREFS = "zk_watch_together"
    private const val KEY_CLIENT_ID = "zk:client_session_id"

    // ───────────── identity ─────────────

    /** persistent per-install id, the equivalent of web's getClientSessionId() */
    fun clientSessionId(): String {
        val ctx = appContext ?: return "server_client"
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sp.getString(KEY_CLIENT_ID, null)?.let { return it }
        val id = "cs_${System.currentTimeMillis()}_${randomSuffix(7)}"
        sp.edit().putString(KEY_CLIENT_ID, id).apply()
        return id
    }

    /** auth user id when signed in, otherwise the install id */
    fun myHostIdentifier(userId: String? = null): String =
        if (!userId.isNullOrEmpty()) userId else clientSessionId()

    fun isUserRoomHost(room: WatchRoomRecord?, userId: String? = null): Boolean =
        room != null && room.hostId == myHostIdentifier(userId)

    // ───────────── CRUD ─────────────

    /** create (upsert) a room; returns null on failure */
    suspend fun createWatchRoom(
        roomId: String,
        hostId: String,
        hostUsername: String,
        hostDisplayName: String,
        hostAvatar: String?,
        animeId: Int,
        animeTitle: String,
        episode: Int,
        server: String,
        audio: String,
        hostOnlyControl: Boolean = true,
    ): WatchRoomRecord? {
        runCatching { cleanExpiredWatchRooms() }
        val record = WatchRoomRecord(
            id = roomId,
            hostId = hostId,
            hostUsername = hostUsername,
            hostDisplayName = hostDisplayName,
            hostAvatar = hostAvatar,
            animeId = animeId,
            animeTitle = animeTitle,
            episode = episode,
            server = server,
            audio = audio,
            hostOnlyControl = hostOnlyControl,
            createdAt = null,
            updatedAt = null,
        )
        val body = record.toUpsertJson(nowIso()).toString()
        val res = request(
            method = "POST",
            query = "",
            body = body,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=representation"),
        ) ?: return null
        return firstRow(res)?.let { WatchRoomRecord.fromJson(it) }
    }

    /** fetch a room; null when missing */
    suspend fun getWatchRoom(roomId: String): WatchRoomRecord? {
        val clean = roomId.trim().lowercase()
        if (clean.isEmpty()) return null
        val q = "select=*&id=eq.${enc(clean)}&limit=1"
        val res = request("GET", q) ?: return null
        return firstRow(res)?.let { WatchRoomRecord.fromJson(it) }
    }

    /** update episode / show / server / audio / host-only flag and refresh the 30-min window */
    suspend fun updateWatchRoom(
        roomId: String,
        episode: Int? = null,
        animeId: Int? = null,
        animeTitle: String? = null,
        server: String? = null,
        audio: String? = null,
        hostOnlyControl: Boolean? = null,
        hostId: String? = null,
        hostUsername: String? = null,
        hostDisplayName: String? = null,
    ): Boolean {
        val patch = JSONObject().apply {
            episode?.let { put("episode", it) }
            animeId?.let { put("anime_id", it) }
            animeTitle?.let { put("anime_title", it) }
            server?.let { put("server", it) }
            audio?.let { put("audio", it) }
            hostOnlyControl?.let { put("host_only_control", it) }
            hostId?.let { put("host_id", it) }
            hostUsername?.let { put("host_username", it) }
            hostDisplayName?.let { put("host_display_name", it) }
            put("updated_at", nowIso())
        }
        return request("PATCH", "id=eq.${enc(roomId)}", patch.toString()) != null
    }

    /** keep-alive, the host calls this once every 1 minute to refresh the 30-min TTL */
    suspend fun touchWatchRoom(roomId: String) {
        val patch = JSONObject().put("updated_at", nowIso())
        request("PATCH", "id=eq.${enc(roomId)}", patch.toString())
    }

    suspend fun cleanExpiredWatchRooms() {
        val cutoff = isoOf(System.currentTimeMillis() - WtProtocol.ROOM_TTL_MS)
        request("DELETE", "updated_at=lt.${enc(cutoff)}")
    }

    suspend fun deleteWatchRoom(roomId: String) {
        request("DELETE", "id=eq.${enc(roomId)}")
    }

    // ───────────── http ─────────────

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun isoOf(ms: Long): String {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date(ms))
    }

    private fun nowIso() = isoOf(System.currentTimeMillis())

    private fun firstRow(raw: String): JSONObject? = try {
        val t = raw.trim()
        when {
            t.startsWith("[") -> JSONArray(t).optJSONObject(0)
            t.startsWith("{") -> JSONObject(t)
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    /** returns the response body on 2xx (possibly empty), null on any failure */
    private suspend fun request(
        method: String,
        query: String,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String? = withContext(Dispatchers.IO) {
        val cfg = config ?: return@withContext null
        val userToken = cfg.accessToken()?.takeIf { it.isNotBlank() }
        val first = executeHttp(cfg, method, query, body, extraHeaders, bearer = userToken ?: cfg.anonKey)
        if (first.first in 200..299) return@withContext first.second
        // Logged-in users whose cached Supabase JWT expired get HTTP 401/403 from PostgREST;
        // watch_rooms permits anon access, so fall back cleanly to anonKey.
        if (userToken != null && (first.first == 401 || first.first == 403)) {
            val retry = executeHttp(cfg, method, query, body, extraHeaders, bearer = cfg.anonKey)
            if (retry.first in 200..299) return@withContext retry.second
        }
        null
    }

    private fun executeHttp(
        cfg: SupabaseConfig,
        method: String,
        query: String,
        body: String?,
        extraHeaders: Map<String, String>,
        bearer: String,
    ): Pair<Int, String?> {
        var conn: HttpURLConnection? = null
        return try {
            val base = cfg.url.trimEnd('/')
            val full = if (query.isEmpty()) "$base/rest/v1/$TABLE" else "$base/rest/v1/$TABLE?$query"
            conn = (URL(full).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("apikey", cfg.anonKey)
                setRequestProperty("Authorization", "Bearer $bearer")
                setRequestProperty("Accept", "application/json")
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            }
            val code = conn.responseCode
            val text = if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
            code to text
        } catch (_: Exception) {
            -1 to null
        } finally {
            conn?.disconnect()
        }
    }
}
