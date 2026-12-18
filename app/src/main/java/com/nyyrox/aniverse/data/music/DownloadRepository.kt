package com.nyyrox.aniverse.data.music

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.metrolist.innertubex.pages.AlbumRef
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.MainActivity
import com.nyyrox.aniverse.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

enum class DlStatus {
    QUEUED,
    RUNNING,
    DONE,
    FAILED,
}

data class DlState(
    val song: SongItem,
    val status: DlStatus,
    val progress: Float = 0f,
    val bytes: Long = 0L,
    val error: String? = null,
    val filePath: String? = null,
)

object DownloadRepository {
    private const val PREFS_NAME = "zenkai_music_downloads"
    private const val KEY_ITEMS = "downloads_json"
    private const val DIR_NAME = "music_downloads"
    private const val CHANNEL_ID = "music_downloads_channel"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var appContext: Context? = null
    private val jobs = mutableMapOf<String, Job>()

    private val _state = MutableStateFlow<Map<String, DlState>>(emptyMap())
    val state: StateFlow<Map<String, DlState>> = _state.asStateFlow()

    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = deserialize(prefs.getString(KEY_ITEMS, null))
        val valid = loaded.mapValues { (_, st) ->
            if (st.status == DlStatus.DONE && (st.filePath == null || !File(st.filePath).exists())) {
                st.copy(status = DlStatus.FAILED, error = "File missing")
            } else if (st.status == DlStatus.RUNNING || st.status == DlStatus.QUEUED) {
                st.copy(status = DlStatus.FAILED, error = "Interrupted")
            } else st
        }
        _state.value = valid
    }

    fun localUri(songId: String): String? {
        val st = _state.value[songId] ?: return null
        if (st.status != DlStatus.DONE) return null
        val path = st.filePath ?: return null
        val f = File(path)
        return if (f.exists() && f.length() > 0L) Uri.fromFile(f).toString() else null
    }

    fun download(song: SongItem) {
        val ctx = appContext ?: return
        val existing = _state.value[song.id]
        if (existing?.status == DlStatus.RUNNING || existing?.status == DlStatus.QUEUED) return

        updateEntry(song.id, DlState(song = song, status = DlStatus.QUEUED))
        val job = scope.launch {
            try {
                val stream = MusicRepository.extractAudioForDownload(song)
                val url = stream?.audioUrl?.takeIf { it.isNotBlank() }
                if (url == null) {
                    updateEntry(song.id, DlState(song = song, status = DlStatus.FAILED, error = "No stream found"))
                    return@launch
                }

                val dir = File(ctx.filesDir, DIR_NAME).apply { mkdirs() }
                val safeId = song.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val outFile = File(dir, "$safeId.audio")
                val tmpFile = File(dir, "$safeId.part")

                val reqBuilder = Request.Builder().url(url)
                stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        updateEntry(song.id, DlState(song = song, status = DlStatus.FAILED, error = "HTTP ${resp.code}"))
                        return@launch
                    }
                    val body = resp.body ?: run {
                        updateEntry(song.id, DlState(song = song, status = DlStatus.FAILED, error = "Empty body"))
                        return@launch
                    }
                    val total = body.contentLength().takeIf { it > 0L } ?: (stream.contentLengthBytes ?: -1L)
                    var downloaded = 0L
                    var lastEmitMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs > 180L) {
                                    lastEmitMs = now
                                    val prog = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    updateEntry(
                                        song.id,
                                        DlState(song = song, status = DlStatus.RUNNING, progress = prog, bytes = downloaded),
                                        persist = false,
                                    )
                                    postProgressNotification(ctx, song, (prog * 100).toInt(), ongoing = true)
                                }
                            }
                        }
                    }

                    if (outFile.exists()) outFile.delete()
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.copyTo(outFile, overwrite = true)
                        tmpFile.delete()
                    }
                    updateEntry(
                        song.id,
                        DlState(
                            song = song,
                            status = DlStatus.DONE,
                            progress = 1f,
                            bytes = outFile.length(),
                            filePath = outFile.absolutePath,
                        ),
                    )
                    postProgressNotification(ctx, song, 100, ongoing = false)
                }
            } catch (e: CancellationException) {
                cancelNotification(ctx, song.id)
                throw e
            } catch (e: Exception) {
                cancelNotification(ctx, song.id)
                updateEntry(song.id, DlState(song = song, status = DlStatus.FAILED, error = e.message ?: "Download failed"))
            } finally {
                jobs.remove(song.id)
            }
        }
        jobs[song.id] = job
    }

    fun cancel(songId: String) {
        jobs.remove(songId)?.cancel()
        appContext?.let { cancelNotification(it, songId) }
        _state.update { it - songId }
        persist()
    }

    private fun postProgressNotification(ctx: Context, song: SongItem, pct: Int, ongoing: Boolean) {
        runCatching {
            val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Music Downloads", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Offline song download progress"
                    }
                )
            }
            val openIntent = PendingIntent.getActivity(
                ctx,
                0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_zenkai_notification)
                .setContentTitle(song.title)
                .setContentText(if (ongoing) "Downloading · $pct%" else "Downloaded for offline playback")
                .setContentIntent(openIntent)
                .setOnlyAlertOnce(true)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
            if (ongoing) {
                builder.setProgress(100, pct.coerceIn(0, 100), pct <= 0)
            } else {
                builder.setProgress(0, 0, false)
            }
            mgr.notify(2000 + (song.id.hashCode() and 0x7FFF), builder.build())
        }
    }

    private fun cancelNotification(ctx: Context, songId: String) {
        runCatching {
            val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.cancel(2000 + (songId.hashCode() and 0x7FFF))
        }
    }

    fun remove(songId: String) {
        jobs.remove(songId)?.cancel()
        _state.value[songId]?.filePath?.let { runCatching { File(it).delete() } }
        _state.update { it - songId }
        persist()
    }

    fun clearAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        appContext?.let { ctx ->
            runCatching { File(ctx.filesDir, DIR_NAME).deleteRecursively() }
        }
        _state.value = emptyMap()
        persist()
    }

    private fun updateEntry(id: String, st: DlState, persist: Boolean = true) {
        _state.update { it + (id to st) }
        if (persist) persist()
    }

    private fun persist() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        _state.value.values.forEach { st ->
            arr.put(
                JSONObject().apply {
                    put("status", st.status.name)
                    put("progress", st.progress.toDouble())
                    put("bytes", st.bytes)
                    put("error", st.error ?: "")
                    put("filePath", st.filePath ?: "")
                    put("song", serializeSong(st.song))
                }
            )
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    private fun serializeSong(s: SongItem): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("thumbnail", s.thumbnail ?: "")
        put("durationSeconds", s.durationSeconds ?: -1)
        put("albumName", s.album?.name ?: "")
        put("albumId", s.album?.id ?: "")
        put("artists", JSONArray().apply {
            s.artists.forEach { a ->
                put(JSONObject().apply {
                    put("name", a.name)
                    put("id", a.id ?: "")
                })
            }
        })
    }

    private fun deserialize(raw: String?): Map<String, DlState> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, DlState>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val so = o.optJSONObject("song") ?: continue
                val id = so.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val title = so.optString("title", "").takeIf { it.isNotBlank() } ?: continue
                val thumb = so.optString("thumbnail", "").takeIf { it.isNotBlank() }
                val dur = so.optInt("durationSeconds", -1).takeIf { it > 0 }
                val albName = so.optString("albumName", "").takeIf { it.isNotBlank() }
                val albId = so.optString("albumId", "").takeIf { it.isNotBlank() }
                val artistsArr = so.optJSONArray("artists")
                val artists = mutableListOf<ArtistRef>()
                if (artistsArr != null) {
                    for (j in 0 until artistsArr.length()) {
                        val ao = artistsArr.optJSONObject(j) ?: continue
                        val an = ao.optString("name", "").takeIf { it.isNotBlank() } ?: continue
                        val aid = ao.optString("id", "").takeIf { it.isNotBlank() }
                        artists.add(ArtistRef(an, aid))
                    }
                }
                val song = SongItem(
                    id = id,
                    title = title,
                    thumbnail = thumb,
                    artists = artists,
                    album = if (albName != null && albId != null) AlbumRef(albName, albId) else null,
                    durationSeconds = dur,
                )
                val status = runCatching { DlStatus.valueOf(o.optString("status")) }.getOrElse { DlStatus.FAILED }
                map[id] = DlState(
                    song = song,
                    status = status,
                    progress = o.optDouble("progress", 0.0).toFloat(),
                    bytes = o.optLong("bytes", 0L),
                    error = o.optString("error", "").takeIf { it.isNotBlank() },
                    filePath = o.optString("filePath", "").takeIf { it.isNotBlank() },
                )
            }
            map
        }.getOrElse { emptyMap() }
    }
}
