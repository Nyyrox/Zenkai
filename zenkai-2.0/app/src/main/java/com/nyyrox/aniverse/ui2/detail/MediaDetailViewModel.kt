package com.nyyrox.aniverse.ui2.detail

import android.app.Application
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.nyyrox.aniverse.data.AniListRepository
import com.nyyrox.aniverse.data.manga.MangaRepository
import com.nyyrox.aniverse.data.novel.UnifiedNovelRepository
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.search.SearchItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

@Immutable
data class DetailUnit(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
)

@Immutable
data class DetailVideo(
    val key: String,
    val name: String,
    val type: String,
)

@Immutable
data class DetailSeason(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
)

@Immutable
data class MediaDetailUiState(
    val item: SearchItem,
    val isLoading: Boolean = true,
    val error: String? = null,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val washDominant: Color = Color(0xFF8E8E8E),
    val washTop: Color = Color(0xFF595959),
    val title: String = item.title,
    val tagline: String? = null,
    val metaLine: String = item.subtitle,
    val synopsis: String = "",
    val genres: List<String> = emptyList(),
    val videos: List<DetailVideo> = emptyList(),
    val seasons: List<DetailSeason> = emptyList(),
    val selectedSeason: Int = 1,
    val unitsLabel: String = "Episodes",
    val units: List<DetailUnit> = emptyList(),
    val castLabel: String = "Characters",
    val cast: List<SearchItem> = emptyList(),
    val related: List<SearchItem> = emptyList(),
)

class MediaDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val aniList = AniListRepository()
    private val novels = UnifiedNovelRepository()
    private val imageLoader = ImageLoader(application.applicationContext)

    private val _state = MutableStateFlow<MediaDetailUiState?>(null)
    val state: StateFlow<MediaDetailUiState?> = _state.asStateFlow()

    fun load(item: SearchItem) {
        _state.value = MediaDetailUiState(
            item = item,
            isLoading = true,
            posterUrl = item.imageUrl,
            backdropUrl = item.imageUrl,
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                when (item.media) {
                    Media.ANIME -> loadAnime(item)
                    Media.MOVIES, Media.SERIES -> loadTmdb(item)
                    Media.MANGA -> loadManga(item)
                    Media.NOVELS -> loadNovel(item)
                    Media.MUSIC -> MediaDetailUiState(
                        item = item,
                        isLoading = false,
                        posterUrl = item.imageUrl,
                        backdropUrl = item.imageUrl,
                        synopsis = "Tap Play to start audio playback.",
                        unitsLabel = "Track",
                    )
                }
            }.onSuccess { loaded ->
                _state.value = loaded
                val img = loaded.backdropUrl ?: loaded.posterUrl
                if (!img.isNullOrBlank()) {
                    extractWash(img)
                }
            }.onFailure { err ->
                _state.value = MediaDetailUiState(
                    item = item,
                    isLoading = false,
                    error = err.message ?: "Failed to load details",
                    posterUrl = item.imageUrl,
                    backdropUrl = item.imageUrl,
                )
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        val current = _state.value ?: return
        if (current.item.media != Media.SERIES || current.selectedSeason == seasonNumber) return
        _state.value = current.copy(selectedSeason = seasonNumber, isLoading = true)
        viewModelScope.launch(Dispatchers.IO) {
            val episodes = fetchTmdbSeasonEpisodes(current.item.id, seasonNumber, current.backdropUrl)
            _state.value = _state.value?.copy(
                selectedSeason = seasonNumber,
                units = episodes,
                isLoading = false,
            )
        }
    }

    private suspend fun loadAnime(item: SearchItem): MediaDetailUiState = coroutineScope {
        val aniId = item.id.toIntOrNull() ?: 0
        val detailDef = async {
            if (aniId > 0) runCatching { aniList.detail(aniId) }.getOrNull() else null
        }
        val artworkDef = async {
            runCatching { TmdbRepository.getArtwork(anilistId = aniId, title = item.title) }.getOrNull()
        }
        val tmdbDetailsDef = async {
            runCatching { TmdbRepository.getDetails(anilistId = aniId, title = item.title) }.getOrNull()
        }

        val anime = detailDef.await()
        val art = artworkDef.await()
        val tmdb = tmdbDetailsDef.await()

        val mappedEpisodes = runCatching {
            TmdbRepository.fetchEpisodesMapped(
                anilistId = aniId,
                title = anime?.displayTitle ?: item.title,
                romajiTitle = anime?.romajiTitle,
                totalEpisodes = anime?.episodes,
                format = anime?.format,
            )
        }.getOrDefault(emptyMap())

        val title = anime?.displayTitle ?: item.title
        val backdrop = art?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: anime?.banner?.takeIf { it.isNotBlank() }
            ?: anime?.cover
            ?: item.imageUrl
        val poster = tmdb?.posters?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: anime?.cover
            ?: item.imageUrl
        val logo = art?.logoUrl?.takeIf { it.isNotBlank() }
            ?: tmdb?.logoUrl?.takeIf { it.isNotBlank() }

        val maxMapped = mappedEpisodes.keys.maxOrNull() ?: 0
        val airedByAniList = anime?.nextEpisode?.let { (it - 1).coerceAtLeast(0) }
        val availableEpCount = when {
            airedByAniList != null && airedByAniList > 0 -> airedByAniList
            maxMapped > 0 && anime?.status.equals("RELEASING", ignoreCase = true) -> maxMapped
            (anime?.episodes ?: 0) > 0 -> anime!!.episodes!!
            maxMapped > 0 -> maxMapped
            else -> tmdb?.seasons?.sumOf { it.episodeCount } ?: 0
        }
        val units = (1..availableEpCount.coerceAtLeast(0)).map { ep ->
            val mapped = mappedEpisodes[ep]
            val validStill = mapped?.stillUrl?.takeIf {
                it.isNotBlank() && !it.endsWith("/null") && !it.equals("null", ignoreCase = true)
            }
            DetailUnit(
                id = "ep_$ep",
                title = if (!mapped?.name.isNullOrBlank() && mapped?.name != "null") "$ep. ${mapped?.name}" else "Episode $ep",
                subtitle = mapped?.overview?.takeIf { it.isNotBlank() && it != "null" } ?: title,
                thumbnailUrl = validStill ?: backdrop,
            )
        }

        val videos = buildList {
            tmdb?.videos.orEmpty()
                .filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
                .forEach { v -> add(DetailVideo(v.key, v.name, v.type)) }
            val aniTrailer = anime?.trailerId?.takeIf { it.isNotBlank() }
            if (aniTrailer != null && none { it.key == aniTrailer }) {
                add(DetailVideo(aniTrailer, "$title — Official Trailer", "Trailer"))
            }
        }

        val chars = anime?.characters.orEmpty().take(12).map { ch ->
            SearchItem(
                id = ch.id.toString(),
                media = Media.ANIME,
                title = ch.name,
                subtitle = ch.voiceActorName ?: ch.role,
                imageUrl = ch.image,
            )
        }
        val recs = anime?.recommendations.orEmpty().take(12).map { r ->
            SearchItem(
                id = r.id.toString(),
                media = Media.ANIME,
                title = r.title,
                subtitle = listOfNotNull(r.format, r.episodes?.let { "$it ep" }).joinToString(" · "),
                imageUrl = r.cover,
                sourceKey = "anilist",
            )
        }

        MediaDetailUiState(
            item = item,
            isLoading = false,
            backdropUrl = backdrop,
            posterUrl = poster,
            logoUrl = logo,
            title = title,
            tagline = tmdb?.tagline?.takeIf { it.isNotBlank() },
            metaLine = listOfNotNull(
                anime?.displayFormat,
                anime?.seasonYear?.toString(),
                anime?.formattedStatus,
                anime?.score?.let { "★ ${String.format("%.1f", it / 10f)}" },
            ).joinToString(" · ").ifBlank { item.subtitle },
            synopsis = anime?.cleanDescription ?: tmdb?.overview.orEmpty(),
            genres = anime?.genres?.takeIf { it.isNotEmpty() } ?: tmdb?.genres.orEmpty(),
            videos = videos,
            unitsLabel = "Episodes",
            units = units,
            castLabel = "Characters",
            cast = chars,
            related = recs,
        )
    }

    private suspend fun loadTmdb(item: SearchItem): MediaDetailUiState {
        val isTv = item.media == Media.SERIES
        val type = if (isTv) "tv" else "movie"
        val raw = TmdbRepository.executeTmdbGet(
            "/$type/${item.id}",
            "append_to_response=images,credits,recommendations,videos&include_image_language=en,null",
        ) ?: return MediaDetailUiState(item = item, isLoading = false, posterUrl = item.imageUrl, backdropUrl = item.imageUrl)

        val obj = JSONObject(raw)
        val title = obj.optString(if (isTv) "name" else "title").ifBlank { item.title }
        val bdPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
        val postPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
        val logoPath = obj.optJSONObject("images")?.optJSONArray("logos")?.optJSONObject(0)
            ?.optString("file_path")?.takeIf { it.isNotBlank() && it != "null" }

        val backdrop = bdPath?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: item.imageUrl
        val poster = postPath?.let { "https://image.tmdb.org/t/p/w500$it" } ?: item.imageUrl
        val logo = logoPath?.let { "https://image.tmdb.org/t/p/w500$it" }

        val genresArr = obj.optJSONArray("genres")
        val genres = buildList {
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    genresArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }

        val videos = TmdbRepository.parseSortedYouTubeVideos(obj.optJSONObject("videos"))
            .map { DetailVideo(it.key, it.name, it.type) }

        val seasons = if (isTv) {
            val sArr = obj.optJSONArray("seasons")
            buildList {
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        val s = sArr.optJSONObject(i) ?: continue
                        val sNum = s.optInt("season_number", -1)
                        if (sNum <= 0) continue
                        add(
                            DetailSeason(
                                seasonNumber = sNum,
                                name = s.optString("name").ifBlank { "Season $sNum" },
                                episodeCount = s.optInt("episode_count", 0),
                            ),
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        val firstSeasonNum = seasons.firstOrNull()?.seasonNumber ?: 1
        val units = if (isTv) {
            fetchTmdbSeasonEpisodes(item.id, firstSeasonNum, backdrop)
        } else {
            emptyList()
        }

        val castArr = obj.optJSONObject("credits")?.optJSONArray("cast")
        val cast = buildList {
            if (castArr != null) {
                for (i in 0 until minOf(castArr.length(), 12)) {
                    val c = castArr.optJSONObject(i) ?: continue
                    val p = c.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
                        ?.let { "https://image.tmdb.org/t/p/w342$it" }
                    add(
                        SearchItem(
                            id = c.optInt("id").toString(),
                            media = item.media,
                            title = c.optString("name"),
                            subtitle = c.optString("character"),
                            imageUrl = p,
                        ),
                    )
                }
            }
        }

        val recsArr = obj.optJSONObject("recommendations")?.optJSONArray("results")
        val recs = buildList {
            if (recsArr != null) {
                for (i in 0 until minOf(recsArr.length(), 12)) {
                    val r = recsArr.optJSONObject(i) ?: continue
                    val p = r.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                        ?.let { "https://image.tmdb.org/t/p/w342$it" }
                    add(
                        SearchItem(
                            id = r.optInt("id").toString(),
                            media = item.media,
                            title = r.optString(if (isTv) "name" else "title"),
                            subtitle = if (isTv) "Series" else "Movie",
                            imageUrl = p,
                            sourceKey = item.sourceKey,
                        ),
                    )
                }
            }
        }

        return MediaDetailUiState(
            item = item,
            isLoading = false,
            backdropUrl = backdrop,
            posterUrl = poster,
            logoUrl = logo,
            title = title,
            tagline = obj.optString("tagline").takeIf { it.isNotBlank() && it != "null" },
            metaLine = listOfNotNull(
                if (isTv) "Series" else "Movie",
                obj.optString(if (isTv) "first_air_date" else "release_date").take(4).takeIf { it.length == 4 },
                obj.optDouble("vote_average", 0.0).takeIf { it > 0.0 }?.let { "★ ${String.format("%.1f", it)}" },
            ).joinToString(" · "),
            synopsis = obj.optString("overview").takeIf { it != "null" }.orEmpty(),
            genres = genres,
            videos = videos,
            seasons = seasons,
            selectedSeason = firstSeasonNum,
            unitsLabel = "Episodes",
            units = units,
            castLabel = "Cast",
            cast = cast,
            related = recs,
        )
    }

    private suspend fun fetchTmdbSeasonEpisodes(
        tvId: String,
        seasonNumber: Int,
        fallbackBackdrop: String?,
    ): List<DetailUnit> {
        val raw = TmdbRepository.executeTmdbGet("/tv/$tvId/season/$seasonNumber") ?: return emptyList()
        val arr = JSONObject(raw).optJSONArray("episodes") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val ep = arr.optJSONObject(i) ?: continue
                val num = ep.optInt("episode_number", i + 1)
                val name = ep.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: "Episode $num"
                val still = ep.optString("still_path").takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "https://image.tmdb.org/t/p/w500$it" } ?: fallbackBackdrop
                val overview = ep.optString("overview").takeIf { it.isNotBlank() && it != "null" }
                add(
                    DetailUnit(
                        id = "s${seasonNumber}_e$num",
                        title = "$num. $name",
                        subtitle = overview,
                        thumbnailUrl = still,
                    ),
                )
            }
        }
    }

    private suspend fun loadManga(item: SearchItem): MediaDetailUiState {
        val (_, info, chapters) = MangaRepository.resolveMangaDetails(item.id, item.title)
        val aniId = info?.anilistId ?: item.id.toIntOrNull() ?: 0
        val art = if (aniId > 0) runCatching { TmdbRepository.getArtwork(aniId, info?.title ?: item.title) }.getOrNull() else null
        return MediaDetailUiState(
            item = item,
            isLoading = false,
            backdropUrl = art?.backdropUrl ?: info?.banner ?: info?.poster ?: item.imageUrl,
            posterUrl = info?.poster ?: item.imageUrl,
            logoUrl = art?.logoUrl,
            title = info?.title ?: item.title,
            metaLine = listOfNotNull(info?.type, info?.status, info?.score?.let { "★ $it" }).joinToString(" · "),
            synopsis = info?.description.orEmpty(),
            genres = info?.genres.orEmpty(),
            unitsLabel = "Chapters (${chapters.size})",
            units = chapters.take(50).map { ch ->
                DetailUnit(
                    id = ch.chapterId,
                    title = ch.title?.takeIf { it.isNotBlank() } ?: "Chapter ${ch.number}",
                    subtitle = ch.releaseDate,
                )
            },
        )
    }

    private suspend fun loadNovel(item: SearchItem): MediaDetailUiState {
        val detail = novels.getDetail(item.id)
        val (chapters, _) = novels.getChapters(item.id, 1)
        return MediaDetailUiState(
            item = item,
            isLoading = false,
            backdropUrl = detail?.banner ?: detail?.cover ?: item.imageUrl,
            posterUrl = detail?.cover ?: item.imageUrl,
            title = detail?.title ?: item.title,
            metaLine = listOfNotNull(detail?.author, detail?.status, detail?.rating).joinToString(" · "),
            synopsis = detail?.synopsis.orEmpty(),
            genres = detail?.genres.orEmpty(),
            unitsLabel = "Chapters (${chapters.size})",
            units = chapters.map { ch ->
                DetailUnit(id = ch.slug, title = ch.title, subtitle = ch.releaseTime)
            },
        )
    }

    private fun extractWash(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(getApplication())
                    .data(url)
                    .allowHardware(false)
                    .size(160)
                    .build()
                val res = imageLoader.execute(req)
                val drawable = res.image?.asDrawable(getApplication<Application>().resources)
                val bitmap: Bitmap? = (drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    val p = Palette.from(bitmap).generate()
                    val dom = Color(p.getDominantColor(0xFF8E8E8E.toInt()))
                    val top = Color(p.getDarkMutedColor(0xFF595959.toInt()))
                    _state.value = _state.value?.copy(washDominant = dom, washTop = top)
                }
            }
        }
    }
}
