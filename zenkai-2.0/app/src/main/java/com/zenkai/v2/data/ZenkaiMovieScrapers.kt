package com.zenkai.v2.data

import io.ktor.client.HttpClient

/**
 * Open-source build: built-in third-party movie/series scrapers are excluded.
 */
class ZenkaiMovieScrapers(private val http: HttpClient) {
    suspend fun resolve(
        item: MediaDetail,
        season: Int,
        episode: Int,
        serverId: String? = null
    ): ResolvedStream? = null
}
