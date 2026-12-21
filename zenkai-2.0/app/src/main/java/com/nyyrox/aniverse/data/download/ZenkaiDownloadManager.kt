package com.nyyrox.aniverse.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import com.nyyrox.aniverse.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.concurrent.TimeUnit

enum class DownloadFormat(val ext: String, val label: String) {
    MP4("mp4", "MP4"),
    MKV("mkv", "MKV"),
    HLS("ts", "HLS"),
    AUDIO("m4a", "Audio"),
}

enum class DownloadStatus { QUEUED, DOWNLOADING, COMPLETED, FAILED }

data class DownloadTask(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val format: DownloadFormat,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val filePath: String? = null,
    val error: String? = null,
)

/**
 * Universal downloader for MP4, MKV, Audio, and HLS (.m3u8) streams
 * with Android notification channel progress integration.
 */
object ZenkaiDownloadManager {
    private const val CHANNEL_ID = "zenkai_downloads"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    var wifiOnly: Boolean = false
    var preferredQuality: String = "1080p"
    var maxConcurrent: Int = 2

    fun removeTask(id: String) {
        _tasks.update { list -> list.filterNot { it.id == id } }
    }

    fun clearCompleted() {
        _tasks.update { list -> list.filterNot { it.status == DownloadStatus.COMPLETED } }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Shows progress for HLS, MP4, MKV, and Audio downloads"
                        setShowBadge(false)
                    },
                )
            }
        }
    }

    fun detectFormat(url: String, isAudioOnly: Boolean = false): DownloadFormat {
        val low = url.lowercase()
        return when {
            isAudioOnly || low.contains(".m4a") || low.contains(".mp3") || low.contains(".flac") || low.contains(".opus") -> DownloadFormat.AUDIO
            low.contains(".m3u8") || low.contains("parse-flixcloud") -> DownloadFormat.HLS
            low.contains(".mkv") -> DownloadFormat.MKV
            else -> DownloadFormat.MP4
        }
    }

    fun enqueue(
        context: Context,
        title: String,
        subtitle: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        isAudioOnly: Boolean = false,
    ) {
        if (!url.startsWith("http")) return
        val appCtx = context.applicationContext
        ensureChannel(appCtx)
        val format = detectFormat(url, isAudioOnly)
        val id = "dl_${url.hashCode().toUInt().toString(16)}"
        val safeName = title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").take(64).trim()
        val task = DownloadTask(id = id, title = title, subtitle = subtitle, url = url, format = format)
        _tasks.update { list -> list.filterNot { it.id == id } + task }

        val notifId = id.hashCode() and 0x7FFFFFFF
        scope.launch {
            runCatching {
                val outDir = File(appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Zenkai").apply { mkdirs() }
                val outFile = File(outDir, "${safeName}.${format.ext}")
                updateTask(id) { it.copy(status = DownloadStatus.DOWNLOADING, progress = 0f) }
                postNotification(appCtx, notifId, title, "Starting ${format.label} download...", 0, true)

                if (format == DownloadFormat.HLS) {
                    downloadHls(appCtx, notifId, id, title, url, headers, outFile)
                } else {
                    downloadDirect(appCtx, notifId, id, title, url, headers, outFile)
                }

                updateTask(id) { it.copy(status = DownloadStatus.COMPLETED, progress = 1f, filePath = outFile.absolutePath) }
                postNotification(appCtx, notifId, title, "${format.label} download complete", 100, false)
            }.onFailure { err ->
                updateTask(id) { it.copy(status = DownloadStatus.FAILED, error = err.message ?: "Download failed") }
                postNotification(appCtx, notifId, title, "Download failed", 0, false)
            }
        }
    }

    private fun downloadDirect(
        context: Context,
        notifId: Int,
        taskId: String,
        title: String,
        url: String,
        headers: Map<String, String>,
        outFile: File,
    ) {
        val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("Empty body")
            val total = body.contentLength()
            var readTotal = 0L
            var lastPct = -1
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) {
                            val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct && pct % 2 == 0) {
                                lastPct = pct
                                updateTask(taskId) { it.copy(progress = pct / 100f) }
                                postNotification(context, notifId, title, "Downloading... $pct%", pct, true)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun downloadHls(
        context: Context,
        notifId: Int,
        taskId: String,
        title: String,
        playlistUrl: String,
        headers: Map<String, String>,
        outFile: File,
    ) {
        fun fetchText(u: String): String {
            val req = Request.Builder().url(u).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
            return client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) error("HLS HTTP ${r.code}")
                r.body?.string().orEmpty()
            }
        }
        var m3u8 = fetchText(playlistUrl)
        var baseUrl = playlistUrl
        val firstVariant = m3u8.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
        if (m3u8.contains("#EXT-X-STREAM-INF") && firstVariant != null) {
            val resolved = URL(URL(playlistUrl), firstVariant).toString()
            baseUrl = resolved
            m3u8 = fetchText(resolved)
        }
        val segments = m3u8.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        if (segments.isEmpty()) error("No HLS segments found")

        FileOutputStream(outFile).use { output ->
            segments.forEachIndexed { idx, seg ->
                val segUrl = URL(URL(baseUrl), seg).toString()
                val req = Request.Builder().url(segUrl).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@use
                    r.body?.byteStream()?.copyTo(output)
                }
                val pct = (((idx + 1) * 100f) / segments.size).toInt().coerceIn(0, 100)
                if (idx % 3 == 0 || idx == segments.lastIndex) {
                    updateTask(taskId) { it.copy(progress = pct / 100f) }
                    postNotification(context, notifId, title, "HLS $pct% (${idx + 1}/${segments.size})", pct, true)
                }
            }
        }
    }

    fun enqueueBatchEpisodes(
        context: Context,
        showTitle: String,
        items: List<Triple<Int, String, suspend () -> Pair<String, Map<String, String>>?>>,
    ) {
        val appCtx = context.applicationContext
        ensureChannel(appCtx)
        scope.launch {
            items.forEach { (epNum, epTitle, resolver) ->
                val resolved = runCatching { resolver() }.getOrNull()
                if (resolved != null && resolved.first.startsWith("http")) {
                    enqueue(
                        context = appCtx,
                        title = "$showTitle E$epNum",
                        subtitle = epTitle,
                        url = resolved.first,
                        headers = resolved.second,
                        isAudioOnly = false,
                    )
                }
            }
        }
    }

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun postNotification(
        context: Context,
        notifId: Int,
        title: String,
        text: String,
        progress: Int,
        ongoing: Boolean,
    ) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.zenkai_mark)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setSilent(true)
        if (ongoing) {
            builder.setProgress(100, progress, progress == 0)
        }
        runCatching { mgr.notify(notifId, builder.build()) }
    }
}
