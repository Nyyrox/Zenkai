@file:Suppress("unused")

package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.app

class M3u8Helper {
    data class M3u8Stream(
        val streamUrl: String,
        val quality: Int? = null,
        val headers: Map<String, String> = mapOf()
    )

    companion object {
        @JvmField
        val `$stable`: Int = 0

        private val ENCRYPTED_KEY_REGEX = Regex("""#EXT-X-KEY""")
        private val BANDWIDTH_REGEX = Regex("""BANDWIDTH=(\d+)""")
        private val RESOLUTION_REGEX = Regex("""RESOLUTION=\d+x(\d+)""")

        suspend fun generateM3u8(
            source: String,
            streamUrl: String,
            referer: String,
            quality: Int? = null,
            headers: Map<String, String> = mapOf(),
            name: String = source
        ): List<ExtractorLink> {
            val combinedHeaders = buildMap {
                putAll(headers)
                if (referer.isNotBlank() && keys.none { it.equals("referer", ignoreCase = true) }) {
                    put("Referer", referer)
                }
            }
            val parsedStreams = runCatching {
                val body = app.get(streamUrl, referer = referer.ifBlank { null }, headers = combinedHeaders).text
                if (body.contains("#EXT-X-STREAM-INF")) {
                    parseMasterPlaylist(streamUrl, body, combinedHeaders)
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())

            val streams = parsedStreams.ifEmpty {
                listOf(M3u8Stream(streamUrl, quality, combinedHeaders))
            }

            return streams.map { st ->
                ExtractorLink(
                    source = source,
                    name = name,
                    url = st.streamUrl,
                    referer = referer,
                    quality = st.quality ?: quality ?: Qualities.Unknown.value,
                    type = ExtractorLinkType.M3U8,
                    headers = st.headers
                )
            }
        }

        private fun parseMasterPlaylist(
            masterUrl: String,
            playlist: String,
            headers: Map<String, String>
        ): List<M3u8Stream> {
            val out = mutableListOf<M3u8Stream>()
            val lines = playlist.lines()
            var nextHeight: Int? = null
            var nextBw: Long? = null
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    nextHeight = RESOLUTION_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    nextBw = BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()
                } else if (!line.startsWith("#")) {
                    val resolved = runCatching { java.net.URI(masterUrl).resolve(line).toString() }.getOrDefault(line)
                    val q = nextHeight ?: when {
                        (nextBw ?: 0L) >= 4_500_000L -> Qualities.P1080.value
                        (nextBw ?: 0L) >= 2_000_000L -> Qualities.P720.value
                        (nextBw ?: 0L) >= 900_000L -> Qualities.P480.value
                        else -> Qualities.Unknown.value
                    }
                    out.add(M3u8Stream(resolved, q, headers))
                    nextHeight = null
                    nextBw = null
                }
            }
            return out
        }
    }
}
