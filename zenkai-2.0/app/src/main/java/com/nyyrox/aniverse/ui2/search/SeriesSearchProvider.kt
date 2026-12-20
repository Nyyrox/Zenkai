package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

class SeriesSearchProvider : SearchProvider {
    override val media: Media = Media.SERIES

    override suspend fun search(q: String): List<SearchItem> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(q.trim(), "UTF-8")
        val raw = SearchHttp.getJson(
            "https://aniversee.vercel.app/api/tmdb/search/tv?query=$encoded&include_adult=false&page=1",
        )
        val arr = JSONObject(raw).optJSONArray("results") ?: return@withContext emptyList()
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "https://image.tmdb.org/t/p/w342$it" }
                val year = obj.optString("first_air_date").take(4).takeIf { it.length == 4 }
                val rating = obj.optDouble("vote_average", 0.0).takeIf { it > 0.0 }
                    ?.let { String.format("%.1f", it) }
                val subtitle = listOfNotNull("Series", year, rating).joinToString(" · ")
                add(
                    SearchItem(
                        id = "series:${obj.optInt("id")}",
                        media = Media.SERIES,
                        title = title,
                        subtitle = subtitle,
                        imageUrl = poster,
                    ),
                )
            }
        }
    }
}
