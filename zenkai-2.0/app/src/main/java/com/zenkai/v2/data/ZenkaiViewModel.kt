package com.zenkai.v2.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

data class HomeUiState(
    val isLoading: Boolean = true,
    val error: Boolean = false,
    val heroItems: List<MediaCardItem> = emptyList(),
    val trendingAnime: List<MediaCardItem> = emptyList(),
    val popularAnime: List<MediaCardItem> = emptyList(),
    val trendingMovies: List<MediaCardItem> = emptyList(),
    val topMovies: List<MediaCardItem> = emptyList(),
    val trendingSeries: List<MediaCardItem> = emptyList(),
    val topSeries: List<MediaCardItem> = emptyList()
)

data class SearchUiState(
    val query: String = "",
    val selectedKind: MediaKind? = null,
    val selectedGenreId: Int? = null,
    val isSearching: Boolean = false,
    val results: List<MediaCardItem> = emptyList()
)

data class DetailUiState(
    val isLoading: Boolean = false,
    val detail: MediaDetail? = null,
    val selectedSeason: Int = 1,
    val episodes: List<EpisodeItem> = emptyList()
)

data class PlayerUiState(
    val isResolving: Boolean = false,
    val stream: ResolvedStream? = null,
    val error: Boolean = false,
    val serverId: String = "",
    val isDub: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1
)

class ZenkaiViewModel(app: Application) : AndroidViewModel(app) {

