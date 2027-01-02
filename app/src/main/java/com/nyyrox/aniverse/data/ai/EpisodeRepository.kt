package com.nyyrox.aniverse.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class EpisodeSourceRef(
    val name: String,
    val url: String,
    val retrievedAt: String
)

data class EpisodeDetails(
    val animeId: Int,
    val malId: Int?,
    val tmdbId: Int?,
    val animeTitle: String,
    val episodeNumber: Int,
    val season: Int,
    val title: String?,
    val airDate: String?,
    val releaseStatus: String, // "aired", "upcoming", or "unverified"
    val runtime: Int?,
    val summary: String?,
    val summaryVerified: Boolean,
    val stillUrl: String?,
    val sources: List<EpisodeSourceRef>,
    val retrievedAt: String
)

data class ExternalEpisodeSearchResult(
    val summary: String?,
    val sources: List<EpisodeSourceRef>,
    val retrievedAt: String
)

/**
 * Dedicated repository for individual episode lookup, release-status verification,
 * and external summary fallback without modifying existing anime metadata repositories.
 */
object EpisodeRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun nowIso(): String = Instant.now().toString()

    suspend fun getEpisode(
        animeId: Int,
        episodeNumber: Int,
        titleHint: String? = null,
        malIdHint: Int? = null,
        season: Int = 1
    ): EpisodeDetails = withContext(Dispatchers.IO) {
        val retrievedAt = nowIso()
        val sources = mutableListOf<EpisodeSourceRef>()
        var malId = malIdHint
        var animeTitle = titleHint?.takeIf { it.isNotBlank() } ?: "Anime #$animeId"
        var totalEpisodes: Int? = null
        var latestAired: Int? = null

        // 1. Resolve AniList ID / MAL ID / airing counts
        if (animeId > 0) {
            runCatching {
                val gql = """
                    query (${'$'}id: Int) {
                      Media(id: ${'$'}id, type: ANIME) {
                        id idMal episodes
                        title { english romaji native }
                        nextAiringEpisode { episode }
                      }
                    }
                """.trimIndent()
                val body = JSONObject()
                    .put("query", gql)
                    .put("variables", JSONObject().put("id", animeId))
                    .toString()
                    .toRequestBody("application/json".toMediaTypeOrNull())
                val req = Request.Builder()
                    .url("https://graphql.anilist.co")
                    .post(body)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val m = JSONObject(resp.body?.string() ?: "{}")
                            .optJSONObject("data")?.optJSONObject("Media")
                        if (m != null) {
                            if (malId == null && !m.isNull("idMal")) malId = m.optInt("idMal")
                            val tObj = m.optJSONObject("title")
                            val resolved = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                                ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                                ?: tObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
                            if (!resolved.isNullOrBlank()) animeTitle = resolved
                            if (!m.isNull("episodes")) totalEpisodes = m.optInt("episodes")
                            val nextEp = m.optJSONObject("nextAiringEpisode")?.optInt("episode")
                            if (nextEp != null && nextEp > 1) latestAired = nextEp - 1
                            sources += EpisodeSourceRef("AniList", "https://anilist.co/anime/$animeId", nowIso())
                        }
                    }
                }
            }
        }

        var tmdbId: Int? = null
        var epTitle: String? = null
        var epSummary: String? = null
        var epAirDate: String? = null
        var epRuntime: Int? = null
        var stillUrl: String? = null

        // 2. Query TMDB episode metadata via zenkai.cfd
        runCatching {
            val encodedTitle = URLEncoder.encode(animeTitle, "UTF-8")
            val mapReq = Request.Builder()
                .url("https://zenkai.cfd/api/tmdb?id=$animeId&title=$encodedTitle&format=TV")
                .header("X-Zenkai-Client", "Zenkai-Android")
                .get()
                .build()
            http.newCall(mapReq).execute().use { mapResp ->
                if (mapResp.isSuccessful) {
                    val tid = JSONObject(mapResp.body?.string() ?: "{}")
                        .optJSONObject("tmdb")?.optInt("id") ?: 0
                    if (tid > 0) {
                        tmdbId = tid
                        val epsReq = Request.Builder()
                            .url("https://zenkai.cfd/api/tmdb/episodes?id=$tid&season=$season")
                            .header("X-Zenkai-Client", "Zenkai-Android")
                            .get()
                            .build()
                        http.newCall(epsReq).execute().use { epsResp ->
                            if (epsResp.isSuccessful) {
                                val arr = JSONObject(epsResp.body?.string() ?: "{}")
                                    .optJSONArray("episodes") ?: JSONArray()
                                for (i in 0 until arr.length()) {
                                    val e = arr.optJSONObject(i) ?: continue
                                    if (e.optInt("n") == episodeNumber) {
                                        epTitle = e.optString("name").takeIf { it.isNotBlank() && it != "null" }
                                        epSummary = e.optString("overview").takeIf { it.isNotBlank() && it != "null" }
                                        epAirDate = e.optString("air").takeIf { it.isNotBlank() && it != "null" }
                                        epRuntime = if (!e.isNull("runtime")) e.optInt("runtime") else null
                                        val still = e.optString("still").takeIf { it.isNotBlank() && it != "null" }
                                        if (still != null) {
                                            stillUrl = if (still.startsWith("http")) still else "https://image.tmdb.org/t/p/w780$still"
                                        }
                                        sources += EpisodeSourceRef(
                                            "TMDB",
                                            "https://www.themoviedb.org/tv/$tid/season/$season/episode/$episodeNumber",
                                            nowIso()
                                        )
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Query Jikan MAL episode endpoint
        if (malId != null && malId > 0) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.jikan.moe/v4/anime/$malId/episodes/$episodeNumber")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val d = JSONObject(resp.body?.string() ?: "{}").optJSONObject("data")
                        if (d != null) {
                            epTitle = epTitle ?: d.optString("title").takeIf { it.isNotBlank() && it != "null" }
                            epSummary = epSummary ?: d.optString("synopsis").takeIf { it.isNotBlank() && it != "null" }
                            val airedRaw = d.optString("aired").takeIf { it.isNotBlank() && it != "null" }
                            epAirDate = epAirDate ?: airedRaw?.take(10)
                            sources += EpisodeSourceRef(
                                "MyAnimeList (Jikan)",
                                "https://myanimelist.net/anime/$malId/episode/$episodeNumber",
                                nowIso()
                            )
                        }
                    }
                }
            }
        }

        val today = LocalDate.now().toString()
        val releaseStatus = when {
            !epAirDate.isNullOrBlank() -> if (epAirDate.take(10) <= today) "aired" else "upcoming"
            (latestAired != null && episodeNumber <= latestAired) ||
                (totalEpisodes != null && episodeNumber <= totalEpisodes) ||
                !epTitle.isNullOrBlank() -> "aired"
            else -> "unverified"
        }

        EpisodeDetails(
            animeId = animeId,
            malId = malId,
            tmdbId = tmdbId,
            animeTitle = animeTitle,
            episodeNumber = episodeNumber,
            season = season,
            title = epTitle,
            airDate = epAirDate,
            releaseStatus = releaseStatus,
            runtime = epRuntime,
            summary = epSummary,
            summaryVerified = !epSummary.isNullOrBlank(),
            stillUrl = stillUrl,
            sources = sources,
            retrievedAt = retrievedAt
        )
    }

    suspend fun searchEpisodeSources(
        animeTitle: String,
        episodeNumber: Int
    ): ExternalEpisodeSearchResult = withContext(Dispatchers.IO) {
        val retrievedAt = nowIso()
        val sources = mutableListOf<EpisodeSourceRef>()
        var summary: String? = null

        val isOnePiece = Regex("one\\s*piece", RegexOption.IGNORE_CASE).containsMatchIn(animeTitle)
        val wikiHost = if (isOnePiece) "onepiece.fandom.com" else "anime.fandom.com"
        val query = if (isOnePiece) "Episode $episodeNumber" else "$animeTitle Episode $episodeNumber"

        runCatching {
            val encodedQ = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://$wikiHost/api.php?action=query&list=search&srsearch=$encodedQ&format=json&srlimit=2")
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val hits = JSONObject(resp.body?.string() ?: "{}")
                        .optJSONObject("query")?.optJSONArray("search")
                    val hit = hits?.optJSONObject(0)
                    val pageTitle = hit?.optString("title")?.takeIf { it.isNotBlank() }
                    if (pageTitle != null) {
                        val encodedTitle = URLEncoder.encode(pageTitle, "UTF-8")
                        val exReq = Request.Builder()
                            .url("https://$wikiHost/api.php?action=query&prop=extracts&exintro=1&explaintext=1&exchars=1400&titles=$encodedTitle&format=json")
                            .header("User-Agent", "ZenkaiAndroid/1.0")
                            .get()
                            .build()
                        http.newCall(exReq).execute().use { exResp ->
                            if (exResp.isSuccessful) {
                                val pages = JSONObject(exResp.body?.string() ?: "{}")
                                    .optJSONObject("query")?.optJSONObject("pages")
                                val firstKey = pages?.keys()?.asSequence()?.firstOrNull()
                                val extract = firstKey?.let { pages.optJSONObject(it)?.optString("extract") }
                                    ?.takeIf { it.isNotBlank() }
                                if (extract != null) {
                                    summary = extract.trim()
                                    sources += EpisodeSourceRef(
                                        wikiHost,
                                        "https://$wikiHost/wiki/${pageTitle.replace(" ", "_")}",
                                        nowIso()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExternalEpisodeSearchResult(
            summary = summary,
            sources = sources,
            retrievedAt = retrievedAt
        )
    }

    suspend fun getEpisodeSummary(
        animeId: Int,
        episodeNumber: Int,
        titleHint: String? = null,
        malIdHint: Int? = null,
        season: Int = 1
    ): EpisodeDetails {
        val ep = getEpisode(animeId, episodeNumber, titleHint, malIdHint, season)
        if (!ep.summary.isNullOrBlank()) return ep
        val ext = searchEpisodeSources(ep.animeTitle, episodeNumber)
        return ep.copy(
            summary = ext.summary,
            summaryVerified = !ext.summary.isNullOrBlank(),
            sources = ep.sources + ext.sources
        )
    }
}
