package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class AnimeSearchProvider : SearchProvider {
    override val media: Media = Media.ANIME

    override suspend fun search(q: String): List<SearchItem> = withContext(Dispatchers.IO) {
        val gql = """
            query(${'$'}page:Int!, ${'$'}perPage:Int!, ${'$'}search:String) {
              Page(page:${'$'}page, perPage:${'$'}perPage) {
                media(type:ANIME, search:${'$'}search, sort:[SEARCH_MATCH, POPULARITY_DESC], isAdult:false) {
                  id
                  title { romaji english userPreferred }
                  coverImage { extraLarge large }
                  format
                  seasonYear
                  episodes
                }
              }
            }
        """.trimIndent()
        val vars = JSONObject().apply {
            put("page", 1)
            put("perPage", 20)
            put("search", q)
        }
        val raw = SearchHttp.postGraphQl("https://graphql.anilist.co", gql, vars)
        val arr = JSONObject(raw)
            .optJSONObject("data")
            ?.optJSONObject("Page")
            ?.optJSONArray("media")
            ?: return@withContext emptyList()

        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val t = obj.optJSONObject("title")
                val title = t?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: t?.optString("userPreferred")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: t?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: continue
                val cover = obj.optJSONObject("coverImage")
                val image = cover?.optString("extraLarge")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: cover?.optString("large")?.takeIf { it.isNotBlank() && it != "null" }
                val format = obj.optString("format").takeIf { it.isNotBlank() && it != "null" }
                val year = obj.optInt("seasonYear", 0).takeIf { it > 0 }?.toString()
                val eps = obj.optInt("episodes", 0).takeIf { it > 0 }?.let { "$it ep" }
                val subtitle = listOfNotNull(format, year, eps).joinToString(" · ").ifBlank { "Anime" }
                add(
                    SearchItem(
                        id = "anime:${obj.optInt("id")}",
                        media = Media.ANIME,
                        title = title,
                        subtitle = subtitle,
                        imageUrl = image,
                    ),
                )
            }
        }
    }
}
