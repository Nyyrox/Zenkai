package com.nyyrox.aniverse.data.music

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.pages.lyricsForVideo
import com.metrolist.innertubex.pages.syncedLyricsForVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class SyncedWord(
    val text: String,
    val startMillis: Long,
    val endMillis: Long,
)

data class SyncedLyricLine(
    val text: String,
    val startMillis: Long,
    val endMillis: Long,
    val words: List<SyncedWord> = emptyList(),
)

data class LyricsResult(
    val synced: List<SyncedLyricLine> = emptyList(),
    val plain: String? = null,
    val source: String? = null,
) {
    val hasSynced: Boolean get() = synced.isNotEmpty()
    val hasWordSync: Boolean get() = synced.any { it.words.isNotEmpty() }
    val hasAny: Boolean get() = synced.isNotEmpty() || !plain.isNullOrBlank()
}

object LyricsRepository {
    private val LRC_LINE_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

    /** Queries every source in parallel; onUpdate gets the list, best first, as each one answers. */
    suspend fun fetchAll(
        innerTube: InnerTube,
        httpClient: OkHttpClient,
        videoId: String,
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int?,
        onUpdate: (List<LyricsResult>) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val t = cleanQuery(title)
        val a = cleanQuery(artist)
        val sources: List<suspend () -> LyricsResult?> = listOf(
            { fetchFromLyricsPlus(httpClient, t, a, album, durationSeconds) },
            {
                innerTube.syncedLyricsForVideo(videoId)?.lines?.let { l ->
                    LyricsResult(l.map { SyncedLyricLine(it.text, it.startMillis, it.endMillis) }, source = "YouTube · Synced")
                }
            },
            { fetchFromLrcLib(httpClient, t, a, album, durationSeconds) },
            { fetchFromNetEase(httpClient, t, a, durationSeconds) },
            { innerTube.lyricsForVideo(videoId)?.text?.let { LyricsResult(plain = it, source = "YouTube · Plain") } },
        )
        val found = arrayOfNulls<LyricsResult>(sources.size)
        coroutineScope {
            sources.forEachIndexed { i, fetch ->
                launch {
                    val r = runCatching { fetch() }.getOrNull()?.takeIf { it.hasAny } ?: return@launch
                    synchronized(found) {
                        found[i] = r
                        onUpdate(found.filterNotNull().sortedByDescending { if (it.hasWordSync) 2 else if (it.hasSynced) 1 else 0 })
                    }
                }
            }
        }
    }

    private fun fetchFromLyricsPlus(
        client: OkHttpClient,
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int?,
    ): LyricsResult? {
        if (title.isBlank()) return null
        val url = "https://lyricsplus.binimum.org/v2/lyrics/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .apply {
                if (artist.isNotBlank()) addQueryParameter("artist", artist)
                if (!album.isNullOrBlank()) addQueryParameter("album", cleanQuery(album))
                if (durationSeconds != null && durationSeconds > 0) addQueryParameter("duration", durationSeconds.toString())
            }
            .build()

        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Zenkai/1.7.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                val lyricsArr = json.optJSONArray("lyrics") ?: return@use null
                if (lyricsArr.length() == 0) return@use null

                val provider = json.optJSONObject("metadata")?.optString("source", "")
                    ?.takeIf { it.isNotBlank() }
                    ?: "LyricsPlus"
                val type = json.optString("type", "")
                val lines = mutableListOf<SyncedLyricLine>()

                for (i in 0 until lyricsArr.length()) {
                    val item = lyricsArr.optJSONObject(i) ?: continue
                    val start = item.optLong("time", -1L)
                    if (start < 0L) continue
                    val dur = item.optLong("duration", 4000L).coerceAtLeast(200L)
                    val text = item.optString("text", "").trim()
                    if (text.isBlank()) continue

                    val syllabusArr = item.optJSONArray("syllabus")
                    val words = mutableListOf<SyncedWord>()
                    if (syllabusArr != null && syllabusArr.length() > 0) {
                        for (wIdx in 0 until syllabusArr.length()) {
                            val wObj = syllabusArr.optJSONObject(wIdx) ?: continue
                            val wStart = wObj.optLong("time", -1L)
                            val wDur = wObj.optLong("duration", 200L).coerceAtLeast(50L)
                            val wText = wObj.optString("text", "")
                            if (wStart >= 0L && wText.isNotEmpty()) {
                                words.add(
                                    SyncedWord(
                                        text = wText,
                                        startMillis = wStart,
                                        endMillis = wStart + wDur,
                                    )
                                )
                            }
                        }
                    }

                    lines.add(
                        SyncedLyricLine(
                            text = text,
                            startMillis = start,
                            endMillis = start + dur,
                            words = words,
                        )
                    )
                }

