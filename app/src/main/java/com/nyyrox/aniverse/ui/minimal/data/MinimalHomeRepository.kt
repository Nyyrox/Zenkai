package com.nyyrox.aniverse.ui.minimal.data

import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui.minimal.model.HomeCategoryRow
import com.nyyrox.aniverse.ui.minimal.model.HomeMediaItem
import com.nyyrox.aniverse.ui.minimal.model.HomeSection
import com.nyyrox.aniverse.ui.minimal.model.HomeScreenState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

object MinimalHomeRepository {

    suspend fun getHomeData(section: HomeSection): HomeScreenState = withContext(Dispatchers.IO) {
        try {
            when (section) {
                HomeSection.ANIME -> fetchAnimeHome()
                HomeSection.MOVIES -> fetchMoviesHome()
                HomeSection.SERIES -> fetchSeriesHome()
                HomeSection.MANGA -> fetchMangaHome()
            }
        } catch (e: Exception) {
            getFallbackData(section)
        }
    }

    private suspend fun fetchAnimeHome(): HomeScreenState {
        // Query AniList for trending, popular, and top-rated anime
        val query = """
            query {
              trending: Page(page: 1, perPage: 12) {
                media(type: ANIME, sort: TRENDING_DESC) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  episodes
                }
              }
              popular: Page(page: 1, perPage: 12) {
                media(type: ANIME, sort: POPULARITY_DESC) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  episodes
                }
              }
              topRated: Page(page: 1, perPage: 12) {
                media(type: ANIME, sort: SCORE_DESC) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  episodes
                }
              }
            }
        """.trimIndent()

        val json = executeGraphQL(query)
        val data = json?.optJSONObject("data")

        if (data == null) return getFallbackData(HomeSection.ANIME)

        val trendingList = parseAniListMedia(data.optJSONObject("trending")?.optJSONArray("media"))
        val popularList = parseAniListMedia(data.optJSONObject("popular")?.optJSONArray("media"))
        val topRatedList = parseAniListMedia(data.optJSONObject("topRated")?.optJSONArray("media"))

        val featured = trendingList.firstOrNull() ?: popularList.firstOrNull()

        val shelves = listOfNotNull(
            if (trendingList.isNotEmpty()) HomeCategoryRow("trending", "Trending Anime", trendingList) else null,
            if (popularList.isNotEmpty()) HomeCategoryRow("popular", "All-Time Popular", popularList) else null,
            if (topRatedList.isNotEmpty()) HomeCategoryRow("top_rated", "Top Rated Anime", topRatedList) else null
        )

        return HomeScreenState(
            selectedSection = HomeSection.ANIME,
            featured = featured,
            continueWatching = sampleContinueWatching(HomeSection.ANIME),
            shelves = shelves,
            isLoading = false
        )
    }

    private suspend fun fetchMoviesHome(): HomeScreenState {
        // Fetch TMDB trending movies via configured API / TMDB
        val trendingRaw = TmdbRepository.executeTmdbGet("trending/movie/week")
        val popularRaw = TmdbRepository.executeTmdbGet("movie/popular")
        val topRatedRaw = TmdbRepository.executeTmdbGet("movie/top_rated")

        val trendingList = parseTmdbItems(trendingRaw, isMovie = true)
        val popularList = parseTmdbItems(popularRaw, isMovie = true)
        val topRatedList = parseTmdbItems(topRatedRaw, isMovie = true)

        if (trendingList.isEmpty() && popularList.isEmpty()) {
            return getFallbackData(HomeSection.MOVIES)
        }

        val featured = trendingList.firstOrNull() ?: popularList.firstOrNull()

        val shelves = listOfNotNull(
            if (trendingList.isNotEmpty()) HomeCategoryRow("trending_movies", "Trending Movies", trendingList) else null,
            if (popularList.isNotEmpty()) HomeCategoryRow("popular_movies", "Popular Movies", popularList) else null,
            if (topRatedList.isNotEmpty()) HomeCategoryRow("top_movies", "Top Rated Movies", topRatedList) else null
        )

        return HomeScreenState(
            selectedSection = HomeSection.MOVIES,
            featured = featured,
            continueWatching = sampleContinueWatching(HomeSection.MOVIES),
            shelves = shelves,
            isLoading = false
        )
    }

