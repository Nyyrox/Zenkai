package com.zenkai.v2.data

import io.ktor.client.HttpClient

/**
 * Open-source build: built-in third-party stream extractors are excluded.
 */
class ZenkaiStreamExtractor(private val http: HttpClient) {
    fun serversFor(kind: MediaKind): List<StreamServerOption> = emptyList()

    suspend fun resolveStream(
        item: MediaCardItem,
        season: Int = 1,
        episode: Int = 1,
        serverId: String? = null,
        isDub: Boolean = false,
        imdbId: String? = null,
        overrideTitle: String? = null
    ): ResolvedStream? = null
}

object LocalFlixProxy {
    fun buildUrl(target: String, pkB64: String, referer: String): String = target
}
