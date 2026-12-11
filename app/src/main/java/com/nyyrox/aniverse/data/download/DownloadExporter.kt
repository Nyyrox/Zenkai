package com.nyyrox.aniverse.data.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.nio.ByteBuffer
import java.io.InputStream
import java.io.OutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Puts a finished episode where the user can actually see it (Files app, VLC, Gallery).
 *
 * Why episodes never showed up outside the app: HLS downloads are a playlist.m3u8 plus hundreds of segments.
 * No other app can play that, so the old publishToGallery() skipped them. This merges the segments into ONE
 * playable .ts / .mp4 on the fly (streamed straight into the destination, no temp copy) and writes it to either
 *   - a folder the user picked (Storage Access Framework), or
 *   - Movies/Zenkai via MediaStore.
 * The in-app copy stays untouched so the Offline Library keeps working.
 */
object DownloadExporter {
    private const val TAG = "DownloadExporter"
    private const val PREFS = "download_export"
    private const val KEY_TREE = "tree_uri"
    private const val KEY_USE_CUSTOM = "use_custom_folder"
    private const val KEY_ASK = "ask_every_time"

    // ── Preferences ─────────────────────────────────────────────────────────────

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Last picked folder, only if we still hold permission for it. */
    fun lastTree(c: Context): Uri? {
        val s = prefs(c).getString(KEY_TREE, null) ?: return null
        val uri = Uri.parse(s)
        val ok = c.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        return if (ok) uri else null
    }

    fun persistTree(c: Context, uri: Uri) {
        try {
            c.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: Exception) {
            Log.w(TAG, "persist permission failed: ${e.message}")
        }
        prefs(c).edit().putString(KEY_TREE, uri.toString()).apply()
    }

    fun folderLabel(c: Context, uri: Uri?): String? =
        uri?.let { DocumentFile.fromTreeUri(c, it)?.name }

    fun useCustomFolder(c: Context): Boolean = prefs(c).getBoolean(KEY_USE_CUSTOM, false) && lastTree(c) != null
    fun setUseCustomFolder(c: Context, on: Boolean) = prefs(c).edit().putBoolean(KEY_USE_CUSTOM, on).apply()

    fun askEveryTime(c: Context): Boolean = prefs(c).getBoolean(KEY_ASK, false)
    fun setAskEveryTime(c: Context, on: Boolean) = prefs(c).edit().putBoolean(KEY_ASK, on).apply()

    /** Folder used when the user did not pick one for this specific download. */
    fun defaultTree(c: Context): Uri? = if (useCustomFolder(c)) lastTree(c) else null

    // ── Export ──────────────────────────────────────────────────────────────────

    data class ExportResult(
        val displayPath: String,
        val contentUri: String?,
        val sizeBytes: Long
    )

    /** "mp4", "mkv", "webm", "ts" for progressive files or fMP4 HLS (#EXT-X-MAP). */
    fun containerFor(finalFile: File): String = when (finalFile.extension.lowercase()) {
        "mp4", "m4v", "mov" -> "mp4"
        "mkv" -> "mkv"
        "webm" -> "webm"
        "ts" -> "ts"
        "zip" -> "zip"
        "rar" -> "rar"
        "7z" -> "7z"
        else -> if (finalFile.extension.equals("m3u8", true) || finalFile.length() in 1L..2_097_152L) {
            val hasMap = runCatching { finalFile.readText().contains("#EXT-X-MAP") }.getOrDefault(false)
            if (hasMap) "mp4" else "ts"
        } else "mp4"
    }

    fun mimeForContainer(ext: String): String = when (ext.lowercase()) {
        "mp4", "m4v", "mov" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "ts" -> "video/mp2t"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        else -> "video/mp4"
    }

