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
        const val DEFAULT_CHUNK_SIZE_BYTES = 512 * 1024 // 512 KB per bounded chunk
    }
}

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

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        closeUpstreamOnly()
        baseSpec = dataSpec
        currentPosition = dataSpec.position
        singleChunkOnly = false

        val requestedLen = dataSpec.length
        val firstChunkLen = if (requestedLen != C.LENGTH_UNSET.toLong()) {
            minOf(chunkSizeBytes.toLong(), requestedLen)
        } else {
            chunkSizeBytes.toLong()
        }

        val chunkSpec = dataSpec.buildUpon()
            .setPosition(currentPosition)
            .setLength(firstChunkLen)
            .build()

        val upstreamLen = upstream.open(chunkSpec)
        isUpstreamOpen = true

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

        var read = upstream.read(buffer, offset, length)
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
        }
        return read
    }

    private fun openNextChunk(): Boolean {
        val spec = baseSpec ?: return false
        val remaining = totalEndPosition - currentPosition
        if (remaining <= 0L) return false

        closeUpstreamOnly()
        val nextLen = minOf(chunkSizeBytes.toLong(), remaining)
        val chunkSpec = spec.buildUpon()
            .setPosition(currentPosition)
            .setLength(nextLen)
            .build()
        upstream.open(chunkSpec)
        isUpstreamOpen = true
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
