package com.nyyrox.aniverse.data.music

import android.content.Context
import android.content.SharedPreferences
import com.metrolist.innertubex.pages.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Manages Monochrome Conductor v2 lossless FLAC sessions and track resolution.
 * Uses user-verified Cloudflare Turnstile tokens exchanged at /session, cached locally,
 * and falls back cleanly whenever no session is active or a track is unavailable.
 */
object MonochromeSessionManager {

    private const val PREFS_NAME = "monochrome_prefs"
    private const val KEY_SESSION = "session_token"
    private const val KEY_EXPIRES_AT = "session_expires_at"

    const val CHALLENGE_URL = "https://monochrome.st/challenge"
    private const val SESSION_URL = "https://conductor.monochrome.st/session"
    private val SERVERS = listOf(
        "https://conductor.monochrome.st",
        "https://apiv2.monochrome.st",
        "https://apiv2n2.monochrome.st",
    )

    private const val WEB_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val DEFAULT_SESSION_SECONDS = 40L * 60L
    private const val MISS_CACHE_MS = 15L * 60L * 1000L
    private const val MAX_PLAY_ATTEMPTS = 3

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val TEXT_MEDIA = "text/plain; charset=utf-8".toMediaType()

    private var prefs: SharedPreferences? = null

    private val _hasValidSession = MutableStateFlow(false)
    val hasValidSession: StateFlow<Boolean> = _hasValidSession.asStateFlow()

