package com.nyyrox.aniverse.data.download

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

data class HlsSegment(
    val index: Int,
    val uri: String,
    val durationSec: Double,
    val byteRangeOffset: Long? = null,
    val byteRangeLength: Long? = null,
    val keyUri: String? = null,
    val keyIv: ByteArray? = null,
    val sequenceNumber: Long = 0L,
    val isAudio: Boolean = false
)

data class HlsAudioTrackInfo(
    val index: Int,
    val name: String,
    val groupId: String,
    val language: String?,
    val isDefault: Boolean,
    val mediaInfo: HlsMediaInfo
)

data class HlsMediaInfo(
    val isMaster: Boolean,
    val targetUrl: String,
    val initSegmentUri: String? = null,
    val isFragmentedMp4: Boolean = false,
    val segments: List<HlsSegment> = emptyList(),
    val isEncrypted: Boolean = false,
    val totalDurationSec: Double = 0.0,
    val audioTracks: List<HlsAudioTrackInfo> = emptyList()
)

private data class VariantEntry(
    val uri: String,
    val bandwidth: Long,
    val resolutionHeight: Int,
    val name: String,
    val audioGroupId: String?
)

private data class AudioTrackEntry(
    val uri: String,
    val groupId: String,
    val name: String,
    val language: String?,
    val isDefault: Boolean
)