    fun isUriAccessible(context: Context, uriOrPath: String?): Boolean {
        if (uriOrPath.isNullOrBlank()) return false
        return if (uriOrPath.startsWith("content://", ignoreCase = true)) {
            runCatching {
                val uri = Uri.parse(uriOrPath)
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    afd.length != 0L
                } ?: DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.length() > 0L } ?: false
            }.getOrDefault(false)
        } else {
            val clean = uriOrPath.removePrefix("file://")
            val f = File(clean)
            f.exists() && f.length() > 0L
        }
    }

    fun deleteUri(context: Context, uriOrPath: String?): Boolean {
        if (uriOrPath.isNullOrBlank()) return false
        return runCatching {
            if (uriOrPath.startsWith("content://", ignoreCase = true)) {
                val uri = Uri.parse(uriOrPath)
                val docDeleted = DocumentFile.fromSingleUri(context, uri)?.let { doc ->
                    if (doc.exists()) doc.delete() else false
                } ?: false
                docDeleted || context.contentResolver.delete(uri, null, null) > 0
            } else {
                File(uriOrPath.removePrefix("file://")).delete()
            }
        }.getOrDefault(false)
    }

    /**
     * Blocking: call from an IO coroutine. Returns an [ExportResult] with human path + accessible URI.
     * [tree] != null -> that folder; null -> Movies/Zenkai.
     */
    fun export(
        context: Context,
        originalFile: File,
        displayName: String,
        tree: Uri?,
        subtitleFiles: List<File> = emptyList(),
        onProgress: ((copiedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): ExportResult {
        val origContainer = containerFor(originalFile)
        val isArchive = origContainer in setOf("zip", "rar", "7z")
        // If the episode has separate audio tracks, merge them with the video into one MP4 first.
        val muxed = if (isArchive) null else prepareMuxed(context, originalFile)
        try {
            val finalFile = muxed ?: originalFile
            val ext = if (muxed != null) "mp4" else containerFor(finalFile)
            val mime = mimeForContainer(ext)
            val safe = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "video" }
            val fileName = "$safe.$ext"
            val totalEstBytes = finalFile.length().coerceAtLeast(1L)

            return if (tree != null) {
                val root = DocumentFile.fromTreeUri(context, tree)
                    ?: error("Can't open the chosen folder")
                check(root.canWrite()) { "No write access to the chosen folder, pick it again" }
                runCatching { root.findFile(fileName)?.delete() }
                val doc = root.createFile(mime, fileName)
                    ?: root.createFile("application/octet-stream", fileName)
                    ?: error("Can't create file in the chosen folder")
                // Some providers append/rename extensions; force the exact name best-effort without failing export.
                if (doc.name != fileName) {
                    runCatching { doc.renameTo(fileName) }
                }
                val writtenBytes: Long
                try {
                    writtenBytes = context.contentResolver.openOutputStream(doc.uri, "w")!!.use {
                        writeSingleFile(finalFile, it, totalEstBytes, onProgress)
                    }
                } catch (e: Exception) {
                    runCatching { doc.delete() } // never leave a broken 0-byte file
                    throw e
                }
                // Best-effort copy subtitles alongside into custom folder for external players (VLC/MX)
                if (!isArchive) {
                    subtitleFiles.filter { it.exists() && it.length() in 1L..2_097_152L }.forEachIndexed { idx, subFile ->
                        runCatching {
                            val subExt = subFile.extension.lowercase().ifBlank { "vtt" }
                            val subMime = if (subExt == "vtt") "text/vtt" else "application/x-subrip"
                            val subSuffix = if (idx == 0) "" else "_${idx + 1}"
                            val subName = "$safe$subSuffix.$subExt"
                            root.findFile(subName)?.delete()
                            val subDoc = root.createFile(subMime, subName)
                                ?: root.createFile("application/octet-stream", subName)
                            if (subDoc != null) {
                                if (subDoc.name != subName) runCatching { subDoc.renameTo(subName) }
                                context.contentResolver.openOutputStream(subDoc.uri, "w")?.use { out ->
                                    subFile.inputStream().use { it.copyTo(out) }
                                }
                            }
                        }
                    }
                }
                ExportResult(
                    displayPath = "${root.name ?: "chosen folder"}/$fileName",
                    contentUri = doc.uri.toString(),
                    sizeBytes = writtenBytes
                )
            } else {
                val (uriStr, writtenBytes, folderLabel) = exportToMovies(context, finalFile, fileName, mime, totalEstBytes, onProgress)
                if (!isArchive) {
                    exportSubtitlesToMovies(context, safe, subtitleFiles)
                }
                ExportResult(
                    displayPath = "$folderLabel/$fileName",
                    contentUri = uriStr,
                    sizeBytes = writtenBytes
                )
            }
        } finally {
            muxed?.delete()
        }
    }

    private fun exportSubtitlesToMovies(context: Context, safeBase: String, subtitleFiles: List<File>) {
        subtitleFiles.filter { it.exists() && it.length() in 1L..2_097_152L }.forEachIndexed { idx, subFile ->
            runCatching {
                val subExt = subFile.extension.lowercase().ifBlank { "vtt" }
                val subMime = if (subExt == "vtt") "text/vtt" else "application/x-subrip"
                val subSuffix = if (idx == 0) "" else "_${idx + 1}"
                val subName = "$safeBase$subSuffix.$subExt"
                if (Build.VERSION.SDK_INT >= 29) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, subName)
                        put(MediaStore.MediaColumns.MIME_TYPE, subMime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Zenkai")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val subUri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                    if (subUri != null) {
                        resolver.openOutputStream(subUri)?.use { out -> subFile.inputStream().use { it.copyTo(out) } }
                        resolver.update(subUri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    }
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Zenkai")
                    if (dir.exists() || dir.mkdirs()) {
                        File(dir, subName).outputStream().use { out -> subFile.inputStream().use { it.copyTo(out) } }
                    }
                }
            }
        }
    }

    private fun exportToMovies(
        context: Context,
        finalFile: File,
        fileName: String,
        mime: String,
        totalEstBytes: Long,
        onProgress: ((Long, Long) -> Unit)? = null
    ): Triple<String, Long, String> {
        val isVideo = mime.startsWith("video/")
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val moviesRelPath = if (isVideo) "Movies/Zenkai" else "${Environment.DIRECTORY_DOWNLOADS}/Zenkai"
            val downloadsRelPath = "${Environment.DIRECTORY_DOWNLOADS}/Zenkai"

            fun tryInsert(collection: Uri, name: String, mimeType: String, relPath: String): Uri? =
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    resolver.insert(collection, values)
                }.getOrNull()

            val base = fileName.substringBeforeLast('.', fileName)
            val ext = fileName.substringAfterLast('.', "")
            val uniqueName = if (ext.isNotBlank()) "$base (${System.currentTimeMillis() % 10000}).$ext" else "${fileName}_${System.currentTimeMillis() % 10000}"

            var usedFolderLabel = if (isVideo) "Movies/Zenkai" else "Download/Zenkai"
            val targetCollection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val uri = tryInsert(targetCollection, fileName, mime, moviesRelPath)
                ?: tryInsert(targetCollection, uniqueName, mime, moviesRelPath)
                ?: if (isVideo && mime != "video/mp4") {
                    tryInsert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, fileName, "video/mp4", moviesRelPath)
                        ?: tryInsert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, uniqueName, "video/mp4", moviesRelPath)
                } else {
                    null
                }
                ?: run {
                    // Android 11+ Scoped Storage allows arbitrary MIME types (e.g. .mkv / .ts) in Downloads/Zenkai even when Movies/ rejects them.
                    usedFolderLabel = "Download/Zenkai"
                    tryInsert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, fileName, mime, downloadsRelPath)
                        ?: tryInsert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, uniqueName, "application/octet-stream", downloadsRelPath)
                }
                ?: error("MediaStore refused the file")

            return try {
                val written = resolver.openOutputStream(uri)!!.use { writeSingleFile(finalFile, it, totalEstBytes, onProgress) }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                Triple(uri.toString(), written, usedFolderLabel)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_DOWNLOADS
            )
            val dir = File(baseDir, "Zenkai")
            check(dir.exists() || dir.mkdirs()) { "Can't create ${dir.absolutePath}" }
            val dest = File(dir, fileName)
            val written = dest.outputStream().use { writeSingleFile(finalFile, it, totalEstBytes, onProgress) }
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
            val label = if (isVideo) "Movies/Zenkai" else "Download/Zenkai"
            return Triple(Uri.fromFile(dest).toString(), written, label)
        }
    }

    fun toast(context: Context, msg: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    // ── Merge ───────────────────────────────────────────────────────────────────

    private fun writeSingleFile(
        finalFile: File,
        out: OutputStream,
        totalEstBytes: Long,
        onProgress: ((Long, Long) -> Unit)? = null
    ): Long {
        val written = if (finalFile.extension.equals("m3u8", ignoreCase = true)) {
            val merged = mergeHls(finalFile, out)
            onProgress?.invoke(merged, merged)
            merged
        } else {
            finalFile.inputStream().use { inp ->
                val buf = ByteArray(256 * 1024)
                var total = 0L
                var lastEmit = 0L
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                    val now = System.currentTimeMillis()
                    if (onProgress != null && now - lastEmit > 250L) {
                        lastEmit = now
                        onProgress(total, totalEstBytes)
                    }
                }
                onProgress?.invoke(total, maxOf(total, totalEstBytes))
                total
            }
        }
        out.flush()
        return written
    }

    private class Seg(val file: File, val key: ByteArray?, val iv: ByteArray?)

    /** Resolve a playlist entry written by the downloader: relative path, or just the file name. */
    private fun resolve(dir: File, ref: String): File? {
        val clean = ref.substringBefore('?').substringBefore('#')
        val direct = File(dir, clean)
        if (direct.exists()) return direct
        val byName = File(dir, clean.substringAfterLast('/'))
        return byName.takeIf { it.exists() }
    }

    private fun attr(line: String, name: String): String? =
        Regex("$name=(\"([^\"]*)\"|[^,]*)").find(line)?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }

    private fun mergeHls(playlist: File, out: OutputStream): Long {
        val dir = playlist.parentFile ?: error("Bad playlist path")
        var mediaSeq = 0L
        var initFile: File? = null
        var key: ByteArray? = null
        var explicitIv: ByteArray? = null
        val segs = mutableListOf<Seg>()
        var idx = 0L

        for (raw in playlist.readLines()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> mediaSeq = line.substringAfter(':').toLongOrNull() ?: 0L
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = attr(line, "URI") ?: continue
                    initFile = resolve(dir, uri) ?: error("Missing init segment: $uri")
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = attr(line, "METHOD") ?: "NONE"
                    if (method == "NONE") { key = null; explicitIv = null }
                    else {
                        check(method == "AES-128") { "Unsupported encryption: $method" }
                        val kUri = attr(line, "URI") ?: error("Encrypted stream without key URI")
                        val kFile = resolve(dir, kUri)
                            ?: error("Encrypted stream whose key isn't stored locally")
                        key = kFile.readBytes().also { check(it.size == 16) { "Bad AES key" } }
                        explicitIv = attr(line, "IV")?.removePrefix("0x")?.removePrefix("0X")
                            ?.padStart(32, '0')?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray()
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val f = resolve(dir, line) ?: error("Missing segment: $line")
                    val iv = if (key == null) null else explicitIv ?: ByteArray(16).also {
                        val n = mediaSeq + idx
                        for (i in 0 until 8) it[15 - i] = (n shr (8 * i)).toByte()
                    }
                    segs += Seg(f, key, iv)
                    idx++
                }
            }
        }
        check(segs.isNotEmpty()) { "Playlist has no segments" }

        var totalBytes = 0L
        initFile?.inputStream()?.use { totalBytes += it.copyTo(out, 256 * 1024) }
        for (s in segs) openSeg(s).use { totalBytes += it.copyTo(out, 256 * 1024) }
        return totalBytes
    }

    // ── Audio mux ───────────────────────────────────────────────────────────────
    // The downloader saves video as video.ts/mp4 and each audio track as its own segments
    // (listed in audio_playlist_N.m3u8). Copying video.ts alone gives a file with NO audio.
    // This builds one MP4 (video + all audio tracks) in cacheDir, then export() copies it out.

    private class AudioSrc(val file: File, val isDefault: Boolean, val language: String?)

    /** Returns a muxed MP4 in cacheDir, or null when there is no separate audio / muxing failed. */
    private fun prepareMuxed(context: Context, videoFile: File): File? {
        val temps = mutableListOf<File>()
        try {
            val vExt = videoFile.extension.lowercase()
            if (vExt == "m3u8" || vExt == "mkv" || vExt == "webm") return null
            val dir = videoFile.parentFile ?: return null
            val master = File(dir, "playlist.m3u8")
            if (!master.exists()) return null

            val audios = mutableListOf<AudioSrc>()
            for (raw in master.readLines()) {
                val line = raw.trim()
                if (!line.startsWith("#EXT-X-MEDIA:") || attr(line, "TYPE") != "AUDIO") continue
                val uri = attr(line, "URI") ?: continue
                val plFile = resolve(dir, uri) ?: continue
                val trackIdx = Regex("audio_playlist_(\\d+)").find(plFile.name)?.groupValues?.get(1) ?: continue
                val isDefault = attr(line, "DEFAULT").equals("YES", true)
                val langAttr = attr(line, "LANGUAGE")?.trim()?.takeIf { it.isNotBlank() }

                val segFiles = plFile.readLines().map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .map { resolve(dir, it) ?: error("Missing audio segment: $it") }
                if (segFiles.isEmpty()) continue

                val initFile = File(dir, "segments/audio_${trackIdx}_init.mp4").takeIf { it.exists() }
                val firstSeg = segFiles.first()
                val isFmp4 = firstSeg.extension.equals("m4s", true) || initFile != null
                if (firstSeg.extension.equals("m4s", true) && initFile == null) {
                    Log.w(TAG, "Audio track $trackIdx is fMP4 but has no init segment (re-download needed)")
                    continue
                }
                val isTsAudio = !isFmp4 && runCatching {
                    val b = ByteArray(1)
                    firstSeg.inputStream().use { it.read(b) == 1 && b[0] == 0x47.toByte() }
                }.getOrDefault(false)
                val joinedExt = when {
                    isFmp4 -> "mp4"
                    isTsAudio -> "ts"
                    else -> "aac"
                }
                val joined = File(context.cacheDir, "export_audio_$trackIdx.$joinedExt")
                temps += joined
                joined.outputStream().buffered(256 * 1024).use { o ->
                    initFile?.inputStream()?.use { it.copyTo(o) }
                    segFiles.forEach { f -> f.inputStream().use { it.copyTo(o) } }
                }
                audios += AudioSrc(joined, isDefault, langAttr)
            }
            if (audios.isEmpty()) return null

            // default track first so players pick it
            val ordered = audios.sortedByDescending { it.isDefault }
            val out = File(context.cacheDir, "export_muxed.mp4")
            if (out.exists()) out.delete()
            try {
                muxToMp4(videoFile, ordered, out)
            } catch (e: Exception) {
                if (ordered.size > 1) {
                    // Fallback to primary compatible track rather than losing all audio on OEM muxers that reject multi-audio / E-AC3 secondary tracks
                    Log.w(TAG, "Multi-audio mux failed (${e.message}), retrying with primary audio track")
                    out.delete()
                    muxToMp4(videoFile, listOf(ordered.first()), out)
                } else {
                    out.delete()
                    throw e
                }
            }
            return out
        } catch (e: Exception) {
            Log.e(TAG, "Audio mux failed, exporting video only: ${e.message}", e)
            toast(context, "Couldn't merge audio (${e.message}). Saving video only.")
            return null
        } finally {
            temps.forEach { it.delete() }
        }
    }

    private class MuxTrack(val ex: MediaExtractor, val dst: Int, var lastPtsUs: Long = -1L)

    private fun muxToMp4(video: File, audioSources: List<AudioSrc>, dest: File) {
        val muxer = MediaMuxer(dest.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val extractors = mutableListOf<MediaExtractor>()
        var started = false
        try {
            val tracks = mutableListOf<MuxTrack>()

            fun addFirst(f: File, prefix: String, langHint: String? = null, required: Boolean = true): Boolean {
                val ex = MediaExtractor()
                try {
                    ex.setDataSource(f.absolutePath)
                    for (i in 0 until ex.trackCount) {
                        val fmt = ex.getTrackFormat(i)
                        if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith(prefix) == true) {
                            if (prefix == "audio/" && !langHint.isNullOrBlank()) {
                                val existingLang = runCatching { fmt.getString(MediaFormat.KEY_LANGUAGE) }.getOrNull()
                                if (existingLang.isNullOrBlank() || existingLang.equals("und", ignoreCase = true)) {
                                    fmt.setString(MediaFormat.KEY_LANGUAGE, langHint)
                                }
                            }
                            ex.selectTrack(i)
                            val dstIdx = muxer.addTrack(fmt)
                            extractors += ex
                            tracks += MuxTrack(ex, dstIdx)
                            return true
                        }
                    }
                    ex.release()
                    if (required) error("No $prefix track in ${f.name}")
                } catch (e: Exception) {
                    runCatching { ex.release() }
                    if (required) throw e
                    Log.w(TAG, "Skipping incompatible $prefix track from ${f.name}: ${e.message}")
                }
                return false
            }

            addFirst(video, "video/", required = true)
            audioSources.forEach { addFirst(it.file, "audio/", langHint = it.language, required = false) }
            if (tracks.count { it.dst >= 0 } < 2) {
                // If external tracks couldn't be added, try preserving embedded audio from video file
                addFirst(video, "audio/", required = false)
            }

            // Keep the relative offset between tracks, just shift everything so the earliest starts at 0.
            val base = tracks.minOf { maxOf(it.ex.sampleTime, 0L) }

            muxer.start(); started = true
            val buf = ByteBuffer.allocate(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            val live = tracks.toMutableList()
            while (live.isNotEmpty()) {
                val t = live.minByOrNull { val st = it.ex.sampleTime; if (st < 0) Long.MAX_VALUE else st }!!
                buf.clear()
                val size = t.ex.readSampleData(buf, 0)
                if (size < 0) { live.remove(t); continue }
                val rawPts = maxOf(t.ex.sampleTime - base, 0L)
                val safePts = if (t.lastPtsUs >= 0L && rawPts <= t.lastPtsUs) t.lastPtsUs + 1L else rawPts
                t.lastPtsUs = safePts
                info.set(
                    0, size, safePts,
                    if (t.ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                )
                muxer.writeSampleData(t.dst, buf, info)
                t.ex.advance()
            }
        } finally {
            try { if (started) muxer.stop() } catch (_: Exception) {}
            try { muxer.release() } catch (_: Exception) {}
            extractors.forEach { try { it.release() } catch (_: Exception) {} }
        }
    }

    private fun openSeg(s: Seg): InputStream {
        val raw = s.file.inputStream()
        if (s.key == null) return raw
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(s.key, "AES"), IvParameterSpec(s.iv))
        return CipherInputStream(raw, c)
    }
}