    private suspend fun fetchSeriesHome(): HomeScreenState {
        // Fetch TMDB trending TV / Series via configured API / TMDB
        val trendingRaw = TmdbRepository.executeTmdbGet("trending/tv/week")
        val popularRaw = TmdbRepository.executeTmdbGet("tv/popular")
        val topRatedRaw = TmdbRepository.executeTmdbGet("tv/top_rated")

        val trendingList = parseTmdbItems(trendingRaw, isMovie = false)
        val popularList = parseTmdbItems(popularRaw, isMovie = false)
        val topRatedList = parseTmdbItems(topRatedRaw, isMovie = false)

        if (trendingList.isEmpty() && popularList.isEmpty()) {
            return getFallbackData(HomeSection.SERIES)
        }

        val featured = trendingList.firstOrNull() ?: popularList.firstOrNull()

        val shelves = listOfNotNull(
            if (trendingList.isNotEmpty()) HomeCategoryRow("trending_tv", "Trending Series", trendingList) else null,
            if (popularList.isNotEmpty()) HomeCategoryRow("popular_tv", "Popular Shows", popularList) else null,
            if (topRatedList.isNotEmpty()) HomeCategoryRow("top_tv", "Top Rated Series", topRatedList) else null
        )

        return HomeScreenState(
            selectedSection = HomeSection.SERIES,
            featured = featured,
            continueWatching = sampleContinueWatching(HomeSection.SERIES),
            shelves = shelves,
            isLoading = false
        )
    }

    private suspend fun fetchMangaHome(): HomeScreenState {
        // Query AniList for trending & popular manga
        val query = """
            query {
              trending: Page(page: 1, perPage: 12) {
                media(type: MANGA, sort: TRENDING_DESC) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  chapters
                }
              }
              popular: Page(page: 1, perPage: 12) {
                media(type: MANGA, sort: POPULARITY_DESC) {
                  id
                  title { english romaji }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  chapters
                }
              }
            }
        """.trimIndent()

        val json = executeGraphQL(query)
        val data = json?.optJSONObject("data")

        if (data == null) return getFallbackData(HomeSection.MANGA)

        val trendingList = parseAniListMedia(data.optJSONObject("trending")?.optJSONArray("media"), isManga = true)
        val popularList = parseAniListMedia(data.optJSONObject("popular")?.optJSONArray("media"), isManga = true)

        val featured = trendingList.firstOrNull() ?: popularList.firstOrNull()

        val shelves = listOfNotNull(
            if (trendingList.isNotEmpty()) HomeCategoryRow("trending_manga", "Trending Manga", trendingList) else null,
            if (popularList.isNotEmpty()) HomeCategoryRow("popular_manga", "Popular Reads", popularList) else null
        )

        return HomeScreenState(
            selectedSection = HomeSection.MANGA,
            featured = featured,
            continueWatching = sampleContinueWatching(HomeSection.MANGA),
            shelves = shelves,
            isLoading = false
        )
    }

    /* ---------------- Parsing Helpers ---------------- */

