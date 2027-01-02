package com.nyyrox.aniverse.data.extractor

import com.nyyrox.aniverse.data.Provider
import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack

data class StreamServerOption(
    val serverId: String,
    val serverName: String,
    val streamUrl: String,
    val isHls: Boolean = true,
    val headers: Map<String, String> = emptyMap(),
    val qualityLabel: String = "",
    val bestResolution: Int = 0,
    val latencyMs: Long? = null,
    val audioLanguages: List<String> = emptyList(),
    val isProbing: Boolean = false,
    val isVerified: Boolean = false
)

data class DirectStreamResult(
    val serverId: String,
    val serverName: String,
    val streamUrl: String,
    val isHls: Boolean = true,
    val audio: String = "sub",
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val introSkip: SkipInterval? = null,
    val outroSkip: SkipInterval? = null,
    val isDirect: Boolean = true,
    val availableServers: List<StreamServerOption> = emptyList()
)

data class EpisodeAudioAvailability(
    val hasSub: Boolean = true,
    val hasDub: Boolean = false,
    val hasAcdn: Boolean = false
)

enum class ServerType {
    ACDN,
    FLIXCLOUD,
    FLIXCLOUD_2,
    VIDSTREAM,
    MEGAPLAY
}

data class PriorityStreamResult(
    val serverType: ServerType,
    val provider: Provider,
    val result: DirectStreamResult
)

data class ScannedQuality(
    val id: String,
    val label: String,
    val resolution: String,
    val approxSize: String
)

/**
 * Open-source build: built-in third-party anime scrapers are excluded.
 * Streams are provided by user-installed external extensions.
 */
object DirectStreamResolver {
    fun clearDirectStreamCache(providerId: String? = null, anilistId: Int? = null, episode: Int? = null, audio: String? = null) {}
    fun getCachedAudioAvailability(anilistId: Int, episode: Int): EpisodeAudioAvailability? = null

    suspend fun checkEpisodeAudioAvailability(
        anilistId: Int,
        episode: Int,
        title: String? = null,
        animeTitle: String? = null,
        malId: Int? = null,
        format: String? = null,
        episodesCount: Int? = null,
        year: Int? = null
    ): EpisodeAudioAvailability = EpisodeAudioAvailability()

    suspend fun getAvailableDirectProviders(
        anilistId: Int,
        audioMode: String,
        episode: Int = 1,
        animeTitle: String = ""
    ): List<Provider> = emptyList()

    suspend fun getAvailableDirectProviders(
        anilistId: Int,
        episode: Int,
        audio: String,
        title: String? = null
    ): List<Provider> = emptyList()

    fun createProviderForDirectKey(key: String, audio: String, anilistId: Int = 0): Provider? = null
    fun getDefaultDirectProviders(audioMode: String, anilistId: Int = 0): List<Provider> = emptyList()
    fun getDefaultDirectProviders(isDub: Boolean): List<Provider> = emptyList()

    suspend fun resolveDirectStream(
        anilistId: Int,
        episode: Int,
        providerId: String,
        isDub: Boolean,
        animeTitle: String = ""
    ): DirectStreamResult? = null

    suspend fun resolvePriorityStream(
        anilistId: Int,
        episode: Int,
        isDub: Boolean = false,
        animeTitle: String = "",
        preferredServer: ServerType? = null
    ): PriorityStreamResult? = null

    suspend fun resolveAnimeSaltCandidate(
        candidate: com.nyyrox.aniverse.data.mapping.EpisodeCandidate,
        animeTitle: String,
        anilistId: Int = 0,
        episode: Int = candidate.finalEp
    ): DirectStreamResult? = null

    suspend fun scanAvailableQualities(
        streamUrl: String,
        headers: Map<String, String> = emptyMap()
    ): List<ScannedQuality> = emptyList()
}
