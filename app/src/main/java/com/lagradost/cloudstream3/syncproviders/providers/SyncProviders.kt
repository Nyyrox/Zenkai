package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

open class SimklApi : SyncAPI() {
    override var name: String = "Simkl"
    override val syncIdName: SyncIdName = SyncIdName.Simkl
    override val mainUrl: String = "https://api.simkl.com"
}

open class AniListApi : SyncAPI() {
    override var name: String = "AniList"
    override val syncIdName: SyncIdName = SyncIdName.Anilist
    override val mainUrl: String = "https://graphql.anilist.co"

    data class Title(
        val romaji: String? = null,
        val english: String? = null,
        val native: String? = null,
        val userPreferred: String? = null
    )

    data class CoverImage(
        val extraLarge: String? = null,
        val large: String? = null,
        val medium: String? = null,
        val color: String? = null
    )

    data class SeasonNextAiringEpisode(
        val episode: Int? = null,
        val timeUntilAiring: Int? = null
    )

    data class LikePageInfo(
        val total: Int? = null,
        val currentPage: Int? = null,
        val lastPage: Int? = null,
        val hasNextPage: Boolean? = null
    )

    data class MediaTitle(
        val romaji: String? = null,
        val english: String? = null,
        val native: String? = null,
        val userPreferred: String? = null
    )

    data class MediaCoverImage(
        val extraLarge: String? = null,
        val large: String? = null,
        val medium: String? = null,
        val color: String? = null
    )

    data class RecommendedMedia(
        val id: Int? = null,
        val idMal: Int? = null,
        val title: MediaTitle? = null,
        val coverImage: MediaCoverImage? = null,
        val type: String? = null
    )

    data class Recommendation(
        val mediaRecommendation: RecommendedMedia? = null
    )

    data class RecommendationEdge(
        val node: Recommendation? = null
    )

    data class RecommendationConnection(
        val edges: List<RecommendationEdge>? = null,
        val nodes: List<Any>? = null
    )
}

open class MALApi : SyncAPI() {
    override var name: String = "MyAnimeList"
    override val syncIdName: SyncIdName = SyncIdName.MyAnimeList
    override val mainUrl: String = "https://api.myanimelist.net"
}
