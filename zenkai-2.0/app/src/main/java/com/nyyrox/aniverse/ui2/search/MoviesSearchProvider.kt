package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.home.Media
import org.json.JSONObject
import java.net.URLEncoder

class MoviesSearchProvider : SearchProvider {
    override val media: Media = Media.MOVIES

    override suspend fun search(q: String): List<SearchItem> {
        val encoded = URLEncoder.encode(q.trim(), "UTF-8")
        val raw = TmdbRepository.executeTmdbGet(
            endpointPath = "/search/movie",
            queryParams = "query=$encoded&page=1&include_adult=false",
        ) ?: return emptyList()
        val arr = JSONObject(raw).optJSONArray("results") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "https://image.tmdb.org/t/p/w342$it" }
                val year = obj.optString("release_date").take(4).takeIf { it.length == 4 }
                val rating = obj.optDouble("vote_average", 0.0).takeIf { it > 0.0 }
                    ?.let { String.format("%.1f", it) }
                add(
                    SearchItem(
                        id = obj.optInt("id").toString(),
                        media = Media.MOVIES,
                        title = title,
                        subtitle = listOfNotNull("Movie", year, rating).joinToString(" · "),
                        imageUrl = poster,
                        sourceKey = "tmdb:movie",
                    ),
                )
            }
        }
    }
}
