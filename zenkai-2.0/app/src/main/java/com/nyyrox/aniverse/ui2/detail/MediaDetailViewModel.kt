package com.nyyrox.aniverse.ui2.detail

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
data class MediaDetailUiState(
    val item: SearchItem,
    val isLoading: Boolean = true,
    val error: String? = null,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val title: String = item.title,
    val tagline: String? = null,
    val metaLine: String = item.subtitle,
    val synopsis: String = "",
    val genres: List<String> = emptyList(),
    val unitsLabel: String = "Episodes",
    val units: List<DetailUnit> = emptyList(),
    val castLabel: String = "Characters",
    val cast: List<SearchItem> = emptyList(),
    val related: List<SearchItem> = emptyList(),
)

class MediaDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val aniList = AniListRepository()
    private val novels = UnifiedNovelRepository()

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

        val title = anime?.displayTitle ?: item.title
        // Always prioritize TMDB artwork over AniList when available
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

        val epCount = anime?.episodes ?: tmdb?.seasons?.sumOf { it.episodeCount } ?: 0
        val units = (1..minOf(epCount.coerceAtLeast(0), 50)).map { ep ->
            DetailUnit(
                id = "ep_$ep",
                title = "Episode $ep",
                subtitle = title,
                thumbnailUrl = backdrop,
            )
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
            "append_to_response=images,credits,recommendations&include_image_language=en,null",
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

        val seasons = if (isTv) {
            val sArr = obj.optJSONArray("seasons")
            buildList {
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        val s = sArr.optJSONObject(i) ?: continue
                        val sNum = s.optInt("season_number", -1)
                        if (sNum <= 0) continue
                        val epCount = s.optInt("episode_count", 0)
                        add(
                            DetailUnit(
                                id = "season_$sNum",
                                title = s.optString("name").ifBlank { "Season $sNum" },
                                subtitle = "$epCount episodes",
                                thumbnailUrl = s.optString("poster_path")
                                    .takeIf { it.isNotBlank() && it != "null" }
                                    ?.let { "https://image.tmdb.org/t/p/w342$it" } ?: poster,
                            ),
                        )
                    }
                }
            }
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
            unitsLabel = if (isTv) "Seasons" else "Playback",
            units = seasons,
            castLabel = "Cast",
            cast = cast,
            related = recs,
        )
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
            units = chapters.take(50).map { ch ->
                DetailUnit(id = ch.slug, title = ch.title, subtitle = ch.releaseTime)
            },
        )
    }
}
