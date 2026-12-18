package com.nyyrox.aniverse.data.extractor

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Wraps an HTTP [DataSource.Factory] so adaptive YouTube streams are fetched in bounded
 * byte-range chunks (`Range: bytes=start-end`) instead of open-ended `bytes=0-` requests
 * that YouTube's googlevideo CDN rejects with HTTP 403.
 */
@OptIn(UnstableApi::class)
class YouTubeChunkedDataSourceFactory(
    private val upstreamFactory: DataSource.Factory,
    private val chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE_BYTES
) : DataSource.Factory {

    override fun createDataSource(): DataSource =
        YouTubeChunkedDataSource(upstreamFactory.createDataSource(), chunkSizeBytes)

    companion object {
        const val DEFAULT_CHUNK_SIZE_BYTES = 512 * 1024 // 512 KB bounded chunks avoid CDN 403s on short streams
        const val AUDIO_CHUNK_SIZE_BYTES = 256 * 1024
    }
}

private const val MAX_CHUNK_OPEN_RETRIES = 3
private const val MAX_READ_RECOVERIES = 2

@OptIn(UnstableApi::class)
private class YouTubeChunkedDataSource(
    private val upstream: DataSource,
    private val chunkSizeBytes: Int
) : DataSource {

    private var baseSpec: DataSpec? = null
    private var currentPosition: Long = 0L
    private var totalEndPosition: Long = C.LENGTH_UNSET.toLong()
    private var singleChunkOnly: Boolean = false
    private var isUpstreamOpen: Boolean = false

    private var chunkRecoveriesInRead: Int = 0

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    private fun openWithRetry(chunkSpec: DataSpec): Long {
        var lastErr: Exception? = null
        val backoffs = longArrayOf(250L, 600L)
        for (attempt in 0 until MAX_CHUNK_OPEN_RETRIES) {
            try {
                closeUpstreamOnly()
                val len = upstream.open(chunkSpec)
                isUpstreamOpen = true
                return len
            } catch (e: java.io.IOException) {
                lastErr = e
                closeUpstreamOnly()
                if (attempt < MAX_CHUNK_OPEN_RETRIES - 1) {
                    try {
                        Thread.sleep(backoffs.getOrElse(attempt) { 600L })
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw e
                    }
                }
            }
        }
        throw (lastErr ?: java.io.IOException("Failed to open YouTube chunk"))
    }

    override fun open(dataSpec: DataSpec): Long {
        closeUpstreamOnly()
        baseSpec = dataSpec
        currentPosition = dataSpec.position
        singleChunkOnly = false
        chunkRecoveriesInRead = 0

        val requestedLen = dataSpec.length
        var attemptChunk = if (requestedLen != C.LENGTH_UNSET.toLong()) {
            minOf(chunkSizeBytes.toLong(), requestedLen)
        } else {
            chunkSizeBytes.toLong()
        }

        var upstreamLen = -1L
        var openErr: java.io.IOException? = null
        // If CDN rejects a chunk >= file length with 403, step down to 256KB / 128KB
        for (step in 0..2) {
            val chunkSpec = dataSpec.buildUpon()
                .setPosition(currentPosition)
                .setLength(attemptChunk)
                .build()
            try {
                upstreamLen = openWithRetry(chunkSpec)
                openErr = null
                break
            } catch (e: java.io.IOException) {
                openErr = e
                val nextSize = attemptChunk / 2L
                if (nextSize < 65_536L) throw e
                attemptChunk = nextSize
            }
        }
        if (openErr != null) throw openErr

        val contentRange = upstream.responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
        val totalDocSize = parseDocumentSize(contentRange)

        if (totalDocSize > 0L) {
            totalEndPosition = if (requestedLen != C.LENGTH_UNSET.toLong()) {
                minOf(totalDocSize, currentPosition + requestedLen)
            } else {
                totalDocSize
            }
            return (totalEndPosition - currentPosition).coerceAtLeast(0L)
        }

        singleChunkOnly = true
        totalEndPosition = C.LENGTH_UNSET.toLong()
        return upstreamLen
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!singleChunkOnly && totalEndPosition != C.LENGTH_UNSET.toLong() && currentPosition >= totalEndPosition) {
            return C.RESULT_END_OF_INPUT
        }

        var read: Int
        while (true) {
            try {
                read = upstream.read(buffer, offset, length)
                break
            } catch (e: java.io.IOException) {
                if (chunkRecoveriesInRead >= MAX_READ_RECOVERIES || !reopenAtCurrentPosition()) {
                    throw e
                }
                chunkRecoveriesInRead++
            }
        }
        if (read == C.RESULT_END_OF_INPUT) {
            if (singleChunkOnly || totalEndPosition == C.LENGTH_UNSET.toLong() || currentPosition >= totalEndPosition) {
                return C.RESULT_END_OF_INPUT
            }
            if (!openNextChunk()) {
                return C.RESULT_END_OF_INPUT
            }
            read = upstream.read(buffer, offset, length)
        }

        if (read > 0) {
            currentPosition += read
            chunkRecoveriesInRead = 0
        }
        return read
    }

    private fun reopenAtCurrentPosition(): Boolean {
        val spec = baseSpec ?: return false
        val len = if (!singleChunkOnly && totalEndPosition != C.LENGTH_UNSET.toLong()) {
            val remaining = totalEndPosition - currentPosition
            if (remaining <= 0L) return false
            minOf(chunkSizeBytes.toLong(), remaining)
        } else {
            chunkSizeBytes.toLong()
        }
        val chunkSpec = spec.buildUpon()
            .setPosition(currentPosition)
            .setLength(len)
            .build()
        return try {
            openWithRetry(chunkSpec)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openNextChunk(): Boolean {
        val spec = baseSpec ?: return false
        val remaining = totalEndPosition - currentPosition
        if (remaining <= 0L) return false

        val nextLen = minOf(chunkSizeBytes.toLong(), remaining)
        val chunkSpec = spec.buildUpon()
            .setPosition(currentPosition)
            .setLength(nextLen)
            .build()
        openWithRetry(chunkSpec)
        return true
    }

    override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        baseSpec = null
        closeUpstreamOnly()
    }

    private fun closeUpstreamOnly() {
        if (isUpstreamOpen) {
            isUpstreamOpen = false
            try {
                upstream.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun parseDocumentSize(contentRange: String?): Long {
        if (contentRange.isNullOrBlank()) return -1L
        val slash = contentRange.lastIndexOf('/')
        if (slash < 0 || slash == contentRange.lastIndex) return -1L
        return contentRange.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }
}