    private val matchCache = ConcurrentHashMap<String, String>()
    private val missCache = ConcurrentHashMap<String, Long>()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        refreshState()
    }

    fun hasActiveSession(): Boolean = currentSession() != null

    fun currentSession(): String? {
        val p = prefs ?: return null
        val token = p.getString(KEY_SESSION, null)?.takeIf { it.isNotBlank() } ?: return null
        val exp = p.getLong(KEY_EXPIRES_AT, 0L)
        if (exp <= nowSeconds()) {
            invalidateSession()
            return null
        }
        if (!_hasValidSession.value) _hasValidSession.value = true
        return token
    }

    fun invalidateSession() {
        prefs?.edit()?.remove(KEY_SESSION)?.remove(KEY_EXPIRES_AT)?.apply()
        _hasValidSession.value = false
    }

    private fun refreshState() {
        _hasValidSession.value = currentSession() != null
    }

    suspend fun exchangeTurnstileToken(
        turnstileToken: String,
        client: OkHttpClient,
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = turnstileToken.trim()
        if (clean.isEmpty()) return@withContext false
        runCatching {
            val body = JSONObject().put("token", clean).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url(SESSION_URL)
                .post(body)
                .header("User-Agent", WEB_UA)
                .header("Content-Type", "application/json")
                .header("Origin", "https://monochrome.st")
                .header("Referer", "https://monochrome.st/")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val raw = resp.body.string()
                if (raw.isBlank()) return@use false
                val root = JSONObject(raw)
                val session = root.optString("session").trim()
                if (session.isEmpty()) return@use false
                val now = nowSeconds()
                val rawExp = root.optLong("expires", 0L)
                val expiresAt = if (rawExp > now) rawExp else now + DEFAULT_SESSION_SECONDS
                prefs?.edit()
                    ?.putString(KEY_SESSION, session)
                    ?.putLong(KEY_EXPIRES_AT, expiresAt)
                    ?.apply()
                _hasValidSession.value = true
                true
            }
        }.getOrDefault(false)
    }

    fun searchAndOpenFlac(song: SongItem, client: OkHttpClient): AudioCandidate? {
        val session = currentSession() ?: return null
        val cleanTitle = normalize(song.title)
        if (cleanTitle.isBlank()) return null
        val primaryArtist = song.artists.firstOrNull()?.name
            ?.replace(" - Topic", "", ignoreCase = true)
            ?.trim()
            .orEmpty()
        val cacheKey = "$cleanTitle|$primaryArtist"
        val missedAt = missCache[cacheKey]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MISS_CACHE_MS) {
            return null
        }

        val query = listOf(primaryArtist, cleanTitle).filter { it.isNotBlank() }.joinToString(" ")
        val encodedQuery = URLEncoder.encode(query, "UTF-8").replace("+", "%20")

        for (base in SERVERS) {
            val trackId = matchCache[cacheKey] ?: run {
                val searchUrl = "$base/catalog/search/tracks?q=$encodedQuery&limit=8&s=${enc(session)}"
                val req = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", WEB_UA)
                    .header("Accept", "application/json")
                    .build()
                val (respCode, respBody) = try {
                    client.newCall(req).execute().use { resp ->
                        resp.code to (if (resp.isSuccessful) resp.body.string() else "")
                    }
                } catch (_: Exception) {
                    continue
                }
                if (respCode == 401) {
                    invalidateSession()
                    return null
                }
                if (respCode !in 200..299 || respBody.isBlank()) continue
                val matched = pickBestTrackId(respBody, cleanTitle, primaryArtist, song.durationSeconds)
                if (matched == null) {
                    missCache[cacheKey] = System.currentTimeMillis()
                    return null
                }
                matchCache[cacheKey] = matched
                matched
            }

            val opened = openConductorFlac(base, trackId, session, client)
            if (opened != null) return opened
        }
        return null
    }

    private fun openConductorFlac(
        base: String,
        trackId: String,
        session: String,
        client: OkHttpClient,
    ): AudioCandidate? {
        var failedRid: String? = null
        for (attempt in 0 until MAX_PLAY_ATTEMPTS) {
            val playUrl = buildString {
                append(base).append("/v2/play/").append(enc(trackId))
                append("?q=lossless&s=").append(enc(session))
                if (!failedRid.isNullOrEmpty()) append("&failed=").append(enc(failedRid))
            }
            val playReq = Request.Builder()
                .url(playUrl)
                .header("User-Agent", WEB_UA)
                .header("Accept", "application/json")
                .build()
            val (playCode, playBody) = try {
                client.newCall(playReq).execute().use { resp ->
                    resp.code to (if (resp.isSuccessful) resp.body.string() else "")
                }
            } catch (_: Exception) {
                return null
            }
            if (playCode == 401) {
                invalidateSession()
                return null
            }
            if (playCode == 404 || playCode == 429 || playBody.isBlank()) return null

            val root = runCatching { JSONObject(playBody) }.getOrNull() ?: return null
            val rawUrl = root.optString("url").trim()
            if (rawUrl.isEmpty()) return null
            val audioUrl = runCatching { URI("$base/").resolve(rawUrl).toString() }.getOrNull() ?: return null
            val rid = root.optString("rid").trim().takeIf { it.isNotEmpty() }

            val startedAt = System.currentTimeMillis()
            val headBytes = probeFlacHead(audioUrl, client)
            val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)

            val flac = headBytes?.let { parseFlacInfo(it) }
            if (flac != null) {
                if (rid != null) reportPlay(base, rid, ok = true, ms = elapsedMs, lossless = true, client = client)
                return AudioCandidate(
                    url = audioUrl,
                    headers = mapOf("User-Agent" to WEB_UA),
                    source = "Monochrome (${flac.label})",
                    bitrateKbps = if (flac.hiRes) 2304 else 1411,
                    mimeType = "audio/flac",
                    audioSource = AudioSource.MONOCHROME,
                )
            }

            if (rid != null) reportPlay(base, rid, ok = false, ms = elapsedMs, lossless = false, client = client)
            if (rid == null) break
            failedRid = rid
        }
        return null
    }

    private fun probeFlacHead(url: String, client: OkHttpClient): ByteArray? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Range", "bytes=0-41")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body.bytes()
        }
    }.getOrNull()

    private fun reportPlay(
        base: String,
        rid: String,
        ok: Boolean,
        ms: Long,
        lossless: Boolean,
        client: OkHttpClient,
    ) {
        runCatching {
            val payload = JSONObject()
                .put("ok", ok)
                .put("ms", ms)
                .put("lossless", lossless)
                .toString()
                .toRequestBody(TEXT_MEDIA)
            val req = Request.Builder()
                .url("$base/v2/report/${enc(rid)}")
                .post(payload)
                .header("User-Agent", WEB_UA)
                .build()
            client.newCall(req).execute().close()
        }
    }

    private fun pickBestTrackId(
        jsonBody: String,
        cleanTitle: String,
        primaryArtist: String,
        expectedDurSec: Int?,
    ): String? {
        val tracks = runCatching { JSONObject(jsonBody).optJSONArray("tracks") }.getOrNull() ?: return null
        var bestId: String? = null
        var bestScore = Int.MIN_VALUE
        for (i in 0 until tracks.length()) {
            val t = tracks.optJSONObject(i) ?: continue
            if (t.has("playable") && !t.optBoolean("playable", true)) continue
            val id = t.optString("trackId").ifBlank { t.optString("id") }
            if (id.isBlank()) continue
            val title = normalize(t.optString("title"))
            if (title.isBlank()) continue
            if (title != cleanTitle && !title.contains(cleanTitle) && !cleanTitle.contains(title)) continue

            val artistsText = buildString {
                val names = t.optJSONArray("artistNames")
                if (names != null) {
                    for (j in 0 until names.length()) append(names.optString(j)).append(' ')
                } else {
                    val arr = t.optJSONArray("artists") ?: JSONArray()
                    for (j in 0 until arr.length()) {
                        val a = arr.optJSONObject(j) ?: continue
                        append(a.optString("displayName").ifBlank { a.optString("name") }).append(' ')
                    }
                }
            }
            if (primaryArtist.isNotBlank() && artistsText.isNotBlank() && !artistsMatch(primaryArtist, artistsText)) {
                continue
            }

            val rawDur = t.optLong("duration", 0L)
            val durSec = if (rawDur > 10_000L) (rawDur / 1000L).toInt() else rawDur.toInt()
            val durDiff = if (expectedDurSec != null && expectedDurSec > 0 && durSec > 0) {
                abs(expectedDurSec - durSec)
            } else 0
            if (expectedDurSec != null && expectedDurSec > 0 && durSec > 0 && durDiff > 45) continue

            var score = 100 - durDiff
            if (title == cleanTitle) score += 30
            if (score > bestScore) {
                bestScore = score
                bestId = id
            }
        }
        return bestId
    }

    private data class FlacInfo(val bitsPerSample: Int, val sampleRate: Int) {
        val hiRes: Boolean get() = bitsPerSample > 16 || sampleRate > 48_000
        val label: String
            get() {
                val rate = if (sampleRate % 1000 == 0) "${sampleRate / 1000}" else String.format("%.1f", sampleRate / 1000.0)
                val tag = if (hiRes) "Hi-Res FLAC" else "FLAC"
                return "$tag $bitsPerSample-bit/${rate}kHz"
            }
    }

    private fun parseFlacInfo(bytes: ByteArray): FlacInfo? {
        if (bytes.size < 4 || bytes.copyOfRange(0, 4).decodeToString() != "fLaC") return null
        if (bytes.size < 26) return FlacInfo(16, 44_100)
        val b = bytes.copyOfRange(8, 26).map { it.toInt() and 0xff }
        val sampleRate = (b[10] shl 12) or (b[11] shl 4) or (b[12] shr 4)
        val bits = (((b[12] and 0x01) shl 4) or (b[13] shr 4)) + 1
        return if (sampleRate in 8_000..768_000 && bits in 8..32) FlacInfo(bits, sampleRate) else FlacInfo(16, 44_100)
    }

    private fun normalize(raw: String): String =
        raw.lowercase()
            .replace(Regex("\\s*[\\[(].*?[\\])]"), "")
            .replace(Regex("[^a-z0-9.\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun artistsMatch(expected: String, actual: String): Boolean {
        val expNorm = normalize(expected)
        val actNorm = normalize(actual)
        if (expNorm.isBlank() || actNorm.isBlank()) return true
        if (actNorm.contains(expNorm) || expNorm.contains(actNorm)) return true
        val stopWords = setOf("the", "and", "feat", "ft", "with")
        val expTokens = expNorm.split(" ").filter { it.length >= 2 && it !in stopWords }
        if (expTokens.isEmpty()) return true
        val actTokens = actNorm.split(" ").filter { it.length >= 2 && it !in stopWords }.toSet()
        val matched = expTokens.count { t -> t in actTokens || actNorm.contains(t) }
        return matched * 2 >= expTokens.size
    }

    private fun enc(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L
}