class AnimeStreamDownloader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .dns(com.nyyrox.aniverse.player.ZenkaiPlayerEngine.dohDns)
        .cookieJar(com.lagradost.nicehttp.SharedPluginCookieJar)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()
) {
    companion object {
        private const val TAG = "AnimeDownloader"
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 13; SM-S901B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Mobile Safari/537.36"
        private const val TS_PACKET_SIZE = 188
        private const val TS_SYNC_BYTE: Byte = 0x47

        internal fun parseContentRangeTotal(contentRange: String?): Long? {
            if (contentRange.isNullOrBlank()) return null
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx < 0) return null
            val totalStr = contentRange.substring(slashIdx + 1).trim()
            if (totalStr == "*" || totalStr.isBlank()) return null
            return totalStr.toLongOrNull()?.takeIf { it > 0L }
        }

        internal fun parseContentRangeStart(contentRange: String?): Long? {
            if (contentRange.isNullOrBlank()) return null
            val m = Regex("""(?i)\bbytes\s+(\d+)-""").find(contentRange) ?: return null
            return m.groupValues[1].toLongOrNull()
        }

        private val EPHEMERAL_QUERY_PARAMS = setOf(
            "token", "sign", "sig", "signature", "expires", "expire", "exp",
            "t", "ts", "hash", "hdnea", "st", "e", "key", "auth", "md5",
            "policy", "key-pair-id", "x-amz-signature", "x-amz-date", "x-amz-expires"
        )

        internal fun normalizedResourceKey(url: String): String {
            return runCatching {
                val u = URI(url.trim())
                val scheme = (u.scheme ?: "https").lowercase()
                val host = (u.host ?: "").lowercase()
                val path = u.path ?: ""
                val keptQuery = u.rawQuery.orEmpty()
                    .split("&")
                    .mapNotNull { part ->
                        if (part.isBlank()) null
                        else {
                            val k = part.substringBefore("=").lowercase()
                            if (k in EPHEMERAL_QUERY_PARAMS) null else part
                        }
                    }
                    .sorted()
                    .joinToString("&")
                if (keptQuery.isBlank()) "$scheme://$host$path" else "$scheme://$host$path?$keptQuery"
            }.getOrElse { url.substringBefore("?").trim() }
        }

        internal fun isSameSavedResource(
            url: String,
            savedUrl: String,
            serverEtag: String,
            savedEtag: String,
            totalBytes: Long,
            savedTotalBytes: Long,
            probeSucceeded: Boolean
        ): Boolean {
            if (!probeSucceeded) return true
            if (serverEtag.isNotBlank() && savedEtag.isNotBlank() && serverEtag != savedEtag) {
                return false
            }
            if (totalBytes > 0L && savedTotalBytes > 0L && totalBytes != savedTotalBytes) {
                return false
            }
            if (savedUrl == url) return true
            if (serverEtag.isNotBlank() && savedEtag == serverEtag) return true
            if (totalBytes > 0L && savedTotalBytes == totalBytes) return true
            return normalizedResourceKey(url) == normalizedResourceKey(savedUrl)
        }

        internal fun readChunkedProgressBytes(chunksFile: File): Long {
            if (!chunksFile.exists()) return 0L
            return runCatching {
                val arr = org.json.JSONArray(chunksFile.readText(Charsets.UTF_8))
                var sum = 0L
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val start = o.optLong("start", 0L)
                    val cursor = o.optLong("cursor", start)
                    val end = o.optLong("end", start)
                    sum += (cursor.coerceAtMost(end + 1L) - start).coerceAtLeast(0L)
                }
                sum
            }.getOrDefault(0L)
        }

        internal fun computeChunkRanges(totalBytes: Long, threadCount: Int): List<LongRange> {
            if (totalBytes <= 0L) return emptyList()
            val count = threadCount.coerceIn(1, 8).coerceAtMost(totalBytes.toInt().coerceAtLeast(1))
            if (count == 1) return listOf(0L until totalBytes)
            val baseSize = totalBytes / count
            val ranges = ArrayList<LongRange>(count)
            var start = 0L
            for (i in 0 until count) {
                val end = if (i == count - 1) totalBytes - 1L else (start + baseSize - 1L)
                ranges.add(start..end)
                start = end + 1L
            }
            return ranges
        }
    }

    /**
     * Downloads an HLS or direct MP4 stream into a consolidated, keyframe-synchronized video file.
     */
    suspend fun downloadStream(
        streamUrl: String,
        outputDir: File,
        headers: Map<String, String> = emptyMap(),
        preferredQuality: String? = null,
        preferredAudio: String? = null,
        directThreadCount: Int = 4,
        formatHint: String? = null,
        isCancelled: () -> Boolean = { false },
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long, speedFormatted: String, completedSegments: Int, totalSegments: Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!outputDir.exists()) outputDir.mkdirs()

        val cleanUrl = streamUrl.trim()
        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
        val (isHlsStream, directExt) = sniffStreamKind(cleanUrl, headers, formatHint, isCancelled)

        if (!isHlsStream) {
            val destFile = File(outputDir, "video.$directExt")
            downloadDirectFile(cleanUrl, destFile, headers, directThreadCount, isCancelled, onProgress)
            return@withContext destFile
        }

        // 1. Resolve Master Playlist or Media Playlist with preferred Quality & Audio
        val mediaInfo = parseHlsPlaylist(cleanUrl, headers, preferredQuality, preferredAudio, isCancelled)
        if (mediaInfo.segments.isEmpty()) {
            // Fallback: If it's not a valid HLS manifest, attempt direct progressive download
            val destFile = File(outputDir, "video.$directExt")
            downloadDirectFile(cleanUrl, destFile, headers, directThreadCount, isCancelled, onProgress)
            return@withContext destFile
        }

        val videoSegments = mediaInfo.segments
        val audioTracks = mediaInfo.audioTracks
        val totalAudioSegments = audioTracks.sumOf { it.mediaInfo.segments.size }
        val totalSegments = videoSegments.size + totalAudioSegments

        val isFmp4 = mediaInfo.isFragmentedMp4 || mediaInfo.initSegmentUri != null
        val outputExt = if (isFmp4) "mp4" else "ts"
        val consolidatedFile = File(outputDir, "video.$outputExt")
        val tempCombinedFile = File(outputDir, "video.tmp")

        val segmentsDir = File(outputDir, "segments").apply { if (!exists()) mkdirs() }
        try {
            segmentsDir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        } catch (_: Exception) {}

        // 2. Fetch AES-128 Keys Cache for video & all audio tracks
        val keysCache = mutableMapOf<String, ByteArray>()
        val allSegments = mutableListOf<HlsSegment>().apply {
            addAll(videoSegments)
            audioTracks.forEach { addAll(it.mediaInfo.segments) }
        }
        for (seg in allSegments) {
            if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
            val kUri = seg.keyUri
            if (!kUri.isNullOrBlank() && !keysCache.containsKey(kUri)) {
                try {
                    val keyBytes = downloadBytes(kUri, headers, isCancelled)
                    if (keyBytes.size == 16) {
                        keysCache[kUri] = keyBytes
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                    Log.w(TAG, "Failed to fetch AES key from $kUri: ${e.message}")
                }
            }
        }

        // 3. Download Init Segment(s) (if Fragmented MP4 / EXT-X-MAP)
        var initSegmentBytes: ByteArray? = null
        val videoInitFile = File(segmentsDir, "video_init.mp4")
        if (!mediaInfo.initSegmentUri.isNullOrBlank()) {
            if (videoInitFile.exists() && videoInitFile.length() >= 8L) {
                initSegmentBytes = videoInitFile.readBytes()
            } else {
                try {
                    val bytes = downloadBytes(mediaInfo.initSegmentUri, headers, isCancelled)
                    initSegmentBytes = bytes
                    videoInitFile.writeBytes(bytes)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                    Log.w(TAG, "Failed to download video init segment: ${e.message}")
                }
            }
        }

        // Save each audio track's init segment (fMP4 audio can't be decoded without it, needed for export/mux)
        audioTracks.forEach { track ->
            if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
            val initUri = track.mediaInfo.initSegmentUri
            val initFile = File(segmentsDir, "audio_${track.index}_init.mp4")
            if (!initUri.isNullOrBlank()) {
                if (!initFile.exists() || initFile.length() < 8L) {
                    try {
                        initFile.writeBytes(downloadBytes(initUri, headers, isCancelled))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                        Log.w(TAG, "Failed to download audio init segment: ${e.message}")
                    }
                }
            } else if ((track.mediaInfo.isFragmentedMp4 || isFmp4) && !initFile.exists()) {
                // If audio playlist didn't specify distinct init segment, copy video init as fallback
                if (initSegmentBytes != null && initSegmentBytes.isNotEmpty()) {
                    initFile.writeBytes(initSegmentBytes)
                }
            }
        }

        // Count pre-existing segments and bytes to accurately calculate network download speed on resume
        val preExistingBytes = AtomicLong(0L)
        val preExistingCount = AtomicInteger(0)
        for (seg in videoSegments) {
            val f = File(segmentsDir, "video_seg_${String.format("%05d", seg.index)}.${if (isFmp4) "m4s" else "ts"}")
            if (f.exists() && f.length() >= 100L) {
                preExistingBytes.addAndGet(f.length())
                preExistingCount.incrementAndGet()
            }
        }
        audioTracks.forEach { track ->
            val trackIdx = track.index
            val isTrackFmp4 = track.mediaInfo.isFragmentedMp4 || track.mediaInfo.initSegmentUri != null
            val audioExt = if (isTrackFmp4) "m4s" else "aac"
            track.mediaInfo.segments.forEach { seg ->
                val f = File(segmentsDir, "audio_${trackIdx}_seg_${String.format("%05d", seg.index)}.$audioExt")
                if (f.exists() && f.length() >= 100L) {
                    preExistingBytes.addAndGet(f.length())
                    preExistingCount.incrementAndGet()
                }
            }
        }

        // 4. Concurrently download all video and audio segments with concurrency limiter (4 concurrent downloads)
        val concurrency = 4
        val semaphore = Semaphore(concurrency)
        val downloadedCount = AtomicInteger(preExistingCount.get())
        val totalDownloadedBytes = AtomicLong(preExistingBytes.get())
        val startTime = System.currentTimeMillis()
        var lastReportTime = 0L

        if (preExistingCount.get() > 0 && !isCancelled()) {
            val initCount = preExistingCount.get()
            val initBytes = preExistingBytes.get()
            val initProg = if (totalSegments > 0) (initCount.toFloat() / totalSegments).coerceIn(0f, 0.98f) else 0f
            val estTotal = if (initCount > 0) initBytes * totalSegments / initCount else initBytes
            onProgress(initProg, initBytes, estTotal, "Resuming...", initCount, totalSegments)
        }

        val videoSegmentFiles = Array<File?>(videoSegments.size) { null }

        coroutineScope {
            // Video download tasks
            val videoJobs = videoSegments.map { seg ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        if (isCancelled()) throw CancellationException("Download cancelled by user")
                        ensureActive()

                        val segFile = File(segmentsDir, "video_seg_${String.format("%05d", seg.index)}.${if (isFmp4) "m4s" else "ts"}")
                        val wasPreExisting = segFile.exists() && segFile.length() >= 100L
                        if (!wasPreExisting) {
                            val rawBytes = downloadSegmentBytesWithRetry(seg, headers, isCancelled)
                            val finalBytes = if (seg.keyUri != null && keysCache.containsKey(seg.keyUri)) {
                                decryptAes128(rawBytes, keysCache[seg.keyUri]!!, seg.keyIv, seg.sequenceNumber)
                            } else {
                                rawBytes
                            }
                            val cleanedBytes = if (!isFmp4) cleanTsStream(finalBytes) else finalBytes
                            val partFile = File(segmentsDir, "${segFile.name}.part")
                            partFile.writeBytes(cleanedBytes)
                            if (segFile.exists()) segFile.delete()
                            partFile.renameTo(segFile)
                        }

                        videoSegmentFiles[seg.index] = segFile
                        if (wasPreExisting) return@withPermit
                        val currentCount = downloadedCount.incrementAndGet()
                        val currentBytes = totalDownloadedBytes.addAndGet(segFile.length())

                        val now = System.currentTimeMillis()
                        if (!isCancelled() && (now - lastReportTime > 100 || currentCount == totalSegments)) {
                            lastReportTime = now
                            val elapsedSec = (now - startTime) / 1000.0
                            val networkBytes = currentBytes - preExistingBytes.get()
                            val speedBytesPerSec = if (elapsedSec > 0.5) (maxOf(0L, networkBytes) / elapsedSec).toLong() else 0L
                            val speedFormatted = formatSpeed(speedBytesPerSec)
                            val rawProg1 = if (totalSegments > 0) (currentCount.toFloat() / totalSegments).coerceIn(0f, 0.98f) else 0f
                            val progress = if (rawProg1.isNaN() || !rawProg1.isFinite()) 0f else rawProg1
                            onProgress(progress, currentBytes, currentBytes * totalSegments / maxOf(currentCount, 1), speedFormatted, currentCount, totalSegments)
                        }
                    }
                }
            }

            // Audio download tasks across all audio tracks
            val audioJobs = audioTracks.flatMap { track ->
                val trackIdx = track.index
                val isTrackFmp4 = track.mediaInfo.isFragmentedMp4 || track.mediaInfo.initSegmentUri != null
                val audioExt = if (isTrackFmp4) "m4s" else "aac"
                track.mediaInfo.segments.map { seg ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            if (isCancelled()) throw CancellationException("Download cancelled by user")
                            ensureActive()

                            val segFile = File(segmentsDir, "audio_${trackIdx}_seg_${String.format("%05d", seg.index)}.$audioExt")
                            val wasPreExisting = segFile.exists() && segFile.length() >= 100L
                            if (!wasPreExisting) {
                                val rawBytes = downloadSegmentBytesWithRetry(seg, headers, isCancelled)
                                val finalBytes = if (seg.keyUri != null && keysCache.containsKey(seg.keyUri)) {
                                    decryptAes128(rawBytes, keysCache[seg.keyUri]!!, seg.keyIv, seg.sequenceNumber)
                                } else {
                                    rawBytes
                                }
                                val partFile = File(segmentsDir, "${segFile.name}.part")
                                partFile.writeBytes(finalBytes)
                                if (segFile.exists()) segFile.delete()
                                partFile.renameTo(segFile)
                            }

                            if (wasPreExisting) return@withPermit
                            val currentCount = downloadedCount.incrementAndGet()
                            val currentBytes = totalDownloadedBytes.addAndGet(segFile.length())

                            val now = System.currentTimeMillis()
                            if (!isCancelled() && (now - lastReportTime > 100 || currentCount == totalSegments)) {
                                lastReportTime = now
                                val elapsedSec = (now - startTime) / 1000.0
                                val networkBytes = currentBytes - preExistingBytes.get()
                                val speedBytesPerSec = if (elapsedSec > 0.5) (maxOf(0L, networkBytes) / elapsedSec).toLong() else 0L
                                val speedFormatted = formatSpeed(speedBytesPerSec)
                                val rawProg1 = if (totalSegments > 0) (currentCount.toFloat() / totalSegments).coerceIn(0f, 0.98f) else 0f
                                val progress = if (rawProg1.isNaN() || !rawProg1.isFinite()) 0f else rawProg1
                                onProgress(progress, currentBytes, currentBytes * totalSegments / maxOf(currentCount, 1), speedFormatted, currentCount, totalSegments)
                            }
                        }
                    }
                }
            }

            videoJobs.awaitAll()
            audioJobs.awaitAll()
        }

        // 5. Combine and align video segments into consolidated video file
        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
        onProgress(0.99f, totalDownloadedBytes.get(), totalDownloadedBytes.get(), "Finalizing...", totalSegments, totalSegments)

        BufferedOutputStream(FileOutputStream(tempCombinedFile)).use { outStream ->
            if (initSegmentBytes != null && initSegmentBytes.isNotEmpty()) {
                outStream.write(initSegmentBytes)
            }

            for (i in 0 until videoSegments.size) {
                val f = videoSegmentFiles[i] ?: File(segmentsDir, "video_seg_${String.format("%05d", i)}.${if (isFmp4) "m4s" else "ts"}")
                if (f.exists() && f.length() > 0L) {
                    val bytes = f.readBytes()
                    if (!isFmp4) {
                        val validBytes = cleanTsStream(bytes)
                        outStream.write(validBytes)
                    } else {
                        outStream.write(bytes)
                    }
                }
            }
            outStream.flush()
        }

        if (consolidatedFile.exists()) consolidatedFile.delete()
        tempCombinedFile.renameTo(consolidatedFile)

        // 6. Generate local offline M3U8 for seamless ExoPlayer offline HLS playback (with all audio tracks)
        generateOfflineM3u8(outputDir, mediaInfo, isFmp4)

        onProgress(1.0f, consolidatedFile.length(), consolidatedFile.length(), "Completed", totalSegments, totalSegments)
        consolidatedFile
    }

    /**
     * MPEG-TS Stream Alignment Cleaner
     * Strips leading garbage or truncated trailers to guarantee strict 188-byte alignment starting with sync byte 0x47.
     */
    private fun cleanTsStream(data: ByteArray): ByteArray {
        if (data.size < TS_PACKET_SIZE) return data
        var startOffset = 0
        while (startOffset < data.size && data[startOffset] != TS_SYNC_BYTE) {
            startOffset++
        }
        if (startOffset >= data.size) return data

        val available = data.size - startOffset
        val alignedLength = (available / TS_PACKET_SIZE) * TS_PACKET_SIZE
        if (alignedLength <= 0) return data

        return if (startOffset == 0 && alignedLength == data.size) {
            data
        } else {
            data.copyOfRange(startOffset, startOffset + alignedLength)
        }
    }

    /**
     * Parses HLS Master or Media Playlists, selecting the requested quality & audio track.
     */
    private suspend fun parseHlsPlaylist(
        playlistUrl: String,
        headers: Map<String, String>,
        preferredQuality: String? = null,
        preferredAudio: String? = null,
        isCancelled: () -> Boolean = { false }
    ): HlsMediaInfo = withContext(Dispatchers.IO) {
        val content = downloadString(playlistUrl, headers, isCancelled)
        val lines = content.lines().map { it.trim() }.filter { it.isNotBlank() }

        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") }
        if (isMaster) {
            val variants = mutableListOf<VariantEntry>()
            val audioTracks = mutableListOf<AudioTrackEntry>()

            for (i in lines.indices) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    val bwMatch = Regex("BANDWIDTH=(\\d+)").find(line)
                    val bw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L

                    val resMatch = Regex("RESOLUTION=(\\d+)x(\\d+)").find(line)
                    val resH = resMatch?.groupValues?.get(2)?.toIntOrNull() ?: 0

                    val nameMatch = Regex("NAME=\"([^\"]+)\"").find(line)
                    val name = nameMatch?.groupValues?.get(1) ?: ""

                    val audioGroupMatch = Regex("AUDIO=\"([^\"]+)\"").find(line)
                    val audioGroup = audioGroupMatch?.groupValues?.get(1)

                    val uriLine = lines.getOrNull(i + 1)
                    if (uriLine != null && !uriLine.startsWith("#")) {
                        variants.add(
                            VariantEntry(
                                uri = resolveUrl(playlistUrl, uriLine),
                                bandwidth = bw,
                                resolutionHeight = resH,
                                name = name,
                                audioGroupId = audioGroup
                            )
                        )
                    }
                } else if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true) && line.contains("TYPE=AUDIO", ignoreCase = true)) {
                    val uriMatch = Regex("""URI=("([^"]*)"|[^,\s]*)""", RegexOption.IGNORE_CASE).find(line)
                    val uri = uriMatch?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }?.trim()
                    if (!uri.isNullOrBlank()) {
                        val groupMatch = Regex("""GROUP-ID=("([^"]*)"|[^,\s]*)""", RegexOption.IGNORE_CASE).find(line)
                        val groupId = groupMatch?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }?.trim().orEmpty()

                        val nameMatch = Regex("""NAME=("([^"]*)"|[^,\s]*)""", RegexOption.IGNORE_CASE).find(line)
                        val name = nameMatch?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }?.trim().orEmpty()

                        val langMatch = Regex("""LANGUAGE=("([^"]*)"|[^,\s]*)""", RegexOption.IGNORE_CASE).find(line)
                        val lang = langMatch?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }?.trim()

                        val defMatch = Regex("""DEFAULT=(YES|NO)""", RegexOption.IGNORE_CASE).find(line)
                        val isDefault = defMatch?.groupValues?.get(1)?.equals("YES", ignoreCase = true) == true

                        audioTracks.add(
                            AudioTrackEntry(
                                uri = resolveUrl(playlistUrl, uri),
                                groupId = groupId,
                                name = name,
                                language = lang,
                                isDefault = isDefault
                            )
                        )
                    }
                }
            }

            // Quality matching
            val targetHeight = when {
                preferredQuality.isNullOrBlank() || preferredQuality.equals("Auto", ignoreCase = true) -> null
                preferredQuality.contains("1080") -> 1080
                preferredQuality.contains("720") -> 720
                preferredQuality.contains("480") -> 480
                preferredQuality.contains("360") -> 360
                else -> preferredQuality.filter { it.isDigit() }.toIntOrNull()
            }

            val chosenVariant = if (targetHeight != null && variants.isNotEmpty()) {
                variants.firstOrNull { it.resolutionHeight == targetHeight || it.name.contains("$targetHeight") }
                    ?: variants.minByOrNull { abs(it.resolutionHeight - targetHeight) }
                    ?: variants.maxByOrNull { it.bandwidth }
                    ?: variants.first()
            } else {
                variants.maxByOrNull { it.bandwidth } ?: variants.firstOrNull()
            }

            val tracksToDownload = mutableListOf<AudioTrackEntry>()
            if (chosenVariant != null && audioTracks.isNotEmpty()) {
                val groupTracks = if (chosenVariant.audioGroupId != null) {
                    audioTracks.filter { it.groupId == chosenVariant.audioGroupId }
                } else audioTracks

                val effectiveTracks = if (groupTracks.isNotEmpty()) groupTracks else audioTracks
                val parsedSelection = DownloadAudioInspector.parseHlsAudioSelection(preferredAudio)
                val prefTrim = preferredAudio?.trim().orEmpty()
                val explicitAllAudio = parsedSelection?.isAllAudio == true ||
                    prefTrim.equals("MULTI", ignoreCase = true) ||
                    prefTrim.contains("MULTI-AUDIO", ignoreCase = true) ||
                    prefTrim.contains("Multi Audio", ignoreCase = true) ||
                    prefTrim.equals(DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN, ignoreCase = true) ||
                    prefTrim.endsWith("::${DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN}", ignoreCase = true)

                if (explicitAllAudio) {
                    val baseGroup = effectiveTracks.ifEmpty { audioTracks }
                    val extraByLang = audioTracks.filter { cand ->
                        val cl = cand.language?.lowercase().orEmpty()
                        val cn = cand.name.lowercase()
                        baseGroup.none { ex ->
                            (cl.isNotBlank() && ex.language.equals(cl, true)) ||
                                (cn.isNotBlank() && ex.name.equals(cn, true))
                        }
                    }
                    tracksToDownload.addAll((baseGroup + extraByLang).distinctBy { it.uri })
                } else {
                    val uriMatch = parsedSelection?.uri?.let { wantUri ->
                        effectiveTracks.firstOrNull { it.uri == wantUri }
                            ?: audioTracks.firstOrNull { it.uri == wantUri }
                    }
                    val chosenSingle = uriMatch ?: run {
                        val candidatePool = effectiveTracks.ifEmpty { audioTracks }
                        val idxInEffective = DownloadAudioInspector.selectBestSingleTrackIndex(
                            candidatePool.map { Triple(it.name, it.language, it.isDefault) },
                            preferredAudio
                        )
                        val fromEff = idxInEffective?.let { candidatePool.getOrNull(it) }
                        if (fromEff != null) {
                            fromEff
                        } else {
                            val idxAll = DownloadAudioInspector.selectBestSingleTrackIndex(
                                audioTracks.map { Triple(it.name, it.language, it.isDefault) },
                                preferredAudio
                            )
                            idxAll?.let { audioTracks.getOrNull(it) }
                        }
                    }
                    if (chosenSingle != null) {
                        tracksToDownload.add(chosenSingle)
                    }
                }
            }

            val videoMediaInfo = if (chosenVariant != null) {
                parseHlsMediaPlaylist(chosenVariant.uri, headers, isAudio = false, isCancelled = isCancelled)
            } else {
                parseHlsMediaPlaylist(playlistUrl, headers, isAudio = false, isCancelled = isCancelled)
            }

            val parsedAudioTracks = mutableListOf<HlsAudioTrackInfo>()
            tracksToDownload.forEachIndexed { idx, track ->
                if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Cancelled")
                if (track.uri != chosenVariant?.uri) {
                    try {
                        val aMedia = parseHlsMediaPlaylist(track.uri, headers, isAudio = true, isCancelled = isCancelled)
                        parsedAudioTracks.add(
                            HlsAudioTrackInfo(
                                index = idx,
                                name = track.name.ifBlank { "Audio $idx" },
                                groupId = track.groupId.ifBlank { "audio" },
                                language = track.language,
                                isDefault = track.isDefault || (idx == 0 && tracksToDownload.none { it.isDefault }),
                                mediaInfo = aMedia
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Cancelled")
                        Log.w(TAG, "Failed to parse audio playlist ${track.uri}: ${e.message}")
                    }
                }
            }

            return@withContext videoMediaInfo.copy(audioTracks = parsedAudioTracks)
        }

        // Already a media playlist
        parseHlsMediaPlaylist(playlistUrl, headers, isAudio = false, isCancelled = isCancelled)
    }

    /**
     * Parses a single HLS Media Playlist into segment metadata.
     */
    private suspend fun parseHlsMediaPlaylist(
        playlistUrl: String,
        headers: Map<String, String>,
        isAudio: Boolean = false,
        isCancelled: () -> Boolean = { false }
    ): HlsMediaInfo = withContext(Dispatchers.IO) {
        val content = downloadString(playlistUrl, headers, isCancelled)
        val lines = content.lines().map { it.trim() }.filter { it.isNotBlank() }

        val segments = mutableListOf<HlsSegment>()
        var currentKeyUri: String? = null
        var currentKeyIv: ByteArray? = null
        var currentDuration = 0.0
        var totalDuration = 0.0
        var currentByteRangeOffset: Long? = null
        var currentByteRangeLength: Long? = null
        var lastByteRangeEnd: Long = 0L
        var initSegmentUri: String? = null
        var isFragmentedMp4 = false
        var isEncrypted = false
        var mediaSequence = 0L

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.removePrefix("#EXT-X-MEDIA-SEQUENCE:").trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    isFragmentedMp4 = true
                    val uriMatch = Regex("URI=\"([^\"]+)\"").find(line)
                    if (uriMatch != null) {
                        initSegmentUri = resolveUrl(playlistUrl, uriMatch.groupValues[1])
                    }
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    isEncrypted = true
                    val methodMatch = Regex("METHOD=([A-Z0-9-]+)").find(line)
                    val method = methodMatch?.groupValues?.get(1) ?: "NONE"
                    if (method == "AES-128") {
                        val uriMatch = Regex("URI=\"([^\"]+)\"").find(line)
                        if (uriMatch != null) {
                            currentKeyUri = resolveUrl(playlistUrl, uriMatch.groupValues[1])
                        }
                        val ivMatch = Regex("IV=0x([0-9a-fA-F]+)").find(line)
                        if (ivMatch != null) {
                            currentKeyIv = hexStringToByteArray(ivMatch.groupValues[1])
                        } else {
                            currentKeyIv = null
                        }
                    } else if (method == "NONE") {
                        currentKeyUri = null
                        currentKeyIv = null
                    }
                }
                line.startsWith("#EXTINF:") -> {
                    val durStr = line.removePrefix("#EXTINF:").substringBefore(",").trim()
                    currentDuration = durStr.toDoubleOrNull() ?: 0.0
                    totalDuration += currentDuration
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val rangeStr = line.removePrefix("#EXT-X-BYTERANGE:").trim()
                    if (rangeStr.contains("@")) {
                        currentByteRangeLength = rangeStr.substringBefore("@").toLongOrNull()
                        currentByteRangeOffset = rangeStr.substringAfter("@").toLongOrNull()
                        if (currentByteRangeLength != null && currentByteRangeOffset != null) {
                            lastByteRangeEnd = currentByteRangeOffset + currentByteRangeLength
                        }
                    } else {
                        currentByteRangeLength = rangeStr.toLongOrNull()
                        currentByteRangeOffset = lastByteRangeEnd
                        if (currentByteRangeLength != null) {
                            lastByteRangeEnd += currentByteRangeLength
                        }
                    }
                }
                !line.startsWith("#") && line.isNotBlank() -> {
                    val segUri = resolveUrl(playlistUrl, line)
                    if (segUri.endsWith(".m4s", ignoreCase = true) || segUri.contains(".m4s?", ignoreCase = true)) {
                        isFragmentedMp4 = true
                    }
                    val seqNum = mediaSequence + segments.size
                    segments.add(
                        HlsSegment(
                            index = segments.size,
                            uri = segUri,
                            durationSec = currentDuration,
                            byteRangeOffset = currentByteRangeOffset,
                            byteRangeLength = currentByteRangeLength,
                            keyUri = currentKeyUri,
                            keyIv = currentKeyIv,
                            sequenceNumber = seqNum,
                            isAudio = isAudio
                        )
                    )
                    currentByteRangeOffset = null
                    currentByteRangeLength = null
                }
            }
        }

        HlsMediaInfo(
            isMaster = false,
            targetUrl = playlistUrl,
            initSegmentUri = initSegmentUri,
            isFragmentedMp4 = isFragmentedMp4,
            segments = segments,
            isEncrypted = isEncrypted,
            totalDurationSec = totalDuration
        )
    }

    private suspend inline fun <T> executeCancellable(
        req: Request,
        crossinline isCancelled: () -> Boolean,
        block: (Response) -> T
    ): T {
        val job = currentCoroutineContext()[Job]
        if (isCancelled() || job?.isCancelled == true) {
            throw CancellationException("Download cancelled")
        }
        val call = client.newCall(req)
        val handle = job?.invokeOnCompletion { call.cancel() }
        return try {
            if (isCancelled() || job?.isCancelled == true) {
                call.cancel()
                throw CancellationException("Download cancelled")
            }
            call.execute().use { resp ->
                if (isCancelled() || job?.isCancelled == true) {
                    throw CancellationException("Download cancelled")
                }
                block(resp)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (isCancelled() || job?.isCancelled == true) {
                throw CancellationException("Download cancelled")
            }
            throw e
        } finally {
            handle?.dispose()
        }
    }

    private suspend fun downloadSegmentBytesWithRetry(
        segment: HlsSegment,
        headers: Map<String, String>,
        isCancelled: () -> Boolean,
        maxRetries: Int = 8
    ): ByteArray = withContext(Dispatchers.IO) {
        var lastErr: Exception? = null
        for (attempt in 1..maxRetries) {
            if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Cancelled")
            try {
                val reqBuilder = Request.Builder()
                    .url(segment.uri)
                    .header("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)

                headers.forEach { (k, v) ->
                    if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Range", ignoreCase = true)) {
                        reqBuilder.header(k, v)
                    }
                }

                if (segment.byteRangeLength != null && segment.byteRangeOffset != null) {
                    val end = segment.byteRangeOffset + segment.byteRangeLength - 1
                    reqBuilder.header("Range", "bytes=${segment.byteRangeOffset}-$end")
                }

                return@withContext executeCancellable(reqBuilder.build(), isCancelled) { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code} downloading segment ${segment.index}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty segment body")
                    body.bytes()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Cancelled")
                lastErr = e
                Log.w(TAG, "Segment ${segment.index} attempt $attempt/$maxRetries failed: ${e.message}")
                if (attempt < maxRetries) {
                    kotlinx.coroutines.delay(1000L * attempt)
                }
            }
        }
        throw lastErr ?: IllegalStateException("Failed to download segment ${segment.index}")
    }

    private suspend fun downloadDirectFile(
        url: String,
        destFile: File,
        headers: Map<String, String>,
        directThreadCount: Int = 4,
        isCancelled: () -> Boolean,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long, speedFormatted: String, completedSegments: Int, totalSegments: Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val metaFile = File(destFile.parentFile, "${destFile.name}.tmp.meta.json")
        val chunksFile = File(destFile.parentFile, "${destFile.name}.tmp.chunks.json")

        val host = try { URI(url).host ?: "" } catch (_: Exception) { "" }
        val isWebMb = url.contains("bcdnxw") || url.contains("hakunaymatata.com/bt/")
        val isNativeMb = (host.contains("hakunaymatata") || host.contains("aoneroom") || host.contains("febbox") || url.contains("hakunaymatata") || url.contains("aoneroom")) && !isWebMb

        val strategies = mutableListOf<Map<String, String>>()
        if (isNativeMb) {
            strategies.add(mapOf("User-Agent" to "ExoPlayerLib/2.19.1", "Accept" to "*/*"))
            strategies.add(mapOf("User-Agent" to "ExoPlayerLib/2.18.5", "Accept" to "*/*"))
            strategies.add(mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36", "Referer" to "https://123moviesfree.club/", "Accept" to "*/*"))
        } else if (isWebMb) {
            strategies.add(mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36", "Referer" to "https://123moviesfree.club/", "Accept" to "*/*"))
            strategies.add(mapOf("User-Agent" to "ExoPlayerLib/2.19.1", "Accept" to "*/*"))
        } else {
            if (headers.isNotEmpty()) {
                strategies.add(headers)
            }
            strategies.add(mapOf("User-Agent" to "ExoPlayerLib/2.19.1", "Accept" to "*/*"))
            strategies.add(mapOf("User-Agent" to DEFAULT_UA, "Accept" to "*/*"))
        }

        fun readSavedMeta(): Triple<String, String, Long>? {
            if (!metaFile.exists()) return null
            return runCatching {
                val o = org.json.JSONObject(metaFile.readText(Charsets.UTF_8))
                Triple(o.optString("url"), o.optString("etag"), o.optLong("totalBytes", -1L))
            }.getOrNull()
        }

        fun writeSavedMeta(etag: String, totalBytes: Long) {
            runCatching {
                metaFile.writeText(
                    org.json.JSONObject()
                        .put("url", url)
                        .put("etag", etag)
                        .put("totalBytes", totalBytes)
                        .toString(),
                    Charsets.UTF_8
                )
            }
        }

        var lastException: Exception? = null
        for (strategyHeaders in strategies) {
            if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
            val sanitizedHeaders = strategyHeaders.filterKeys { !it.equals("Range", ignoreCase = true) }

            var successful = false
            try {
                // Probe Range capability + Content-Length + ETag cleanly via 1-byte Range request
                var acceptsRanges = false
                var totalBytes = -1L
                var serverEtag = ""
                var authBlocked = false
                var probeSucceeded = false

                val probeBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=0-0")
                    .header("Accept-Encoding", "identity")
                sanitizedHeaders.forEach { (k, v) -> probeBuilder.header(k, v) }

                try {
                    executeCancellable(probeBuilder.build(), isCancelled) { pResp ->
                        if (pResp.code in listOf(401, 403, 428, 429)) {
                            authBlocked = true
                            lastException = IllegalStateException("HTTP ${pResp.code} probing video")
                            return@executeCancellable
                        }
                        if (pResp.code == 410 || pResp.code == 404) {
                            throw IllegalStateException("HTTP ${pResp.code} resource expired or not found")
                        }
                        if (pResp.isSuccessful || pResp.code == 206) {
                            probeSucceeded = true
                            serverEtag = pResp.header("ETag").orEmpty()
                            acceptsRanges = pResp.code == 206 || pResp.header("Accept-Ranges").equals("bytes", ignoreCase = true)
                            totalBytes = parseContentRangeTotal(pResp.header("Content-Range"))
                                ?: pResp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 1L }
                                ?: -1L
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                    Log.w(TAG, "Direct probe failed: ${e.message}")
                }
                if (authBlocked) continue

                val savedMeta = readSavedMeta()
                val sameResource = savedMeta == null || isSameSavedResource(
                    url = url,
                    savedUrl = savedMeta.first,
                    serverEtag = serverEtag,
                    savedEtag = savedMeta.second,
                    totalBytes = totalBytes,
                    savedTotalBytes = savedMeta.third,
                    probeSucceeded = probeSucceeded
                )
                if (!sameResource) {
                    if (tempFile.exists()) tempFile.delete()
                    if (chunksFile.exists()) chunksFile.delete()
                }
                val effTotalForMeta = if (totalBytes > 0L) totalBytes else savedMeta?.third ?: -1L
                val effEtagForMeta = serverEtag.ifBlank { savedMeta?.second.orEmpty() }
                if (probeSucceeded || savedMeta == null) {
                    writeSavedMeta(effEtagForMeta, effTotalForMeta)
                }

                val isRateLimitedFileHost = url.contains("pixeldra", ignoreCase = true) ||
                    url.contains("gofile", ignoreCase = true) ||
                    url.contains("fuckingfast", ignoreCase = true)
                val effectiveDirectThreads = if (isRateLimitedFileHost) directThreadCount.coerceIn(1, 2) else directThreadCount.coerceIn(2, 8)
                val hasPartialChunks = chunksFile.exists() && tempFile.exists()
                val effectiveChunkTotal = if (totalBytes > 0L) totalBytes else savedMeta?.third ?: -1L
                val useParallelChunks = (hasPartialChunks && (acceptsRanges || !probeSucceeded) && effectiveChunkTotal > 0L) ||
                    (effectiveDirectThreads > 1 && acceptsRanges && effectiveChunkTotal > 20L * 1024L * 1024L && !tempFile.exists())

                if (useParallelChunks && effectiveChunkTotal > 0L) {
                    val ranOk = try {
                        downloadDirectMultiThread(
                            url = url,
                            tempFile = tempFile,
                            chunksFile = chunksFile,
                            strategyHeaders = sanitizedHeaders,
                            totalBytes = effectiveChunkTotal,
                            threadCount = if (hasPartialChunks) effectiveDirectThreads.coerceAtLeast(1) else effectiveDirectThreads,
                            isCancelled = isCancelled,
                            onProgress = onProgress
                        )
                        true
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Exception) {
                        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                        Log.w(TAG, "Multi-thread chunk download fell back: ${err.message}")
                        lastException = err
                        false
                    }

                    if (ranOk) {
                        successful = true
                    } else {
                        val savedChunkBytes = readChunkedProgressBytes(chunksFile)
                        if (savedChunkBytes <= 0L) {
                            // Zero chunk bytes written cleanly; remove sparse skeleton before single-stream fallback
                            if (tempFile.exists()) tempFile.delete()
                            if (chunksFile.exists()) chunksFile.delete()
                        } else {
                            // Partial chunks already written on disk: NEVER wipe or overwrite!
                            // Retry with next header strategy or fail cleanly so user can Resume from saved cursors.
                            continue
                        }
                    }
                }

                if (!successful) {
                    // Safety guard: never run single-stream append over a sparse multi-chunk file
                    if (chunksFile.exists()) {
                        val savedChunkBytes = readChunkedProgressBytes(chunksFile)
                        if (savedChunkBytes > 0L) {
                            lastException = lastException ?: IllegalStateException("Paused chunk download awaiting Range support")
                            continue
                        } else {
                            tempFile.delete()
                            chunksFile.delete()
                        }
                    }
                    var existingBytes = if (sameResource && tempFile.exists()) tempFile.length() else 0L
                    val knownTotal = effectiveChunkTotal
                    if (knownTotal > 0L && existingBytes == knownTotal) {
                        successful = true
                    } else {
                        if (knownTotal > 0L && existingBytes > knownTotal) {
                            tempFile.delete()
                            existingBytes = 0L
                        }
                        val reqBuilder = Request.Builder()
                            .url(url)
                            .header("Accept-Encoding", "identity")
                        sanitizedHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
                        if (existingBytes > 0L && (acceptsRanges || !probeSucceeded)) {
                            reqBuilder.header("Range", "bytes=$existingBytes-")
                        }

                        executeCancellable(reqBuilder.build(), isCancelled) { response ->
                            if (response.code == 416) {
                                val rangeTot = parseContentRangeTotal(response.header("Content-Range"))
                                if (rangeTot != null && existingBytes == rangeTot && existingBytes > 0L) {
                                    successful = true
                                    return@executeCancellable
                                }
                                if (existingBytes > 0L) {
                                    tempFile.delete()
                                    existingBytes = 0L
                                    lastException = IllegalStateException("HTTP 416 Range mismatch")
                                    return@executeCancellable
                                }
                            }
                            if (response.code in listOf(428, 429, 403, 401)) {
                                Log.w(TAG, "Direct download got HTTP ${response.code} with UA '${sanitizedHeaders["User-Agent"]}', trying next strategy...")
                                lastException = IllegalStateException("HTTP ${response.code} downloading video")
                                return@executeCancellable
                            }
                            if (!response.isSuccessful) {
                                throw IllegalStateException("HTTP ${response.code} downloading video")
                            }

                            val rangeStart = if (response.code == 206) {
                                parseContentRangeStart(response.header("Content-Range")) ?: existingBytes
                            } else {
                                0L
                            }
                            val isPartialAppend = response.code == 206 && existingBytes > 0L && rangeStart == existingBytes
                            val isPartialSeekOverwrite = response.code == 206 && existingBytes > 0L && rangeStart in 0L until existingBytes
                            val body = response.body ?: throw IllegalStateException("Empty body")
                            val rawLen = body.contentLength()
                            val finalTotal = parseContentRangeTotal(response.header("Content-Range"))
                                ?: knownTotal.takeIf { it > 0L }
                                ?: if (rawLen > 0L) rangeStart + rawLen else -1L

                            if (response.code == 200 && tempFile.exists()) {
                                // Upstream ignored Range and is serving byte 0..EOF
                                tempFile.delete()
                            }
                            writeSavedMeta(response.header("ETag").orEmpty().ifBlank { effEtagForMeta }, finalTotal)

                            var downloadedBytes = if (isPartialAppend || isPartialSeekOverwrite) rangeStart else 0L
                            var sessionBytes = 0L
                            val startTime = System.currentTimeMillis()
                            var lastReportTime = 0L
                            val buffer = ByteArray(64 * 1024)

                            val outStream = if (isPartialSeekOverwrite) {
                                null
                            } else {
                                FileOutputStream(tempFile, isPartialAppend)
                            }
                            val seekRaf = if (isPartialSeekOverwrite) {
                                java.io.RandomAccessFile(tempFile, "rw").apply { seek(rangeStart) }
                            } else {
                                null
                            }
                            try {
                                body.byteStream().use { input ->
                                    while (true) {
                                        if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        if (seekRaf != null) {
                                            seekRaf.write(buffer, 0, read)
                                        } else {
                                            outStream!!.write(buffer, 0, read)
                                        }
                                        downloadedBytes += read
                                        sessionBytes += read

                                        val now = System.currentTimeMillis()
                                        if (!isCancelled() && (now - lastReportTime > 200)) {
                                            lastReportTime = now
                                            val elapsedSec = (now - startTime) / 1000.0
                                            val speed = if (elapsedSec > 0.4) (sessionBytes / elapsedSec).toLong() else 0L
                                            val rawProg2 = if (finalTotal > 0L) (downloadedBytes.toFloat() / finalTotal).coerceIn(0f, 0.99f) else 0.05f
                                            val progress = if (rawProg2.isNaN() || !rawProg2.isFinite()) 0.05f else rawProg2
                                            onProgress(progress, downloadedBytes, if (finalTotal > 0L) finalTotal else 0L, formatSpeed(speed), 1, 1)
                                        }
                                    }
                                    outStream?.flush()
                                }
                            } finally {
                                runCatching { outStream?.close() }
                                runCatching { seekRaf?.close() }
                            }
                            successful = true
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isCancelled() || !coroutineContext.isActive) throw CancellationException("Download cancelled")
                lastException = e
                Log.w(TAG, "Direct download attempt failed: ${e.message}")
            }

            if (successful && tempFile.exists() && tempFile.length() > 0L) {
                if (destFile.exists()) destFile.delete()
                val renamed = tempFile.renameTo(destFile)
                if (!renamed) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }
                metaFile.delete()
                chunksFile.delete()
                val finalLen = destFile.length()
                if (!isCancelled()) {
                    onProgress(1.0f, finalLen, finalLen, "Completed", 1, 1)
                }
                return@withContext
            }
        }

        throw lastException ?: IllegalStateException("Failed to download video file")
    }

    private suspend fun downloadDirectMultiThread(
        url: String,
        tempFile: File,
        chunksFile: File,
        strategyHeaders: Map<String, String>,
        totalBytes: Long,
        threadCount: Int,
        isCancelled: () -> Boolean,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long, speedFormatted: String, completedSegments: Int, totalSegments: Int) -> Unit
    ) = coroutineScope {
        var baseRanges = computeChunkRanges(totalBytes, threadCount)
        var cursors = LongArray(baseRanges.size) { idx -> baseRanges[idx].first }
        if (chunksFile.exists()) {
            runCatching {
                val arr = org.json.JSONArray(chunksFile.readText(Charsets.UTF_8))
                if (arr.length() > 0) {
                    // Always honor persisted chunk boundaries even if threadCount setting changed between pause and resume
                    val loadedRanges = ArrayList<LongRange>(arr.length())
                    val loadedCursors = LongArray(arr.length())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: throw IllegalStateException("Invalid chunk entry")
                        val s = o.optLong("start", 0L)
                        val e = o.optLong("end", -1L)
                        val c = o.optLong("cursor", s).coerceIn(s, e + 1L)
                        loadedRanges.add(s..e)
                        loadedCursors[i] = c
                    }
                    if (loadedRanges.isNotEmpty() && loadedRanges.last().last == totalBytes - 1L) {
                        baseRanges = loadedRanges
                        cursors = loadedCursors
                    }
                }
            }
        }

        val initialDone = baseRanges.indices.sumOf { i -> (cursors[i] - baseRanges[i].first).coerceAtLeast(0L) }
        val totalDownloaded = AtomicLong(initialDone)
        val sessionDownloaded = AtomicLong(0L)
        val startTime = System.currentTimeMillis()
        val lastReportMs = AtomicLong(0L)
        val checkpointLock = Any()

        fun saveChunkCheckpoints(force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (!force && now - lastReportMs.get() < 350L) return
            synchronized(checkpointLock) {
                runCatching {
                    val arr = org.json.JSONArray()
                    baseRanges.indices.forEach { i ->
                        arr.put(
                            org.json.JSONObject()
                                .put("start", baseRanges[i].first)
                                .put("cursor", cursors[i])
                                .put("end", baseRanges[i].last)
                        )
                    }
                    chunksFile.writeText(arr.toString(), Charsets.UTF_8)
                }
            }
        }

        if (!tempFile.exists() || tempFile.length() != totalBytes) {
            java.io.RandomAccessFile(tempFile, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
        }
        if (!chunksFile.exists()) {
            saveChunkCheckpoints(force = true)
        }

        val channel = java.io.RandomAccessFile(tempFile, "rw").channel
        try {
            val sem = Semaphore(threadCount)
            val jobs = baseRanges.indices.map { idx ->
                async(Dispatchers.IO) {
                    sem.withPermit {
                        if (isCancelled() || !isActive) throw CancellationException("Download cancelled")
                        val rangeEnd = baseRanges[idx].last
                        var writePos = cursors[idx]
                        if (writePos > rangeEnd) return@withPermit

                        val req = Request.Builder()
                            .url(url)
                            .header("Range", "bytes=$writePos-$rangeEnd")
                            .header("Accept-Encoding", "identity")
                        strategyHeaders.forEach { (k, v) ->
                            if (!k.equals("Range", ignoreCase = true)) req.header(k, v)
                        }

                        executeCancellable(req.build(), isCancelled) { resp ->
                            if (resp.code != 206) {
                                throw IllegalStateException("Server did not honor chunk Range (HTTP ${resp.code})")
                            }
                            val body = resp.body ?: throw IllegalStateException("Empty chunk body")
                            val buf = ByteArray(64 * 1024)
                            body.byteStream().use { inp ->
                                while (writePos <= rangeEnd) {
                                    if (isCancelled() || !isActive) throw CancellationException("Download cancelled")
                                    val maxNeed = ((rangeEnd - writePos) + 1L).coerceAtMost(buf.size.toLong()).toInt()
                                    val n = inp.read(buf, 0, maxNeed)
                                    if (n <= 0) break
                                    val bb = java.nio.ByteBuffer.wrap(buf, 0, n)
                                    var posOffset = 0
                                    while (bb.hasRemaining()) {
                                        val written = channel.write(bb, writePos + posOffset)
                                        if (written <= 0) break
                                        posOffset += written
                                    }
                                    writePos += n
                                    cursors[idx] = writePos
                                    val curTotal = totalDownloaded.addAndGet(n.toLong())
                                    val sessTotal = sessionDownloaded.addAndGet(n.toLong())

                                    val now = System.currentTimeMillis()
                                    val prev = lastReportMs.get()
                                    if (!isCancelled() && now - prev > 220L && lastReportMs.compareAndSet(prev, now)) {
                                        saveChunkCheckpoints(force = false)
                                        val elapsedSec = (now - startTime) / 1000.0
                                        val speed = if (elapsedSec > 0.4) (sessTotal / elapsedSec).toLong() else 0L
                                        val prog = (curTotal.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                                        val doneChunks = baseRanges.indices.count { c -> cursors[c] > baseRanges[c].last }
                                        onProgress(prog, curTotal, totalBytes, "${formatSpeed(speed)} · ${threadCount}x", doneChunks, baseRanges.size)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            jobs.awaitAll()
        } finally {
            runCatching { channel.force(true) }
            runCatching { channel.close() }
            saveChunkCheckpoints(force = true)
        }
    }

    private fun decryptAes128(
        encryptedData: ByteArray,
        key: ByteArray,
        iv: ByteArray?,
        sequenceNumber: Long
    ): ByteArray {
        val effectiveIv = iv ?: ByteBufferSequenceToIv(sequenceNumber)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val secretKey = SecretKeySpec(key, "AES")
        val ivSpec = IvParameterSpec(effectiveIv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec)
        return cipher.doFinal(encryptedData)
    }

    private fun ByteBufferSequenceToIv(seq: Long): ByteArray {
        val iv = ByteArray(16)
        var temp = seq
        for (i in 15 downTo 8) {
            iv[i] = (temp and 0xFF).toByte()
            temp = temp shr 8
        }
        return iv
    }

    private fun hexStringToByteArray(s: String): ByteArray {
        val len = s.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(s[i], 16) shl 4) + Character.digit(s[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private suspend fun downloadString(
        url: String,
        headers: Map<String, String>,
        isCancelled: () -> Boolean = { false }
    ): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)
        headers.forEach { (k, v) ->
            if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Range", ignoreCase = true)) {
                req.header(k, v)
            }
        }
        executeCancellable(req.build(), isCancelled) { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} from $url")
            resp.body?.string() ?: ""
        }
    }

    private suspend fun downloadBytes(
        url: String,
        headers: Map<String, String>,
        isCancelled: () -> Boolean = { false }
    ): ByteArray = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)
        headers.forEach { (k, v) ->
            if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Range", ignoreCase = true)) {
                req.header(k, v)
            }
        }
        executeCancellable(req.build(), isCancelled) { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} from $url")
            resp.body?.bytes() ?: ByteArray(0)
        }
    }

    private suspend fun sniffStreamKind(
        url: String,
        headers: Map<String, String>,
        formatHint: String? = null,
        isCancelled: () -> Boolean = { false }
    ): Pair<Boolean, String> {
        val cleanPath = url.substringBefore("?").lowercase()
        val hintLower = formatHint?.trim()?.lowercase().orEmpty()
        if (cleanPath.endsWith(".m3u8") || hintLower == "hls") return true to "mp4"
        if (cleanPath.endsWith(".7z") || hintLower == "7z") return false to "7z"
        if (cleanPath.endsWith(".rar") || hintLower == "rar") return false to "rar"
        if (cleanPath.endsWith(".zip") || url.contains(".zip", ignoreCase = true) || hintLower == "zip") return false to "zip"
        if (cleanPath.endsWith(".mkv") || url.contains(".mkv", ignoreCase = true) || hintLower == "mkv") return false to "mkv"
        if (cleanPath.endsWith(".webm") || hintLower == "webm") return false to "webm"
        if (cleanPath.endsWith(".mp4")) return false to "mp4"

        // Quick byte-range peek so extensionless CDNs (R2, Google CDN, Pixeldrain, HubCloud, Workers) and proxy HLS URLs are detected accurately
        val peeked = try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)
                .header("Range", "bytes=0-511")
                .apply {
                    headers.forEach { (k, v) ->
                        if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Range", ignoreCase = true)) {
                            header(k, v)
                        }
                    }
                }
                .build()
            executeCancellable(req, isCancelled) { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@executeCancellable null
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                val disp = resp.header("Content-Disposition").orEmpty().lowercase()
                val buf = ByteArray(64)
                val stream = resp.body.byteStream()
                var totalRead = 0
                while (totalRead < buf.size) {
                    val read = stream.read(buf, totalRead, buf.size - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                val headText = if (totalRead > 0) String(buf, 0, totalRead, Charsets.UTF_8).trimStart() else ""
                val isEbmlMkv = totalRead >= 4 && buf[0] == 0x1A.toByte() && buf[1] == 0x45.toByte() && buf[2] == 0xDF.toByte() && buf[3] == 0xA3.toByte()
                val isFtypMp4 = totalRead >= 8 && buf[4] == 'f'.code.toByte() && buf[5] == 't'.code.toByte() && buf[6] == 'y'.code.toByte() && buf[7] == 'p'.code.toByte()
                val isPkZip = totalRead >= 2 && buf[0] == 0x50.toByte() && buf[1] == 0x4B.toByte()
                val isRarArc = totalRead >= 4 && buf[0] == 0x52.toByte() && buf[1] == 0x61.toByte() && buf[2] == 0x72.toByte() && buf[3] == 0x21.toByte()
                val is7zArc = totalRead >= 4 && buf[0] == 0x37.toByte() && buf[1] == 0x7A.toByte() && buf[2] == 0xBC.toByte() && buf[3] == 0xAF.toByte()
                when {
                    ct.contains("mpegurl") || headText.startsWith("#EXTM3U") -> true to "mp4"
                    ct.contains("x-7z") || disp.contains(".7z") || is7zArc -> false to "7z"
                    ct.contains("rar") || disp.contains(".rar") || isRarArc -> false to "rar"
                    ct.contains("zip") || disp.contains(".zip") || isPkZip -> false to "zip"
                    ct.contains("matroska") || ct.contains("webm") || disp.contains(".mkv") || isEbmlMkv -> false to "mkv"
                    isFtypMp4 || disp.contains(".mp4") -> false to "mp4"
                    ct.contains("video/") || ct.contains("octet-stream") -> false to if (hintLower in setOf("mkv", "zip", "rar", "7z", "webm")) hintLower else "mp4"
                    else -> null
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            if (isCancelled()) throw CancellationException("Download cancelled")
            null
        }

        if (peeked != null) return peeked

        val low = url.lowercase()
        val isExplicitDirectFmt = hintLower in setOf("mkv", "mp4", "webm", "zip", "rar", "7z")
        val isLikelyBinary = isExplicitDirectFmt ||
            low.contains("googleusercontent") || low.contains("r2.dev") ||
            low.contains("r2.cloudflarestorage") || low.contains("pixeldrain") ||
            low.contains("hakunaymatata") || low.contains("aoneroom") ||
            low.contains("workers.dev") || low.contains("hubcloud") ||
            low.contains("fsl") || low.contains("gpdl") ||
            low.contains("busycdn") || low.contains("instadl") ||
            low.contains("gofile") || low.contains("cloudpaglu")
        return if (isLikelyBinary) (false to if (low.contains(".mkv") || hintLower == "mkv") "mkv" else "mp4") else (true to "mp4")
    }

    private fun resolveUrl(baseUrl: String, relativeUrl: String): String {
        if (relativeUrl.startsWith("http://") || relativeUrl.startsWith("https://")) {
            return relativeUrl
        }
        return try {
            val base = URI(baseUrl)
            base.resolve(relativeUrl).toString()
        } catch (_: Exception) {
            if (relativeUrl.startsWith("/")) {
                val uri = try { android.net.Uri.parse(baseUrl) } catch (_: Exception) { null }
                if (uri != null && !uri.scheme.isNullOrBlank() && !uri.host.isNullOrBlank()) {
                    val portStr = if (uri.port != -1) ":${uri.port}" else ""
                    "${uri.scheme}://${uri.host}$portStr$relativeUrl"
                } else {
                    val idx = baseUrl.indexOf("://")
                    if (idx != -1) {
                        val nextSlash = baseUrl.indexOf("/", idx + 3)
                        val hostPart = if (nextSlash != -1) baseUrl.substring(0, nextSlash) else baseUrl
                        "$hostPart$relativeUrl"
                    } else {
                        "$baseUrl$relativeUrl"
                    }
                }
            } else {
                val lastSlash = baseUrl.lastIndexOf('/')
                if (lastSlash != -1) {
                    baseUrl.substring(0, lastSlash + 1) + relativeUrl
                } else {
                    "$baseUrl/$relativeUrl"
                }
            }
        }
    }

    private fun generateOfflineM3u8(outputDir: File, mediaInfo: HlsMediaInfo, isFmp4: Boolean) {
        try {
            val segmentsDir = File(outputDir, "segments")
            val audioTracks = mediaInfo.audioTracks
            val ext = if (isFmp4) "m4s" else "ts"
            val hlsVersion = if (isFmp4) 7 else 3

            val videoInitFile = File(segmentsDir, "video_init.mp4")
            val hasVideoInit = isFmp4 && videoInitFile.exists() && videoInitFile.length() > 0

            if (audioTracks.isNotEmpty()) {
                // 1. Write video_playlist.m3u8
                val videoPlFile = File(outputDir, "video_playlist.m3u8")
                val vSb = StringBuilder()
                vSb.append("#EXTM3U\n#EXT-X-VERSION:$hlsVersion\n#EXT-X-TARGETDURATION:15\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n")
                if (hasVideoInit) {
                    vSb.append("#EXT-X-MAP:URI=\"segments/video_init.mp4\"\n")
                }
                for (seg in mediaInfo.segments) {
                    vSb.append("#EXTINF:${seg.durationSec},\nsegments/video_seg_${String.format("%05d", seg.index)}.$ext\n")
                }
                vSb.append("#EXT-X-ENDLIST\n")
                videoPlFile.writeText(vSb.toString())

                // 2. Write audio_playlist_${trackIdx}.m3u8 for each track
                for (track in audioTracks) {
                    val trackIdx = track.index
                    val isTrackFmp4 = track.mediaInfo.isFragmentedMp4 || track.mediaInfo.initSegmentUri != null || isFmp4
                    val audioExt = if (isTrackFmp4) "m4s" else "aac"
                    val audioInitFile = File(segmentsDir, "audio_${trackIdx}_init.mp4")
                    val hasAudioInit = isTrackFmp4 && audioInitFile.exists() && audioInitFile.length() > 0

                    val audioPlFile = File(outputDir, "audio_playlist_${trackIdx}.m3u8")
                    val aSb = StringBuilder()
                    aSb.append("#EXTM3U\n#EXT-X-VERSION:${if (isTrackFmp4) 7 else 3}\n#EXT-X-TARGETDURATION:15\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n")
                    if (hasAudioInit) {
                        aSb.append("#EXT-X-MAP:URI=\"segments/audio_${trackIdx}_init.mp4\"\n")
                    } else if (isTrackFmp4 && hasVideoInit) {
                        aSb.append("#EXT-X-MAP:URI=\"segments/video_init.mp4\"\n")
                    }
                    for (seg in track.mediaInfo.segments) {
                        aSb.append("#EXTINF:${seg.durationSec},\nsegments/audio_${trackIdx}_seg_${String.format("%05d", seg.index)}.$audioExt\n")
                    }
                    aSb.append("#EXT-X-ENDLIST\n")
                    audioPlFile.writeText(aSb.toString())
                }

                // 3. Write master playlist.m3u8 linking video and all audio tracks
                val masterPlFile = File(outputDir, "playlist.m3u8")
                val mSb = StringBuilder()
                mSb.append("#EXTM3U\n#EXT-X-VERSION:$hlsVersion\n")
                val hasExplicitDefault = audioTracks.any { it.isDefault }
                for ((listPos, track) in audioTracks.withIndex()) {
                    val trackIdx = track.index
                    val isSingle = audioTracks.size == 1
                    val isTrackDefault = track.isDefault || (!hasExplicitDefault && listPos == 0)
                    val defStr = if (isSingle || isTrackDefault) "YES" else "NO"
                    val forcedStr = if (isSingle) ",FORCED=YES" else ""
                    val langStr = if (!track.language.isNullOrBlank()) "LANGUAGE=\"${track.language}\"," else ""
                    val safeName = track.name.replace("\"", "")
                    mSb.append("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"$safeName\",DEFAULT=$defStr,AUTOSELECT=YES$forcedStr,${langStr}URI=\"audio_playlist_${trackIdx}.m3u8\"\n")
                }
                mSb.append("#EXT-X-STREAM-INF:BANDWIDTH=3000000,AUDIO=\"audio\"\n")
                mSb.append("video_playlist.m3u8\n")
                masterPlFile.writeText(mSb.toString())
            } else {
                val playlistFile = File(outputDir, "playlist.m3u8")
                val sb = StringBuilder()
                sb.append("#EXTM3U\n")
                sb.append("#EXT-X-VERSION:$hlsVersion\n")
                sb.append("#EXT-X-TARGETDURATION:15\n")
                sb.append("#EXT-X-MEDIA-SEQUENCE:0\n")
                sb.append("#EXT-X-PLAYLIST-TYPE:VOD\n")
                if (hasVideoInit) {
                    sb.append("#EXT-X-MAP:URI=\"segments/video_init.mp4\"\n")
                }

                for (seg in mediaInfo.segments) {
                    sb.append("#EXTINF:${seg.durationSec},\n")
                    sb.append("segments/video_seg_${String.format("%05d", seg.index)}.$ext\n")
                }
                sb.append("#EXT-X-ENDLIST\n")
                playlistFile.writeText(sb.toString())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write offline playlist.m3u8: ${e.message}")
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0) return ""
        val kb = bytesPerSec / 1024.0
        if (kb < 1024) return "${String.format("%.1f", kb)} KB/s"
        val mb = kb / 1024.0
        return "${String.format("%.1f", mb)} MB/s"
    }
}
