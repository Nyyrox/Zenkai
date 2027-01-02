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

data class MangaSearchItem(
    val id: Int,
    val malId: Int?,
    val title: String,
    val status: String?,
    val chapters: Int?,
    val volumes: Int?,
    val cover: String?,
    val url: String
)

data class MangaChapterDetails(
    val mangaTitle: String,
    val anilistId: Int?,
    val malId: Int?,
    val chapterNumber: Int,
    val title: String?,
    val releaseDate: String?,
    val releaseStatus: String, // "released", "upcoming", or "unverified"
    val retrievalStatus: String, // "SUCCESS", "PARTIAL_DATA", "NOT_FOUND", "TIMEOUT", "RATE_LIMITED"
    val summary: String?,
    val summaryVerified: Boolean,
    val pages: Int?,
    val sources: List<EpisodeSourceRef>,
    val retrievedAt: String
)

/**
 * Dedicated repository for manga search, latest chapter lookup, and individual chapter
 * synopsis research — kept completely separate from EpisodeRepository.
 */
object MangaResearchRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun nowIso(): String = Instant.now().toString()

    suspend fun searchManga(query: String): List<MangaSearchItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        runCatching {
            val gql = """
                query (${'$'}search: String) {
                  Page(page: 1, perPage: 5) {
                    media(search: ${'$'}search, type: MANGA, sort: POPULARITY_DESC, isAdult: false) {
                      id idMal status chapters volumes
                      title { english romaji native }
                      coverImage { large }
                    }
                  }
                }
            """.trimIndent()
            val body = JSONObject()
                .put("query", gql)
                .put("variables", JSONObject().put("search", q))
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}")
                    .optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val tObj = m.optJSONObject("title")
                        val title = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: tObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: q
                        val id = m.optInt("id")
                        add(
                            MangaSearchItem(
                                id = id,
                                malId = if (!m.isNull("idMal")) m.optInt("idMal") else null,
                                title = title,
                                status = m.optString("status").takeIf { it.isNotBlank() && it != "null" },
                                chapters = if (!m.isNull("chapters")) m.optInt("chapters") else null,
                                volumes = if (!m.isNull("volumes")) m.optInt("volumes") else null,
                                cover = m.optJSONObject("coverImage")?.optString("large")?.takeIf { it.isNotBlank() && it != "null" },
                                url = "https://anilist.co/manga/$id"
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getMangaDetails(mangaId: Int): MangaSearchItem? = withContext(Dispatchers.IO) {
        if (mangaId <= 0) return@withContext null
        runCatching {
            val gql = """
                query (${'$'}id: Int) {
                  Media(id: ${'$'}id, type: MANGA) {
                    id idMal status chapters volumes
                    title { english romaji native }
                    coverImage { large }
                  }
                }
            """.trimIndent()
            val body = JSONObject()
                .put("query", gql)
                .put("variables", JSONObject().put("id", mangaId))
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val m = JSONObject(resp.body?.string() ?: "{}")
                    .optJSONObject("data")?.optJSONObject("Media") ?: return@withContext null
                val tObj = m.optJSONObject("title")
                val title = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: tObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: "Manga #$mangaId"
                MangaSearchItem(
                    id = mangaId,
                    malId = if (!m.isNull("idMal")) m.optInt("idMal") else null,
                    title = title,
                    status = m.optString("status").takeIf { it.isNotBlank() && it != "null" },
                    chapters = if (!m.isNull("chapters")) m.optInt("chapters") else null,
                    volumes = if (!m.isNull("volumes")) m.optInt("volumes") else null,
                    cover = m.optJSONObject("coverImage")?.optString("large")?.takeIf { it.isNotBlank() && it != "null" },
                    url = "https://anilist.co/manga/$mangaId"
                )
            }
        }.getOrNull()
    }

    suspend fun getLatestChapter(title: String): MangaChapterDetails? = withContext(Dispatchers.IO) {
        val top = searchManga(title).firstOrNull()
        val resolvedTitle = top?.title ?: title.trim()
        runCatching {
            val encoded = URLEncoder.encode(resolvedTitle, "UTF-8")
            val mReq = Request.Builder()
                .url("https://api.mangadex.org/manga?title=$encoded&limit=3&order[relevance]=desc")
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .get()
                .build()
            http.newCall(mReq).execute().use { mResp ->
                if (!mResp.isSuccessful) return@withContext null
                val mdId = JSONObject(mResp.body?.string() ?: "{}")
                    .optJSONArray("data")?.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
                    ?: return@withContext null
                val cReq = Request.Builder()
                    .url("https://api.mangadex.org/chapter?manga=$mdId&translatedLanguage[]=en&order[chapter]=desc&limit=1")
                    .header("User-Agent", "ZenkaiAndroid/1.0")
                    .get()
                    .build()
                http.newCall(cReq).execute().use { cResp ->
                    if (!cResp.isSuccessful) return@withContext null
                    val ch = JSONObject(cResp.body?.string() ?: "{}")
                        .optJSONArray("data")?.optJSONObject(0) ?: return@withContext null
                    val attrs = ch.optJSONObject("attributes")
                    val chNum = attrs?.optString("chapter")?.toIntOrNull() ?: 0
                    val chId = ch.optString("id")
                    val pubDate = attrs?.optString("publishAt")?.takeIf { it.isNotBlank() && it != "null" }?.take(10)
                    MangaChapterDetails(
                        mangaTitle = resolvedTitle,
                        anilistId = top?.id,
                        malId = top?.malId,
                        chapterNumber = chNum,
                        title = attrs?.optString("title")?.takeIf { it.isNotBlank() && it != "null" },
                        releaseDate = pubDate,
                        releaseStatus = "released",
                        retrievalStatus = "PARTIAL_DATA",
                        summary = null,
                        summaryVerified = false,
                        pages = if (attrs != null && !attrs.isNull("pages")) attrs.optInt("pages") else null,
                        sources = listOf(EpisodeSourceRef("MangaDex", "https://mangadex.org/chapter/$chId", nowIso())),
                        retrievedAt = nowIso()
                    )
                }
            }
        }.getOrNull()
    }

    suspend fun getChapterDetails(title: String, chapterNumber: Int): MangaChapterDetails = withContext(Dispatchers.IO) {
        val retrievedAt = nowIso()
        val sources = mutableListOf<EpisodeSourceRef>()
        val top = searchManga(title).firstOrNull()
        val resolvedTitle = top?.title ?: title.trim()
        if (top != null) {
            sources += EpisodeSourceRef("AniList", top.url, nowIso())
        }

        var chTitle: String? = null
        var releaseDate: String? = null
        var pages: Int? = null
        var hadTimeout = false

        runCatching {
            val encoded = URLEncoder.encode(resolvedTitle, "UTF-8")
            val mReq = Request.Builder()
                .url("https://api.mangadex.org/manga?title=$encoded&limit=3&order[relevance]=desc")
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .get()
                .build()
            http.newCall(mReq).execute().use { mResp ->
                if (mResp.isSuccessful) {
                    val mdId = JSONObject(mResp.body?.string() ?: "{}")
                        .optJSONArray("data")?.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
                    if (mdId != null) {
                        val cReq = Request.Builder()
                            .url("https://api.mangadex.org/chapter?manga=$mdId&chapter=$chapterNumber&translatedLanguage[]=en&limit=2")
                            .header("User-Agent", "ZenkaiAndroid/1.0")
                            .get()
                            .build()
                        http.newCall(cReq).execute().use { cResp ->
                            if (cResp.isSuccessful) {
                                val ch = JSONObject(cResp.body?.string() ?: "{}")
                                    .optJSONArray("data")?.optJSONObject(0)
                                val attrs = ch?.optJSONObject("attributes")
                                if (ch != null && attrs != null) {
                                    chTitle = attrs.optString("title").takeIf { it.isNotBlank() && it != "null" }
                                    releaseDate = attrs.optString("publishAt").takeIf { it.isNotBlank() && it != "null" }?.take(10)
                                    pages = if (!attrs.isNull("pages")) attrs.optInt("pages") else null
                                    sources += EpisodeSourceRef("MangaDex", "https://mangadex.org/chapter/${ch.optString("id")}", nowIso())
                                }
                            }
                        }
                    }
                }
            }
        }.onFailure { if (it is java.net.SocketTimeoutException) hadTimeout = true }

        val today = LocalDate.now().toString()
        val releaseStatus = when {
            !releaseDate.isNullOrBlank() -> if (releaseDate!! <= today) "released" else "upcoming"
            (top?.chapters != null && chapterNumber <= top.chapters) || !chTitle.isNullOrBlank() -> "released"
            else -> "unverified"
        }
        val retrievalStatus = when {
            !chTitle.isNullOrBlank() || !releaseDate.isNullOrBlank() -> "PARTIAL_DATA"
            hadTimeout -> "TIMEOUT"
            else -> "NOT_FOUND"
        }

        MangaChapterDetails(
            mangaTitle = resolvedTitle,
            anilistId = top?.id,
            malId = top?.malId,
            chapterNumber = chapterNumber,
            title = chTitle,
            releaseDate = releaseDate,
            releaseStatus = releaseStatus,
            retrievalStatus = retrievalStatus,
            summary = null,
            summaryVerified = false,
            pages = pages,
            sources = sources,
            retrievedAt = retrievedAt
        )
    }

    suspend fun searchChapterNews(title: String, chapterNumber: Int? = null): List<EpisodeSourceRef> {
        return verifyChapterSources(title, chapterNumber ?: 1).sources
    }

    suspend fun verifyChapterSources(
        mangaTitle: String,
        chapterNumber: Int
    ): ExternalEpisodeSearchResult = withContext(Dispatchers.IO) {
        val retrievedAt = nowIso()
        val sources = mutableListOf<EpisodeSourceRef>()
        var summary: String? = null

        val isOnePiece = Regex("one\\s*piece", RegexOption.IGNORE_CASE).containsMatchIn(mangaTitle)
        val wikiHost = if (isOnePiece) "onepiece.fandom.com" else "anime.fandom.com"
        val query = if (isOnePiece) "Chapter $chapterNumber" else "$mangaTitle Chapter $chapterNumber"

        runCatching {
            val encodedQ = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://$wikiHost/api.php?action=query&list=search&srsearch=$encodedQ&format=json&srlimit=3")
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val hits = JSONObject(resp.body?.string() ?: "{}")
                        .optJSONObject("query")?.optJSONArray("search") ?: JSONArray()
                    var chosenTitle: String? = null
                    val chRegex = Regex("chapter\\s*$chapterNumber\\b", RegexOption.IGNORE_CASE)
                    for (i in 0 until hits.length()) {
                        val t = hits.optJSONObject(i)?.optString("title") ?: continue
                        if (chRegex.containsMatchIn(t)) {
                            chosenTitle = t
                            break
                        }
                    }
                    if (chosenTitle == null && hits.length() > 0) {
                        chosenTitle = hits.optJSONObject(0)?.optString("title")?.takeIf { it.isNotBlank() }
                    }
                    if (chosenTitle != null) {
                        val encodedTitle = URLEncoder.encode(chosenTitle, "UTF-8")
                        val exReq = Request.Builder()
                            .url("https://$wikiHost/api.php?action=query&prop=extracts&exintro=0&explaintext=1&exchars=2200&titles=$encodedTitle&format=json")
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
                                        "https://$wikiHost/wiki/${chosenTitle.replace(" ", "_")}",
                                        nowIso()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExternalEpisodeSearchResult(summary = summary, sources = sources, retrievedAt = retrievedAt)
    }

    suspend fun getChapterSummary(title: String, chapterNumber: Int): MangaChapterDetails {
        val base = getChapterDetails(title, chapterNumber)
        val ext = verifyChapterSources(base.mangaTitle, chapterNumber)
        val hasSummary = !ext.summary.isNullOrBlank()
        val status = when {
            hasSummary && (!base.title.isNullOrBlank() || !base.releaseDate.isNullOrBlank()) -> "SUCCESS"
            hasSummary || !base.title.isNullOrBlank() || !base.releaseDate.isNullOrBlank() -> "PARTIAL_DATA"
            else -> base.retrievalStatus
        }
        return base.copy(
            summary = ext.summary,
            summaryVerified = hasSummary,
            releaseStatus = if (hasSummary) "released" else base.releaseStatus,
            retrievalStatus = status,
            sources = base.sources + ext.sources
        )
    }

    suspend fun getChapterReleaseDate(title: String, chapterNumber: Int): String? {
        return getChapterDetails(title, chapterNumber).releaseDate
    }
}
