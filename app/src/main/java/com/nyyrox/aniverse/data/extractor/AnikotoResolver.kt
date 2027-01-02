package com.nyyrox.aniverse.data.extractor

/**
 * Open-source build: built-in third-party anime scrapers are excluded.
 */
object AnikotoResolver {
    fun clearStreamCache(anilistId: Int? = null, episode: Int? = null) {}
    suspend fun resolveStream(
        anilistId: Int,
        episode: Int,
        audio: String = "sub",
        animeTitle: String = "",
        server: String = "bcdn"
    ): DirectStreamResult? = null
    suspend fun resolveDirectMegaPlayWithServer(
        anilistId: Int,
        episode: Int,
        audio: String,
        server: String = "bcdn"
    ): DirectStreamResult? = null
}
