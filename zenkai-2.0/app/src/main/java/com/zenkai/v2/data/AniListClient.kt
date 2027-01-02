package com.zenkai.v2.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AniListClient(private val http: HttpClient) {

    companion object {
        private const val URL = "https://graphql.anilist.co"
    }

    @Serializable
    private data class GraphReq(val query: String, val variables: JsonObject = buildJsonObject { })

    @Serializable
    private data class PageResp(val data: PageData? = null)

    @Serializable
    private data class PageData(
        @kotlinx.serialization.SerialName("Page") val page: MediaListWrapper? = null,
        @kotlinx.serialization.SerialName("Media") val media: MediaDto? = null
    )

    @Serializable
    private data class MediaListWrapper(val media: List<MediaDto> = emptyList())

    @Serializable
    private data class MediaDto(
        val id: Int = 0,
        val title: TitleDto? = null,
        val coverImage: CoverDto? = null,
        val bannerImage: String? = null,
        val seasonYear: Int? = null,
        val averageScore: Int? = null,
        val description: String? = null,
        val episodes: Int? = null,
        val nextAiringEpisode: NextAiringDto? = null,
        val genres: List<String> = emptyList(),
        val status: String? = null,
        val duration: Int? = null,
        val recommendations: RecConn? = null
    )

    @Serializable
    private data class TitleDto(val english: String? = null, val romaji: String? = null)

    @Serializable
    private data class CoverDto(val extraLarge: String? = null, val large: String? = null)

    @Serializable
    private data class NextAiringDto(val episode: Int? = null)

    @Serializable
    private data class RecConn(val nodes: List<RecNode> = emptyList())

    @Serializable
    private data class RecNode(val mediaRecommendation: MediaDto? = null)

    private fun MediaDto.toCard(allowUnreleased: Boolean = false): MediaCardItem? {
        if (!allowUnreleased && status.equals("NOT_YET_RELEASED", ignoreCase = true)) return null
        val t = (title?.english?.takeIf { it.isNotBlank() } ?: title?.romaji).orEmpty().ifBlank { "Anime #$id" }
        val cleanDesc = description.orEmpty().replace(Regex("<[^>]*>"), "").trim()
        val epCount = episodes ?: nextAiringEpisode?.episode?.minus(1)?.coerceAtLeast(1)
        return MediaCardItem(
            id = id,
            kind = MediaKind.ANIME,
            title = t,
            posterUrl = (coverImage?.extraLarge ?: coverImage?.large).orEmpty(),
            backdropUrl = bannerImage.orEmpty(),
            year = seasonYear?.toString().orEmpty(),
            rating = averageScore?.let { it / 10.0 },
            overview = cleanDesc,
            episodeCount = epCount
        )
    }

    suspend fun getTrendingAnime(): List<MediaCardItem> = queryPage("TRENDING_DESC")

    suspend fun getPopularAnime(): List<MediaCardItem> = queryPage("POPULARITY_DESC")

    private suspend fun queryPage(sort: String): List<MediaCardItem> = runCatching {
        val q = """
            query {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, sort: [$sort], isAdult: false, status_not: NOT_YET_RELEASED) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  seasonYear
                  averageScore
                  description(asHtml: false)
                  episodes
                  status
                  nextAiringEpisode { episode }
                }
              }
            }
        """.trimIndent()
        http.post(URL) {
            contentType(ContentType.Application.Json)
            setBody(GraphReq(q))
        }.body<PageResp>().data?.page?.media.orEmpty().mapNotNull { it.toCard() }
    }.getOrDefault(emptyList())

    suspend fun searchAnime(query: String): List<MediaCardItem> = runCatching {
        val q = """
            query(${'$'}search: String) {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, search: ${'$'}search, isAdult: false, status_not: NOT_YET_RELEASED) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  seasonYear
                  averageScore
                  description(asHtml: false)
                  episodes
                  status
                  nextAiringEpisode { episode }
                }
              }
            }
        """.trimIndent()
        val vars = buildJsonObject { put("search", query) }
        http.post(URL) {
            contentType(ContentType.Application.Json)
            setBody(GraphReq(q, vars))
        }.body<PageResp>().data?.page?.media.orEmpty().mapNotNull { it.toCard() }
    }.getOrDefault(emptyList())

    suspend fun getAnimeDetail(id: Int): MediaDetail? = runCatching {
        val q = """
            query(${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) {
                id
                title { english romaji }
                coverImage { extraLarge large }
                bannerImage
                seasonYear
                averageScore
                description(asHtml: false)
                episodes
                nextAiringEpisode { episode }
                genres
                status
                duration
                recommendations(perPage: 10, sort: RATING_DESC) {
                  nodes {
                    mediaRecommendation {
                      id
                      title { english romaji }
                      coverImage { extraLarge large }
                      bannerImage
                      seasonYear
                      averageScore
                      episodes
                      status
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val vars = buildJsonObject { put("id", id) }
        val dto = http.post(URL) {
            contentType(ContentType.Application.Json)
            setBody(GraphReq(q, vars))
        }.body<PageResp>().data?.media ?: return null

        val card = dto.toCard(allowUnreleased = true) ?: return null
        val total = card.episodeCount ?: 12
        val eps = (1..total).map { num -> EpisodeItem(number = num, title = "Episode $num", stillUrl = card.backdropUrl) }
        val recs = dto.recommendations?.nodes.orEmpty().mapNotNull { it.mediaRecommendation?.toCard() }
        MediaDetail(
            card = card,
            genres = dto.genres,
            status = dto.status.orEmpty(),
            runtimeMin = dto.duration,
            episodes = eps,
            recommendations = recs
        )
    }.getOrNull()
}