    private val http = HttpClient(OkHttp) {
        engine {
            config {
                connectionSpecs(listOf(okhttp3.ConnectionSpec.RESTRICTED_TLS, okhttp3.ConnectionSpec.MODERN_TLS))
            }
        }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private val tmdb = TmdbClient(http)
    private val aniList = AniListClient(http)
    private val aniBridge = AniBridgeClient(app, http)
    val extractor = ZenkaiStreamExtractor(http)

    private val _themeMode = MutableStateFlow(AppPreferences.getThemeMode(app))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _languageCode = MutableStateFlow(AppPreferences.getLanguageCode(app))
    val languageCode: StateFlow<String> = _languageCode.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _continueWatching = MutableStateFlow(AppPreferences.getContinueWatching(app))
    val continueWatching: StateFlow<List<ContinueWatchingItem>> = _continueWatching.asStateFlow()

    private val _playerPrefs = MutableStateFlow(AppPreferences.getPlayerPrefs(app))
    val playerPrefs: StateFlow<PlayerPrefs> = _playerPrefs.asStateFlow()

    private val _library = MutableStateFlow(AppPreferences.getLibrary(app))
    val library: StateFlow<List<LibraryEntry>> = _library.asStateFlow()

    private val libJson = Json { ignoreUnknownKeys = true }

    init {
        viewModelScope.launch { aniBridge.ensureIndexLoaded() }
        loadHome()
    }

    fun setThemeMode(mode: ThemeMode) {
        AppPreferences.setThemeMode(getApplication(), mode)
        _themeMode.value = mode
    }

    fun setLanguage(code: String) {
        _languageCode.value = code
        AppPreferences.setLanguage(getApplication(), code)
    }

    fun updatePlayerPrefs(transform: (PlayerPrefs) -> PlayerPrefs) {
        val next = transform(_playerPrefs.value)
        _playerPrefs.value = next
        AppPreferences.savePlayerPrefs(getApplication(), next)
    }

    fun saveWatchProgress(
        item: MediaCardItem,
        season: Int,
        episode: Int,
        positionMs: Long,
        durationMs: Long
    ) {
        if (positionMs < 5_000L && durationMs <= 0L) return
        val entry = ContinueWatchingItem(
            card = item,
            season = season,
            episode = episode,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis()
        )
        val updated = (_continueWatching.value.filterNot {
            it.card.id == item.id && it.card.kind == item.kind
        } + entry).sortedByDescending { it.updatedAt }.take(20)
        _continueWatching.value = updated
        AppPreferences.saveContinueWatching(getApplication(), updated)
    }

    fun setLibraryStatus(item: MediaCardItem, status: WatchStatus?) {
        val current = _library.value.filterNot {
            it.card.id == item.id && it.card.kind == item.kind
        }
        val next = if (status == null) {
            current
        } else {
            (listOf(LibraryEntry(card = item, status = status, updatedAt = System.currentTimeMillis())) + current)
        }
        _library.value = next
        AppPreferences.saveLibrary(getApplication(), next)
    }

    fun exportLibraryJson(): String = libJson.encodeToString(_library.value)

    fun importLibraryJson(raw: String): Int {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return 0
        val parsed = runCatching { libJson.decodeFromString<List<LibraryEntry>>(trimmed) }.getOrNull()
        if (parsed != null && parsed.isNotEmpty()) {
            val merged = (parsed + _library.value).distinctBy { "${it.card.kind}_${it.card.id}" }
            _library.value = merged
            AppPreferences.saveLibrary(getApplication(), merged)
            return parsed.size
        }
        return 0
    }

    suspend fun importAniListWatchlist(username: String): Int {
        val clean = username.trim()
        if (clean.isBlank()) return 0
        val query = """
            query (${'$'}user: String) {
              MediaListCollection(userName: ${'$'}user, type: ANIME) {
                lists {
                  entries {
                    status
                    media {
                      id
                      title { english romaji }
                      coverImage { large }
                      bannerImage
                      seasonYear
                      averageScore
                      episodes
                      description(asHtml: false)
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val bodyText = runCatching {
            val payload = """{"query":${libJson.encodeToString(query)},"variables":{"user":${libJson.encodeToString(clean)}}}"""
            http.post("https://graphql.anilist.co") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.bodyAsText()
        }.getOrNull() ?: return 0

        val root = runCatching { libJson.parseToJsonElement(bodyText) as? JsonObject }.getOrNull() ?: return 0
        val data = root["data"] as? JsonObject ?: return 0
        val col = data["MediaListCollection"] as? JsonObject ?: return 0
        val lists = col["lists"] as? JsonArray ?: return 0
        val imported = mutableListOf<LibraryEntry>()
        val now = System.currentTimeMillis()
        for (lEl in lists) {
            val entries = (lEl as? JsonObject)?.get("entries") as? JsonArray ?: continue
            for (eEl in entries) {
                val eObj = eEl as? JsonObject ?: continue
                val statusStr = (eObj["status"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val status = when (statusStr) {
                    "CURRENT", "REPEATING" -> WatchStatus.WATCHING
                    "PLANNING" -> WatchStatus.PLAN_TO_WATCH
                    "COMPLETED" -> WatchStatus.COMPLETED
                    "PAUSED" -> WatchStatus.PAUSED
                    "DROPPED" -> WatchStatus.DROPPED
                    else -> WatchStatus.PLAN_TO_WATCH
                }
                val m = eObj["media"] as? JsonObject ?: continue
                val id = (m["id"] as? JsonPrimitive)?.intOrNull ?: continue
                val tObj = m["title"] as? JsonObject
                val title = (tObj?.get("english") as? JsonPrimitive)?.contentOrNull
                    ?: (tObj?.get("romaji") as? JsonPrimitive)?.contentOrNull
                    ?: continue
                val cover = ((m["coverImage"] as? JsonObject)?.get("large") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val banner = (m["bannerImage"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val year = (m["seasonYear"] as? JsonPrimitive)?.intOrNull?.toString().orEmpty()
                val score = (m["averageScore"] as? JsonPrimitive)?.doubleOrNull?.div(10.0)
                val eps = (m["episodes"] as? JsonPrimitive)?.intOrNull
                val desc = (m["description"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                imported += LibraryEntry(
                    card = MediaCardItem(
                        id = id,
                        kind = MediaKind.ANIME,
                        title = title,
                        posterUrl = cover,
                        backdropUrl = banner,
                        year = year,
                        rating = score,
                        overview = desc,
                        episodeCount = eps
                    ),
                    status = status,
                    updatedAt = now
                )
            }
        }
        if (imported.isNotEmpty()) {
            val merged = (imported + _library.value).distinctBy { "${it.card.kind}_${it.card.id}" }
            _library.value = merged
            AppPreferences.saveLibrary(getApplication(), merged)
        }
        return imported.size
    }

    fun loadHome() {
        viewModelScope.launch {
            _homeState.update { it.copy(isLoading = true, error = false) }
            runCatching {
                coroutineScope {
                    val ta = async { aniList.getTrendingAnime() }
                    val pa = async { aniList.getPopularAnime() }
                    val tm = async { tmdb.getTrendingMovies() }
                    val topM = async { tmdb.getTopMovies() }
                    val ts = async { tmdb.getTrendingSeries() }
                    val topS = async { tmdb.getTopSeries() }

                    val tmList = tm.await()
                    val tsList = ts.await()
                    val taList = ta.await()

                    val heroCandidates = buildList {
                        tmList.take(3).forEach { add(it) }
                        tsList.take(3).forEach { add(it) }
                        taList.take(2).forEach { add(it) }
                    }
                    val enrichedHero = heroCandidates.map { item ->
                        async {
                            if (item.kind == MediaKind.ANIME) {
                                val mapped = aniBridge.resolve(item.id)
                                val logo = mapped?.tmdbId?.let { tid ->
                                    tmdb.fetchLogoUrl(tid, mapped.tmdbKind)
                                }.orEmpty()
                                item.copy(logoUrl = logo)
                            } else {
                                item.copy(logoUrl = tmdb.fetchLogoUrl(item.id, item.kind))
                            }
                        }
                    }.map { it.await() }

                    HomeUiState(
                        isLoading = false,
                        error = false,
                        heroItems = enrichedHero,
                        trendingAnime = taList,
                        popularAnime = pa.await(),
                        trendingMovies = tmList,
                        topMovies = topM.await(),
                        trendingSeries = tsList,
                        topSeries = topS.await()
                    )
                }
            }.onSuccess { state ->
                val allEmpty = state.trendingAnime.isEmpty() && state.trendingMovies.isEmpty() && state.trendingSeries.isEmpty()
                _homeState.value = state.copy(error = allEmpty)
                if (_searchState.value.results.isEmpty() && _searchState.value.query.isBlank()) {
                    _searchState.update {
                        it.copy(results = (state.trendingMovies + state.trendingSeries + state.trendingAnime).distinctBy { c -> "${c.kind}_${c.id}" })
                    }
                }
            }.onFailure {
                _homeState.update { it.copy(isLoading = false, error = true) }
            }
        }
    }

    fun setBrowseFilter(kind: MediaKind?, genreId: Int? = _searchState.value.selectedGenreId) {
        _searchState.update { it.copy(selectedKind = kind, selectedGenreId = genreId) }
        val q = _searchState.value.query.trim()
        if (q.length >= 2) {
            search(q)
            return
        }
        viewModelScope.launch {
            _searchState.update { it.copy(isSearching = true) }
            val items = runCatching {
                when (kind) {
                    MediaKind.ANIME -> (_homeState.value.trendingAnime + _homeState.value.popularAnime).distinctBy { it.id }
                    MediaKind.MOVIE -> tmdb.discover(MediaKind.MOVIE, genreId)
                    MediaKind.SERIES -> tmdb.discover(MediaKind.SERIES, genreId)
                    null -> coroutineScope {
                        if (genreId != null) {
                            val m = async { tmdb.discover(MediaKind.MOVIE, genreId) }
                            val s = async { tmdb.discover(MediaKind.SERIES, genreId) }
                            (m.await() + s.await())
                        } else {
                            val h = _homeState.value
                            (h.trendingMovies + h.trendingSeries + h.trendingAnime).distinctBy { "${it.kind}_${it.id}" }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            _searchState.update { it.copy(isSearching = false, results = items) }
        }
    }

    fun search(query: String) {
        _searchState.update { it.copy(query = query) }
        val q = query.trim()
        if (q.length < 2) {
            setBrowseFilter(_searchState.value.selectedKind, _searchState.value.selectedGenreId)
            return
        }
        viewModelScope.launch {
            _searchState.update { it.copy(isSearching = true) }
            val kindFilter = _searchState.value.selectedKind
            val combined = runCatching {
                coroutineScope {
                    val a = if (kindFilter == null || kindFilter == MediaKind.ANIME) async { aniList.searchAnime(q) } else null
                    val m = if (kindFilter != MediaKind.ANIME) async { tmdb.searchMulti(q) } else null
                    val list = (a?.await().orEmpty() + m?.await().orEmpty())
                    if (kindFilter != null) list.filter { it.kind == kindFilter } else list
                }
            }.getOrDefault(emptyList())
            _searchState.update { it.copy(isSearching = false, results = combined) }
        }
    }

    fun loadDetail(item: MediaCardItem) {
        viewModelScope.launch {
            _detailState.value = DetailUiState(isLoading = true, detail = MediaDetail(card = item))
            val full = when (item.kind) {
                MediaKind.ANIME -> coroutineScope {
                    val aniDeferred = async { aniList.getAnimeDetail(item.id) }
                    val bridgeDeferred = async { aniBridge.resolve(item.id) }
                    val aniDetail = aniDeferred.await()
                    val bridge = bridgeDeferred.await()
                    if (aniDetail != null && bridge?.tmdbId != null) {
                        val logoDeferred = async { tmdb.fetchLogoUrl(bridge.tmdbId, bridge.tmdbKind) }
                        val tmdbEpsDeferred = async {
                            if (bridge.tmdbKind == MediaKind.SERIES) tmdb.getSeasonEpisodes(bridge.tmdbId, bridge.season)
                            else emptyList()
                        }
                        val logo = logoDeferred.await()
                        val tmdbEps = tmdbEpsDeferred.await().associateBy { it.number }
                        val aniZipEps = aniBridge.getCachedEpisodeMap(item.id)
                        val mergedEps = aniDetail.episodes.map { ep ->
                            val tEp = tmdbEps[ep.number]
                            val zEp = aniZipEps[ep.number]
                            ep.copy(
                                title = zEp?.title?.takeIf { it.isNotBlank() } ?: tEp?.title?.takeIf { it.isNotBlank() } ?: ep.title,
                                overview = zEp?.overview?.takeIf { it.isNotBlank() } ?: tEp?.overview.orEmpty(),
                                stillUrl = zEp?.stillUrl?.takeIf { it.isNotBlank() }
                                    ?: tEp?.stillUrl?.takeIf { it.isNotBlank() }
                                    ?: aniDetail.card.backdropUrl.ifBlank { aniDetail.card.posterUrl },
                                runtimeMin = zEp?.runtimeMin ?: tEp?.runtimeMin
                            )
                        }
                        aniDetail.copy(
                            card = aniDetail.card.copy(logoUrl = logo),
                            imdbId = bridge.imdbId ?: aniDetail.imdbId,
                            episodes = mergedEps
                        )
                    } else if (aniDetail != null) {
                        val aniZipEps = aniBridge.getCachedEpisodeMap(item.id)
                        val mergedEps = aniDetail.episodes.map { ep ->
                            val zEp = aniZipEps[ep.number]
                            ep.copy(
                                title = zEp?.title?.takeIf { it.isNotBlank() } ?: ep.title,
                                overview = zEp?.overview.orEmpty(),
                                stillUrl = zEp?.stillUrl?.takeIf { it.isNotBlank() }
                                    ?: aniDetail.card.backdropUrl.ifBlank { aniDetail.card.posterUrl },
                                runtimeMin = zEp?.runtimeMin
                            )
                        }
                        aniDetail.copy(episodes = mergedEps)
                    } else null
                }
                MediaKind.MOVIE -> {
                    val d = tmdb.getDetails(item.id, item.kind)
                    d?.copy(
                        episodes = listOf(
                            EpisodeItem(
                                number = 1,
                                title = d.card.title,
                                overview = d.card.overview,
                                stillUrl = d.card.backdropUrl.ifBlank { d.card.posterUrl },
                                runtimeMin = d.runtimeMin
                            )
                        )
                    )
                }
                MediaKind.SERIES -> tmdb.getDetails(item.id, item.kind)
            }
            if (full != null) {
                val firstSeason = full.seasons.firstOrNull()?.seasonNumber ?: 1
                _detailState.value = DetailUiState(
                    isLoading = false,
                    detail = full,
                    selectedSeason = firstSeason,
                    episodes = full.episodes
                )
            } else {
                _detailState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun selectSeason(tvId: Int, seasonNumber: Int) {
        viewModelScope.launch {
            _detailState.update { it.copy(selectedSeason = seasonNumber) }
            val eps = tmdb.getSeasonEpisodes(tvId, seasonNumber)
            _detailState.update { it.copy(episodes = eps) }
        }
    }

    fun playItem(
        item: MediaCardItem,
        season: Int = 1,
        episode: Int = 1,
        serverId: String? = null,
        isDub: Boolean = false,
        imdbId: String? = null,
        overrideTitle: String? = null
    ) {
        val servers = extractor.serversFor(item.kind)
        val chosenServer = serverId ?: servers.first().id
        viewModelScope.launch {
            _playerState.value = PlayerUiState(
                isResolving = true,
                stream = null,
                error = false,
                serverId = chosenServer,
                isDub = isDub,
                season = season,
                episode = episode
            )
            val resolved = extractor.resolveStream(
                item = item,
                season = season,
                episode = episode,
                serverId = chosenServer,
                isDub = isDub,
                imdbId = imdbId,
                overrideTitle = overrideTitle
            )
            _playerState.update {
                it.copy(
                    isResolving = false,
                    stream = resolved,
                    error = resolved == null
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        http.close()
    }
}
