package com.nyyrox.aniverse.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Browse queries for the unified Discover screen.
 * Anime goes through MainViewModel.loadBrowse, movies/series through MovieRepository.discover,
 * novels through the novel repo. Manga had no genre/sort browse, so it lives here (AniList GraphQL).
 */
object DiscoverRepository {

    data class MangaEntry(
        val id: String,          // AniList id as string (what MangaRepository.resolveMangaDetails expects)
        val title: String,
        val poster: String?,
        val format: String?,     // Manga / Manhwa / Manhua
        val score: String?       // 0-10 with one decimal
    )

    data class BrowsePage<T>(val items: List<T>, val hasMore: Boolean)

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    // '§' stands in for '$' so Kotlin doesn't treat GraphQL variables as string templates.
    private val MANGA_QUERY = """
        query(§page:Int,§perPage:Int,§search:String,§genre:String,§sort:[MediaSort],
              §country:CountryCode,§status:MediaStatus,§from:FuzzyDateInt,§to:FuzzyDateInt){
          Page(page:§page,perPage:§perPage){
            pageInfo{hasNextPage}
            media(type:MANGA,isAdult:false,format_not:NOVEL,search:§search,genre:§genre,sort:§sort,
                  countryOfOrigin:§country,status:§status,startDate_greater:§from,startDate_lesser:§to){
              id
              title{romaji english}
              coverImage{extraLarge large}
              averageScore
              countryOfOrigin
            }
          }
        }
    """.trimIndent().replace('§', '$')

    private fun JSONObject.str(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    /**
     * @param sort  AniList MediaSort, e.g. POPULARITY_DESC, TRENDING_DESC, SCORE_DESC, START_DATE_DESC
     * @param country JP (manga) / KR (manhwa) / CN (manhua) or null for all
     * @param status RELEASING / FINISHED / NOT_YET_RELEASED / CANCELLED / HIATUS or null
     */
    suspend fun browseManga(
        query: String?,
        genre: String?,
        sort: String,
        country: String?,
        status: String?,
        year: Int?,
        page: Int,
        perPage: Int = 21
    ): BrowsePage<MangaEntry> = withContext(Dispatchers.IO) {
        val vars = JSONObject()
            .put("page", page)
            .put("perPage", perPage)
            .put("sort", JSONArray().put(if (!query.isNullOrBlank()) "SEARCH_MATCH" else sort))
        if (!query.isNullOrBlank()) vars.put("search", query)
        if (genre != null) vars.put("genre", genre)
        if (country != null) vars.put("country", country)
        if (status != null) vars.put("status", status)
        if (year != null) {
            vars.put("from", year * 10000)
            vars.put("to", (year + 1) * 10000)
        }

        val body = JSONObject().put("query", MANGA_QUERY).put("variables", vars).toString()
        val request = Request.Builder()
            .url("https://graphql.anilist.co")
            .header("Accept", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        val text = client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("AniList ${resp.code}")
            resp.body?.string().orEmpty()
        }

        val pageObj = JSONObject(text).optJSONObject("data")?.optJSONObject("Page")
            ?: return@withContext BrowsePage(emptyList(), false)
        val hasMore = pageObj.optJSONObject("pageInfo")?.optBoolean("hasNextPage", false) ?: false
        val media = pageObj.optJSONArray("media") ?: JSONArray()

        val items = buildList {
            for (i in 0 until media.length()) {
                val m = media.optJSONObject(i) ?: continue
                val id = m.optInt("id", 0)
                if (id <= 0) continue
                val t = m.optJSONObject("title")
                val title = t?.str("english") ?: t?.str("romaji") ?: continue
                val cover = m.optJSONObject("coverImage")
                val poster = cover?.str("extraLarge") ?: cover?.str("large")
                val avg = m.optInt("averageScore", 0)
                add(
                    MangaEntry(
                        id = id.toString(),
                        title = title,
                        poster = poster,
                        format = when (m.str("countryOfOrigin")) {
                            "KR" -> "Manhwa"
                            "CN" -> "Manhua"
                            else -> "Manga"
                        },
                        score = if (avg > 0) String.format(Locale.US, "%.1f", avg / 10.0) else null
                    )
                )
            }
        }
        BrowsePage(items, hasMore)
    }
}