                if (lines.isEmpty()) return@use null
                val hasWords = type.equals("Word", ignoreCase = true) || lines.any { it.words.isNotEmpty() }
                LyricsResult(
                    synced = lines,
                    source = if (hasWords) "$provider · Word Sync" else "$provider · Synced",
                )
            }
        }.getOrNull()
    }

    private fun fetchFromLrcLib(
        client: OkHttpClient,
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int?,
    ): LyricsResult? {
        if (title.isBlank()) return null

        if (artist.isNotBlank() && durationSeconds != null && durationSeconds > 0) {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
                .apply { if (!album.isNullOrBlank()) addQueryParameter("album_name", cleanQuery(album)) }
                .addQueryParameter("duration", durationSeconds.toString())
                .build()

            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Zenkai/1.7.9 (https://zenkai.cfd)")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    parseLrcLibObject(JSONObject(body))
                }
            }.getOrNull()?.let { if (it.hasSynced) return it }
        }

        val q = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val searchUrl = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .build()

        return runCatching {
            val req = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "Zenkai/1.7.9 (https://zenkai.cfd)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val arr = JSONArray(body)
                var bestPlain: LyricsResult? = null
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dur = obj.optDouble("duration", -1.0)
                    if (durationSeconds != null && durationSeconds > 0 && dur > 0 && abs(dur - durationSeconds) > 12.0) {
                        continue
                    }
                    val parsed = parseLrcLibObject(obj)
                    if (parsed.hasSynced) return@use parsed
                    if (bestPlain == null && parsed.hasAny) bestPlain = parsed
                }
                bestPlain
            }
        }.getOrNull()
    }

    private fun parseLrcLibObject(obj: JSONObject): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val parsedSynced = syncedRaw?.let(::parseLrc).orEmpty()
        return LyricsResult(
            synced = parsedSynced,
            plain = plainRaw,
            source = if (parsedSynced.isNotEmpty()) "LRCLIB · Synced" else if (plainRaw != null) "LRCLIB" else null,
        )
    }

    private fun fetchFromNetEase(
        client: OkHttpClient,
        title: String,
        artist: String,
        durationSeconds: Int?,
    ): LyricsResult? {
        if (title.isBlank()) return null
        val q = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val searchUrl = "https://music.163.com/api/search/get".toHttpUrl().newBuilder()
            .addQueryParameter("s", q)
            .addQueryParameter("type", "1")
            .addQueryParameter("limit", "5")
            .build()

        return runCatching {
            val req = Request.Builder()
                .url(searchUrl)
                .header("Referer", "https://music.163.com/")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            val songId = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val songs = json.optJSONObject("result")?.optJSONArray("songs") ?: return@use null
                var chosen: Long? = null
                for (i in 0 until songs.length()) {
                    val s = songs.optJSONObject(i) ?: continue
                    val durSec = s.optLong("duration", 0L) / 1000L
                    if (durationSeconds == null || durationSeconds <= 0 || durSec <= 0 || abs(durSec - durationSeconds) <= 12L) {
                        chosen = s.optLong("id", -1L).takeIf { it > 0L }
                        break
                    }
                }
                chosen ?: songs.optJSONObject(0)?.optLong("id", -1L)?.takeIf { it > 0L }
            } ?: return@runCatching null

            val lyricUrl = "https://music.163.com/api/song/lyric?id=$songId&lv=1&tv=-1"
            val lReq = Request.Builder()
                .url(lyricUrl)
                .header("Referer", "https://music.163.com/")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(lReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val lrcText = json.optJSONObject("lrc")?.optString("lyric", "")?.takeIf { it.isNotBlank() }
                    ?: return@use null
                val lines = parseLrc(lrcText)
                if (lines.isNotEmpty()) {
                    LyricsResult(synced = lines, source = "NetEase · Synced")
                } else {
                    LyricsResult(plain = lrcText, source = "NetEase")
                }
            }
        }.getOrNull()
    }

    fun parseLrc(raw: String): List<SyncedLyricLine> {
        val entries = mutableListOf<Pair<Long, String>>()
        for (line in raw.lines()) {
            val m = LRC_LINE_REGEX.matchEntire(line.trim()) ?: continue
            val min = m.groupValues[1].toLongOrNull() ?: continue
            val sec = m.groupValues[2].toLongOrNull() ?: continue
            val fracRaw = m.groupValues[3]
            val msPart = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val startMs = min * 60_000L + sec * 1000L + msPart
            val text = m.groupValues[4].trim().ifBlank { "♪" }
            entries.add(startMs to text)
        }
        val sorted = entries.sortedBy { it.first }
        return sorted.mapIndexed { idx, (start, text) ->
            val end = sorted.getOrNull(idx + 1)?.first ?: (start + 5000L)
            SyncedLyricLine(text = text, startMillis = start, endMillis = end)
        }
    }

    private fun cleanQuery(raw: String): String = raw
        .replace(Regex("""\([^)]*(official|audio|video|lyric|mv|ver\.|version|feat\.|ft\.)[^)]*\)""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[[^]]*]"""), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
}
