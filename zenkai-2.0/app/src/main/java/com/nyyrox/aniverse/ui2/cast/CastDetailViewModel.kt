package com.nyyrox.aniverse.ui2.cast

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
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.search.SearchItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

@Immutable
data class CastDetailUiState(
    val item: SearchItem,
    val isLoading: Boolean = true,
    val error: String? = null,
    val name: String = item.title,
    val nativeName: String? = null,
    val photoUrl: String? = item.imageUrl,
    val roleLine: String? = item.subtitle.takeIf { it.isNotBlank() },
    val metaLine: String = "",
    val bio: String = "",
    val voiceActor: SearchItem? = null,
    val worksLabel: String = "Shows & Appearances",
    val works: List<SearchItem> = emptyList(),
    val washDominant: Color = Color(0xFF4A4A4A),
    val washTop: Color = Color(0xFF282828),
)

class CastDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val aniList = AniListRepository()
    private val imageLoader = ImageLoader(application.applicationContext)

    private val _state = MutableStateFlow<CastDetailUiState?>(null)
    val state: StateFlow<CastDetailUiState?> = _state.asStateFlow()

    fun load(item: SearchItem) {
        _state.value = CastDetailUiState(
            item = item,
            isLoading = true,
            name = item.title,
            photoUrl = item.imageUrl,
            roleLine = item.subtitle.takeIf { it.isNotBlank() },
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                when (item.media) {
                    Media.ANIME -> loadAniListCharacter(item)
                    else -> loadTmdbPerson(item)
                }
            }.onSuccess { loaded ->
                _state.value = loaded
                loaded.photoUrl?.takeIf { it.isNotBlank() }?.let(::extractWash)
            }.onFailure { err ->
                _state.value = CastDetailUiState(
                    item = item,
                    isLoading = false,
                    error = err.message ?: "Couldn't load bio details",
                    name = item.title,
                    photoUrl = item.imageUrl,
                    roleLine = item.subtitle.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private suspend fun loadAniListCharacter(item: SearchItem): CastDetailUiState {
        val charId = item.id.toIntOrNull() ?: return CastDetailUiState(
            item = item,
            isLoading = false,
            error = "Invalid character ID",
        )
        val ch = aniList.fetchCharacterDetail(charId) ?: return CastDetailUiState(
            item = item,
            isLoading = false,
            error = "Character details unavailable",
        )

        val nameObj = ch.optJSONObject("name")
        val fullName = nameObj?.optString("full")?.takeIf { it.isNotBlank() && it != "null" } ?: item.title
        val nativeName = nameObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
        val photo = ch.optJSONObject("image")?.optString("large")
            ?.takeIf { it.isNotBlank() && it != "null" } ?: item.imageUrl

        val gender = ch.optString("gender").takeIf { it.isNotBlank() && it != "null" }
        val age = ch.optString("age").takeIf { it.isNotBlank() && it != "null" }
        val dob = ch.optJSONObject("dateOfBirth")?.let { d ->
            val month = d.optInt("month", 0)
            val day = d.optInt("day", 0)
            val year = d.optInt("year", 0)
            listOfNotNull(
                if (month > 0 && day > 0) "${monthName(month)} $day" else null,
                if (year > 0) year.toString() else null,
            ).joinToString(", ").takeIf { it.isNotBlank() }
        }

        val metaLine = listOfNotNull(
            gender,
            age?.let { "Age $it" },
            dob?.let { "Born $it" },
        ).joinToString(" · ")

        val rawDesc = ch.optString("description").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val bio = cleanAniListBio(rawDesc)

        var voiceActor: SearchItem? = null
        val edges = ch.optJSONObject("media")?.optJSONArray("edges")
        val seenIds = HashSet<String>()
        val works = buildList {
            if (edges != null) {
                for (i in 0 until edges.length()) {
                    val edge = edges.optJSONObject(i) ?: continue
                    if (voiceActor == null) {
                        val vas = edge.optJSONArray("voiceActors")
                        val va = vas?.optJSONObject(0)
                        if (va != null) {
                            val vaName = va.optJSONObject("name")?.optString("full")
                                ?.takeIf { it.isNotBlank() && it != "null" }
                            val vaImg = va.optJSONObject("image")?.let { img ->
                                img.optString("large").takeIf { it.isNotBlank() && it != "null" }
                                    ?: img.optString("medium").takeIf { it.isNotBlank() && it != "null" }
                            }
                            if (vaName != null) {
                                voiceActor = SearchItem(
                                    id = va.optInt("id").toString(),
                                    media = Media.ANIME,
                                    title = vaName,
                                    subtitle = "Japanese Voice Actor",
                                    imageUrl = vaImg,
                                )
                            }
                        }
                    }
                    val node = edge.optJSONObject("node") ?: continue
                    val nodeId = node.optInt("id", 0)
                    if (nodeId <= 0) continue
                    val nodeType = node.optString("type").uppercase()
                    val mediaKind = if (nodeType == "MANGA") Media.MANGA else Media.ANIME
                    val dedupeKey = "${mediaKind.name}_$nodeId"
                    if (!seenIds.add(dedupeKey)) continue

                    val tObj = node.optJSONObject("title")
                    val title = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: continue
                    val cover = node.optJSONObject("coverImage")?.optString("large")
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    val role = edge.optString("characterRole").takeIf { it.isNotBlank() && it != "null" }
                        ?.lowercase()?.replaceFirstChar { it.uppercase() }
                    val format = node.optString("format").takeIf { it.isNotBlank() && it != "null" }
                    val ep = node.optInt("episodes", 0).takeIf { it > 0 }?.let { "$it ep" }
                    add(
                        SearchItem(
                            id = nodeId.toString(),
                            media = mediaKind,
                            title = title,
                            subtitle = listOfNotNull(role, format, ep).joinToString(" · "),
                            imageUrl = cover,
                            sourceKey = if (mediaKind == Media.ANIME) "anilist" else "manga",
                        ),
                    )
                }
            }
        }

        return CastDetailUiState(
            item = item,
            isLoading = false,
            name = fullName,
            nativeName = nativeName,
            photoUrl = photo,
            roleLine = item.subtitle.takeIf { it.isNotBlank() } ?: "Character",
            metaLine = metaLine,
            bio = bio,
            voiceActor = voiceActor,
            worksLabel = "Appears In",
            works = works,
        )
    }

    private suspend fun loadTmdbPerson(item: SearchItem): CastDetailUiState {
        val raw = TmdbRepository.executeTmdbGet(
            "/person/${item.id}",
            "append_to_response=combined_credits",
        ) ?: return CastDetailUiState(
            item = item,
            isLoading = false,
            error = "Cast details unavailable",
        )
        val obj = JSONObject(raw)
        val name = obj.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: item.title
        val bio = obj.optString("biography").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val dept = obj.optString("known_for_department").takeIf { it.isNotBlank() && it != "null" }
        val birthday = obj.optString("birthday").takeIf { it.isNotBlank() && it != "null" }
        val birthplace = obj.optString("place_of_birth").takeIf { it.isNotBlank() && it != "null" }
        val photo = obj.optString("profile_path")
            .takeIf { it.isNotBlank() && it != "null" && it.startsWith("/") }
            ?.let { "https://image.tmdb.org/t/p/w500$it" } ?: item.imageUrl

        val metaLine = listOfNotNull(
            birthday?.let { "Born $it" },
            birthplace,
        ).joinToString(" · ")

        val castArr = obj.optJSONObject("combined_credits")?.optJSONArray("cast")
        data class RawCredit(val popularity: Double, val item: SearchItem)
        val rawCredits = buildList {
            if (castArr != null) {
                val seen = HashSet<String>()
                for (i in 0 until castArr.length()) {
                    val c = castArr.optJSONObject(i) ?: continue
                    val id = c.optInt("id", 0)
                    if (id <= 0) continue
                    val mType = c.optString("media_type")
                    val mediaKind = when (mType) {
                        "tv" -> Media.SERIES
                        "movie" -> Media.MOVIES
                        else -> continue
                    }
                    val key = "${mediaKind.name}_$id"
                    if (!seen.add(key)) continue
                    val title = c.optString(if (mediaKind == Media.SERIES) "name" else "title")
                        .takeIf { it.isNotBlank() && it != "null" } ?: continue
                    val poster = c.optString("poster_path")
                        .takeIf { it.isNotBlank() && it != "null" && it.startsWith("/") }
                        ?.let { "https://image.tmdb.org/t/p/w342$it" }
                    val character = c.optString("character").takeIf { it.isNotBlank() && it != "null" }
                    val year = c.optString(if (mediaKind == Media.SERIES) "first_air_date" else "release_date")
                        .take(4).takeIf { it.length == 4 }
                    val pop = c.optDouble("popularity", 0.0)
                    add(
                        RawCredit(
                            popularity = pop,
                            item = SearchItem(
                                id = id.toString(),
                                media = mediaKind,
                                title = title,
                                subtitle = listOfNotNull(
                                    character ?: if (mediaKind == Media.SERIES) "Series" else "Movie",
                                    year,
                                ).joinToString(" · "),
                                imageUrl = poster,
                                sourceKey = "tmdb",
                            ),
                        ),
                    )
                }
            }
        }

        val sortedWorks = rawCredits
            .sortedByDescending { it.popularity }
            .take(24)
            .map { it.item }

        return CastDetailUiState(
            item = item,
            isLoading = false,
            name = name,
            photoUrl = photo,
            roleLine = item.subtitle.takeIf { it.isNotBlank() } ?: dept,
            metaLine = metaLine,
            bio = bio,
            worksLabel = "Known For",
            works = sortedWorks,
        )
    }

    private fun cleanAniListBio(raw: String): String {
        return raw
            .replace(Regex("~![\\s\\S]*?!~"), "") // strip spoiler blocks
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1") // markdown links
            .replace(Regex("__|\\*\\*|~~"), "")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun monthName(m: Int): String = when (m) {
        1 -> "Jan"
        2 -> "Feb"
        3 -> "Mar"
        4 -> "Apr"
        5 -> "May"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Aug"
        9 -> "Sep"
        10 -> "Oct"
        11 -> "Nov"
        12 -> "Dec"
        else -> ""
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
                    val dom = Color(p.getDominantColor(0xFF4A4A4A.toInt()))
                    val top = Color(p.getDarkMutedColor(0xFF282828.toInt()))
                    _state.value = _state.value?.copy(washDominant = dom, washTop = top)
                }
            }
        }
    }
}