    private fun parseAniListMedia(array: JSONArray?, isManga: Boolean = false): List<HomeMediaItem> {
        if (array == null) return emptyList()
        val list = mutableListOf<HomeMediaItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optInt("id", 0)
            if (id == 0) continue

            val titleObj = obj.optJSONObject("title")
            val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() }
                ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() }
                ?: "Untitled"

            val coverObj = obj.optJSONObject("coverImage")
            val poster = coverObj?.optString("extraLarge")?.takeIf { it.isNotBlank() }
                ?: coverObj?.optString("large")
                ?: ""

            val banner = obj.optString("bannerImage").takeIf { it.isNotBlank() } ?: poster
            val scoreVal = obj.optInt("averageScore", 0)
            val score = if (scoreVal > 0) String.format("%.1f", scoreVal / 10.0) else null
            val year = obj.optInt("seasonYear", 0).takeIf { it > 0 }?.toString()

            val genresJson = obj.optJSONArray("genres")
            val genres = mutableListOf<String>()
            if (genresJson != null) {
                for (g in 0 until genresJson.length()) {
                    genres.add(genresJson.optString(g))
                }
            }

            list.add(
                HomeMediaItem(
                    id = id.toString(),
                    title = title,
                    posterUrl = poster,
                    backdropUrl = banner,
                    rating = score,
                    year = year,
                    genres = genres.take(3),
                    type = if (isManga) "Manga" else "Anime",
                    anilistId = id
                )
            )
        }
        return list
    }

    private fun parseTmdbItems(rawJson: String?, isMovie: Boolean): List<HomeMediaItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val list = mutableListOf<HomeMediaItem>()
        try {
            val root = JSONObject(rawJson)
            val results = root.optJSONArray("results") ?: return emptyList()

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val id = item.optInt("id", 0)
                if (id == 0) continue

                val title = item.optString("title").takeIf { it.isNotBlank() }
                    ?: item.optString("name").takeIf { it.isNotBlank() }
                    ?: "Untitled"

                val posterPath = item.optString("poster_path")
                val backdropPath = item.optString("backdrop_path")
                if (posterPath.isBlank() && backdropPath.isBlank()) continue

                val poster = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else ""
                val backdrop = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/w1280$backdropPath" else poster

                val vote = item.optDouble("vote_average", 0.0)
                val rating = if (vote > 0.0) String.format("%.1f", vote) else null

                val date = item.optString("release_date").takeIf { it.isNotBlank() }
                    ?: item.optString("first_air_date")
                val year = if (!date.isNullOrBlank() && date.length >= 4) date.substring(0, 4) else null

                list.add(
                    HomeMediaItem(
                        id = id.toString(),
                        title = title,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        rating = rating,
                        year = year,
                        genres = listOf(if (isMovie) "Movie" else "Series"),
                        type = if (isMovie) "Movie" else "Series",
                        tmdbId = id
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    private suspend fun executeGraphQL(query: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("query", query)
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val req = okhttp3.Request.Builder()
                .url("https://graphql.anilist.co")
                .post(body.toString().toRequestBody(mediaType))
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .build()

            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            val resp = client.newCall(req).execute()
            if (resp.isSuccessful) {
                JSONObject(resp.body?.string() ?: "{}")
            } else null
        } catch (_: Exception) {
            null
        }
    }

    /* ---------------- Curated High-Quality Fallbacks ---------------- */

    private fun sampleContinueWatching(section: HomeSection): List<HomeMediaItem> {
        return when (section) {
            HomeSection.ANIME -> listOf(
                HomeMediaItem(
                    id = "21",
                    title = "One Piece",
                    posterUrl = "https://image.tmdb.org/t/p/w500/cMD9Ygz11yjqkfsVYG9flcu9nG1.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w1280/4Mt7ikaxyDKvgwf0j96p3i1F7F4.jpg",
                    rating = "8.9",
                    year = "1999",
                    genres = listOf("Action", "Adventure"),
                    type = "Anime",
                    progress = 0.65f,
                    episodeBadge = "Ep 1084"
                ),
                HomeMediaItem(
                    id = "113415",
                    title = "Jujutsu Kaisen Season 2",
                    posterUrl = "https://image.tmdb.org/t/p/w500/hFWP5HkbVEe40hrXgtCeKpRFHG2.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w1280/9yKSpY5ZtO3jXWb63QhU9m5EaOa.jpg",
                    rating = "8.8",
                    year = "2023",
                    genres = listOf("Action", "Supernatural"),
                    type = "Anime",
                    progress = 0.40f,
                    episodeBadge = "Ep 18"
                )
            )
            HomeSection.MOVIES -> listOf(
                HomeMediaItem(
                    id = "693134",
                    title = "Dune: Part Two",
                    posterUrl = "https://image.tmdb.org/t/p/w500/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w1280/xOMo8BRK7PfcJv9JCnx7s5hj0x2.jpg",
                    rating = "8.2",
                    year = "2024",
                    genres = listOf("Sci-Fi", "Adventure"),
                    type = "Movie",
                    progress = 0.82f,
                    episodeBadge = "1h 48m"
                )
            )
            HomeSection.SERIES -> listOf(
                HomeMediaItem(
                    id = "94605",
                    title = "Arcane",
                    posterUrl = "https://image.tmdb.org/t/p/w500/fqldf2t8ztc9aiwn396mlXAwNt1.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w1280/uDgy6hyPd82kOHh6I95FLtLnj6p.jpg",
                    rating = "9.0",
                    year = "2024",
                    genres = listOf("Animation", "Sci-Fi"),
                    type = "Series",
                    progress = 0.35f,
                    episodeBadge = "S2 E4"
                )
            )
            HomeSection.MANGA -> listOf(
                HomeMediaItem(
                    id = "105398",
                    title = "Solo Leveling",
                    posterUrl = "https://image.tmdb.org/t/p/w500/geCRueV3ElhRTr0xtJuClJknQd7.jpg",
                    rating = "8.9",
                    year = "2018",
                    genres = listOf("Action", "Fantasy"),
                    type = "Manga",
                    progress = 0.70f,
                    episodeBadge = "Ch. 142"
                )
            )
        }
    }

    private fun getFallbackData(section: HomeSection): HomeScreenState {
        val continueList = sampleContinueWatching(section)
        return when (section) {
            HomeSection.ANIME -> {
                val items = listOf(
                    HomeMediaItem("16498", "Attack on Titan", "https://image.tmdb.org/t/p/w500/hTP1DtLGFamjfu8WqjnuQdP1n4i.jpg", "https://image.tmdb.org/t/p/w1280/8BQXb2L99N1hQ7lT6LqYv7Q6B9R.jpg", "9.0", "2013", listOf("Action", "Drama"), "Anime", anilistId = 16498),
                    HomeMediaItem("101922", "Demon Slayer: Kimetsu no Yaiba", "https://image.tmdb.org/t/p/w500/xUfRZu2mi8jH6SzQEJGP6tjBuYj.jpg", "https://image.tmdb.org/t/p/w1280/nTvM4mhqZlHIgwIlPFJgtdJrHGp.jpg", "8.7", "2019", listOf("Action", "Fantasy"), "Anime", anilistId = 101922),
                    HomeMediaItem("145139", "Frieren: Beyond Journey's End", "https://image.tmdb.org/t/p/w500/sK3Y0FhKxT8Jq8Gv5b1X9pQ3W1a.jpg", "https://image.tmdb.org/t/p/w1280/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg", "9.2", "2023", listOf("Adventure", "Fantasy"), "Anime", anilistId = 145139),
                    HomeMediaItem("127230", "Chainsaw Man", "https://image.tmdb.org/t/p/w500/npdB6eFz4qt9CdG6Gh6UM9k54Ce.jpg", "https://image.tmdb.org/t/p/w1280/9yKSpY5ZtO3jXWb63QhU9m5EaOa.jpg", "8.5", "2022", listOf("Action", "Horror"), "Anime", anilistId = 127230),
                    HomeMediaItem("151807", "Solo Leveling", "https://image.tmdb.org/t/p/w500/geCRueV3ElhRTr0xtJuClJknQd7.jpg", "https://image.tmdb.org/t/p/w1280/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg", "8.5", "2024", listOf("Action", "Fantasy"), "Anime", anilistId = 151807)
                )
                HomeScreenState(
                    selectedSection = HomeSection.ANIME,
                    featured = items[2],
                    continueWatching = continueList,
                    shelves = listOf(
                        HomeCategoryRow("trending", "Trending Anime", items),
                        HomeCategoryRow("top_rated", "Top Rated Anime", items.reversed())
                    )
                )
            }
            HomeSection.MOVIES -> {
                val items = listOf(
                    HomeMediaItem("693134", "Dune: Part Two", "https://image.tmdb.org/t/p/w500/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg", "https://image.tmdb.org/t/p/w1280/xOMo8BRK7PfcJv9JCnx7s5hj0x2.jpg", "8.2", "2024", listOf("Sci-Fi", "Adventure"), "Movie", tmdbId = 693134),
                    HomeMediaItem("157336", "Interstellar", "https://image.tmdb.org/t/p/w500/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg", "https://image.tmdb.org/t/p/w1280/xJHokMbljvjADYdit5fK5VQsXEG.jpg", "8.7", "2014", listOf("Sci-Fi", "Drama"), "Movie", tmdbId = 157336),
                    HomeMediaItem("502356", "The Super Mario Bros. Movie", "https://image.tmdb.org/t/p/w500/qNBAXBIQlnOThrVvA6mA2B5ggV6.jpg", "https://image.tmdb.org/t/p/w1280/9n2tJBplPbg9v05f5v71Ka5v46A.jpg", "7.7", "2023", listOf("Animation", "Family"), "Movie", tmdbId = 502356),
                    HomeMediaItem("569094", "Spider-Man: Across the Spider-Verse", "https://image.tmdb.org/t/p/w500/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg", "https://image.tmdb.org/t/p/w1280/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg", "8.4", "2023", listOf("Animation", "Action"), "Movie", tmdbId = 569094)
                )
                HomeScreenState(
                    selectedSection = HomeSection.MOVIES,
                    featured = items[0],
                    continueWatching = continueList,
                    shelves = listOf(
                        HomeCategoryRow("trending_movies", "Trending Movies", items),
                        HomeCategoryRow("top_movies", "Top Rated Movies", items.reversed())
                    )
                )
            }
            HomeSection.SERIES -> {
                val items = listOf(
                    HomeMediaItem("94605", "Arcane", "https://image.tmdb.org/t/p/w500/fqldf2t8ztc9aiwn396mlXAwNt1.jpg", "https://image.tmdb.org/t/p/w1280/uDgy6hyPd82kOHh6I95FLtLnj6p.jpg", "9.0", "2024", listOf("Animation", "Sci-Fi"), "Series", tmdbId = 94605),
                    HomeMediaItem("1399", "Game of Thrones", "https://image.tmdb.org/t/p/w500/1XS1oqL89opfnbLl8WnZY1O1uJx.jpg", "https://image.tmdb.org/t/p/w1280/suopoADq0k8YZr4dQXcU6p0qYq2.jpg", "8.4", "2011", listOf("Drama", "Fantasy"), "Series", tmdbId = 1399),
                    HomeMediaItem("66732", "Stranger Things", "https://image.tmdb.org/t/p/w500/49WJfeN0moxb9IPfGn8AIqMGskD.jpg", "https://image.tmdb.org/t/p/w1280/56v2KjBlU4XaOv9rVYEQypROD7P.jpg", "8.6", "2016", listOf("Sci-Fi", "Drama"), "Series", tmdbId = 66732)
                )
                HomeScreenState(
                    selectedSection = HomeSection.SERIES,
                    featured = items[0],
                    continueWatching = continueList,
                    shelves = listOf(
                        HomeCategoryRow("trending_tv", "Trending Series", items),
                        HomeCategoryRow("popular_tv", "Popular Shows", items.reversed())
                    )
                )
            }
            HomeSection.MANGA -> {
                val items = listOf(
                    HomeMediaItem("105398", "Solo Leveling", "https://image.tmdb.org/t/p/w500/geCRueV3ElhRTr0xtJuClJknQd7.jpg", null, "8.9", "2018", listOf("Action", "Fantasy"), "Manga", anilistId = 105398),
                    HomeMediaItem("30013", "One Piece (Manga)", "https://image.tmdb.org/t/p/w500/cMD9Ygz11yjqkfsVYG9flcu9nG1.jpg", null, "9.2", "1997", listOf("Action", "Adventure"), "Manga", anilistId = 30013),
                    HomeMediaItem("119143", "Chainsaw Man (Manga)", "https://image.tmdb.org/t/p/w500/npdB6eFz4qt9CdG6Gh6UM9k54Ce.jpg", null, "8.8", "2018", listOf("Action", "Horror"), "Manga", anilistId = 119143)
                )
                HomeScreenState(
                    selectedSection = HomeSection.MANGA,
                    featured = items[0],
                    continueWatching = continueList,
                    shelves = listOf(
                        HomeCategoryRow("trending_manga", "Trending Manga", items),
                        HomeCategoryRow("popular_manga", "Popular Reads", items.reversed())
                    )
                )
            }
        }
    }
}
