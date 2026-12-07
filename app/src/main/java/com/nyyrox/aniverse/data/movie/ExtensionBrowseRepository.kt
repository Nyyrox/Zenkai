package com.nyyrox.aniverse.data.movie

import com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime
import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.InstalledExtensionPlugin
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.absoluteValue

data class ExtensionFilterOption(
    val id: String,
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false,
    val categoryType: String? = null
)

data class ExtensionSourceInfo(
    val serverId: String,
    val name: String,
    val iconUrl: String,
    val kindLabel: String,
    val langCode: String,
    val supportedCategories: List<String>,
    val isInstalledExternal: Boolean,
    val isCs3: Boolean,
    val isStremio: Boolean,
    val supportsMainPageBrowse: Boolean,
    val isNovel: Boolean = false,
    val isManga: Boolean = false
)

data class ExtensionCatalogItem(
    val serverId: String,
    val pluginName: String,
    val title: String,
    val url: String,
    val posterUrl: String = "",
    val year: Int? = null,
    val type: String = "movie",
    val subtitleTag: String = "",
    val qualityTag: String = "",
    val scoreText: String? = null,
    val isHorizontal: Boolean = false,
    val tmdbIdHint: Int? = null,
    val imdbIdHint: String? = null,
    val dataUrlOverride: String? = null,
    val categoryTags: List<String> = emptyList()
)

data class ExtensionBrowseSection(
    val name: String,
    val isHorizontal: Boolean = false,
    val items: List<ExtensionCatalogItem> = emptyList()
)

data class ExtensionSearchSection(
    val source: ExtensionSourceInfo,
    val items: List<ExtensionCatalogItem>,
    val isLoading: Boolean = false
)

data class ExtensionDetailState(
    val requestToken: String,
    val serverId: String,
    val pluginName: String,
    val details: MovieDetails,
    val episodesByDubAndSeason: Map<String, Map<Int, List<MovieEpisode>>>,
    val episodeDataUrlByKey: Map<String, String>,
    val dubStatuses: List<String>,
    val recommendations: List<ExtensionCatalogItem>,
    val itemUrl: String,
    val directMovieDataUrl: String? = null,
    val tmdbIdHint: Int? = null,
    val imdbIdHint: String? = null,
    val mainApiClassName: String? = null,
    val resolvedType: String? = null,
    val sourceRequestUrl: String = itemUrl
)

data class ExtensionLaunchRequest(
    val token: String,
    val item: ExtensionCatalogItem,
    val season: Int = 1,
    val episode: Int = 1,
    val audio: String? = null,
    val episodeDataUrl: String? = null
)

/**
 * Unified discovery, search, filter, and detail/player handoff bridge across installed
 * CloudStream `.cs3` plugins, Stremio addons, QuickJS providers, and enabled built-in sources.
 */
object ExtensionBrowseRepository {

    private val stremioClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val tokenSeq = AtomicLong(1L)
    private val launchRequests = ConcurrentHashMap<String, ExtensionLaunchRequest>()
    private val loadedDetailCache = ConcurrentHashMap<String, ExtensionDetailState>()
    private val cs3FilterCache = ConcurrentHashMap<String, List<ExtensionFilterOption>>()

    fun registerLaunchRequest(
        item: ExtensionCatalogItem,
        season: Int = 1,
        episode: Int = 1,
        audio: String? = null,
        episodeDataUrl: String? = null
    ): String {
        val token = "ext_${tokenSeq.getAndIncrement()}"
        launchRequests[token] = ExtensionLaunchRequest(
            token = token,
            item = item,
            season = season,
            episode = episode,
            audio = audio,
            episodeDataUrl = episodeDataUrl ?: item.dataUrlOverride
        )
        if (launchRequests.size > 160) {
            val oldest = launchRequests.keys.firstOrNull { it != token }
            if (oldest != null) {
                launchRequests.remove(oldest)
                loadedDetailCache.remove(oldest)
            }
        }
        return token
    }

    fun getLaunchRequest(token: String?): ExtensionLaunchRequest? =
        token?.let { launchRequests[it] }

    fun getCachedDetailState(token: String?): ExtensionDetailState? =
        token?.let { loadedDetailCache[it] }

    /**
     * Pins an alternate picked candidate onto an existing extension session by minting a fresh
     * request token for that item so detail/episode loading and playback never reuse stale caches.
     */
    fun pinCandidateRequest(
        baseReq: ExtensionLaunchRequest,
        candidate: MovieManualCandidate,
        fallbackType: String
    ): ExtensionLaunchRequest {
        val updatedItem = baseReq.item.copy(
            url = candidate.url.ifBlank { candidate.id },
            title = candidate.title,
            type = candidate.type.ifBlank { fallbackType },
            posterUrl = candidate.posterUrl.ifBlank { baseReq.item.posterUrl },
            year = candidate.year ?: baseReq.item.year,
            imdbIdHint = candidate.imdbId ?: baseReq.item.imdbIdHint,
            tmdbIdHint = candidate.tmdbId ?: baseReq.item.tmdbIdHint,
            dataUrlOverride = null
        )
        val newToken = registerLaunchRequest(
            item = updatedItem,
            season = baseReq.season,
            episode = baseReq.episode,
            audio = baseReq.audio,
            episodeDataUrl = null
        )
        return launchRequests[newToken] ?: baseReq.copy(
            token = newToken,
            item = updatedItem,
            episodeDataUrl = null
        )
    }

    fun updateCachedEpisodeDataUrl(
        token: String,
        dub: String?,
        season: Int,
        episode: Int,
        fallbackDirectUrl: String? = null
    ): String? {
        val state = loadedDetailCache[token] ?: return fallbackDirectUrl
        val effDub = dub?.takeIf { it.isNotBlank() }
            ?: state.dubStatuses.firstOrNull()
            ?: "None"
        return state.episodeDataUrlByKey["$effDub:$season:$episode"]
            ?: state.episodeDataUrlByKey.entries.firstOrNull { (k, _) ->
                k.endsWith(":$season:$episode")
            }?.value
            ?: state.directMovieDataUrl
            ?: fallbackDirectUrl
    }

    fun stableSyntheticMovieId(serverId: String, itemUrl: String, title: String): Int {
        val rawHash = "$serverId|$itemUrl|$title".hashCode().absoluteValue.coerceAtLeast(10_000)
        return -(rawHash % 8_000_000)
    }

    /**
     * Builds a locked [MovieServerOption] strictly representing the originating extension
     * for an extension-launched detail/player flow, even if media-type filters would hide it.
     */
    fun buildLockedServerOption(req: ExtensionLaunchRequest): MovieServerOption {
        val installed = ZenkaiPluginManager.findInstalledByServerId(req.item.serverId)
        val spec = ZenkaiPluginManager.plugins.value.firstOrNull {
            it.spec.id.equals(req.item.serverId, ignoreCase = true)
        }?.spec
        return MovieServerOption(
            id = installed?.serverId ?: spec?.id ?: req.item.serverId,
            label = installed?.name ?: spec?.name ?: req.item.pluginName,
            tags = when {
                installed != null -> listOfNotNull(
                    installed.kind.badge,
                    installed.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                )
                spec != null -> spec.tags.ifEmpty { listOf("Built-in") }
                else -> listOf("Extension")
            },
            isDirect = spec?.isDirectServer ?: true
        )
    }

    /**
     * Collects enabled installed external extensions that support extension-driven search/browse
     * (CloudStream `.cs3` plugins and Stremio addons). Built-ins and TMDB-only scripts are excluded
     * unless [includeBuiltins] is explicitly enabled.
     */
    fun getActiveExtensionSources(includeBuiltins: Boolean = false): List<ExtensionSourceInfo> {
        val installedVideo = ZenkaiPluginManager.getInstalledMovieProviders(mediaType = null)
            .filter { ext ->
                includeBuiltins || ext.kind == ExtensionKind.CS3_PLUGIN || ext.kind == ExtensionKind.STREMIO_ADDON
            }
            .map { ext ->
                val cats = normalizeCategoryLabels(ext.types)
                val isStremioSearchable = ext.kind == ExtensionKind.STREMIO_ADDON &&
                    ext.types.any { it.startsWith("stremio_cat:") }
                ExtensionSourceInfo(
                    serverId = ext.serverId,
                    name = ext.name,
                    iconUrl = ext.iconUrl,
                    kindLabel = ext.kind.badge,
                    langCode = ext.lang,
                    supportedCategories = cats,
                    isInstalledExternal = true,
                    isCs3 = ext.kind == ExtensionKind.CS3_PLUGIN,
                    isStremio = ext.kind == ExtensionKind.STREMIO_ADDON,
                    supportsMainPageBrowse = ext.kind == ExtensionKind.CS3_PLUGIN || isStremioSearchable
                )
            }
        val installedManga = ZenkaiPluginManager.getInstalledMangaPlugins().map { ext ->
            ExtensionSourceInfo(
                serverId = ext.serverId,
                name = ext.name,
                iconUrl = ext.iconUrl,
                kindLabel = ext.kind.badge,
                langCode = ext.lang,
                supportedCategories = listOf("Manga"),
                isInstalledExternal = true,
                isCs3 = false,
                isStremio = false,
                supportsMainPageBrowse = true,
                isManga = true
            )
        }
        val installedNovels = ZenkaiPluginManager.getInstalledNovelPlugins().map { ext ->
            ExtensionSourceInfo(
                serverId = ext.serverId,
                name = ext.name,
                iconUrl = ext.iconUrl,
                kindLabel = ext.kind.badge,
                langCode = ext.lang,
                supportedCategories = listOf("Novels"),
                isInstalledExternal = true,
                isCs3 = false,
                isStremio = false,
                supportsMainPageBrowse = true,
                isNovel = true
            )
        }
        val pLang = ZenkaiPluginManager.primaryLanguage.value.trim().lowercase()
        val sLang = ZenkaiPluginManager.secondaryLanguage.value.trim().lowercase()
        fun langRank(code: String): Int {
            val clean = code.trim().lowercase().substringBefore("-").substringBefore("_")
            return when {
                pLang.isNotBlank() && clean == pLang -> 0
                sLang.isNotBlank() && clean == sLang -> 1
                clean.isBlank() || clean in setOf("universal", "all", "multi", "none") -> 2
                clean == "en" -> 3
                else -> 4
            }
        }
        val installed = (installedVideo + installedManga + installedNovels)
            .sortedWith(compareBy<ExtensionSourceInfo> { langRank(it.langCode) }.thenBy { it.name })
        if (!includeBuiltins) return installed

        val builtinIds = installed.map { it.serverId.lowercase() }.toHashSet()
        val builtins = ZenkaiPluginManager.plugins.value
            .filter { it.enabled && it.spec.isDirectServer && it.spec.id !in builtinIds }
            .sortedBy { it.priority }
            .map { st ->
                val cats = normalizeCategoryLabels(st.spec.supportedTypes)
                ExtensionSourceInfo(
                    serverId = st.spec.id,
                    name = st.spec.name,
                    iconUrl = "",
                    kindLabel = "Built-in",
                    langCode = if (st.spec.id in setOf("bollyflix", "rogmovies", "moviesdrive", "moviesmod", "hdhub4u")) "hi" else "en",
                    supportedCategories = cats,
                    isInstalledExternal = false,
                    isCs3 = false,
                    isStremio = false,
                    supportsMainPageBrowse = false
                )
            }
        return installed + builtins
    }

    fun availableCategoryFilters(sources: List<ExtensionSourceInfo>): List<String> {
        val order = listOf(
            "Anime", "Movies", "TV Series", "Live TV", "Torrents",
            "Manga", "Novels", "Asian Dramas", "Cartoons", "Documentaries"
        )
        val present = linkedSetOf<String>()
        sources.forEach { src ->
            src.supportedCategories.forEach { present += it }
        }
        val ordered = order.filter { it in present } + present.filter { it !in order }
        return listOf("All") + ordered
    }

    private fun normalizeCategoryLabels(rawTypes: Collection<String>): List<String> {
        val out = linkedSetOf<String>()
        rawTypes.forEach { raw ->
            val l = raw.trim().lowercase(Locale.US)
            when {
                l.startsWith("stremio_cat:movie") -> out += "Movies"
                l.startsWith("stremio_cat:series") -> out += "TV Series"
                l.startsWith("stremio_cat:anime") -> out += "Anime"
                l.startsWith("stremio_cat:tv") || l.startsWith("stremio_cat:channel") -> out += "Live TV"
                l == "movie" || l == "movies" || l == "film" -> out += "Movies"
                l == "animemovie" || l == "animemovies" -> {
                    out += "Anime"
                    out += "Movies"
                }
                l == "tv" || l == "series" || l == "tvseries" || l == "show" -> out += "TV Series"
                l == "anime" || l == "ova" || l == "donghua" -> out += "Anime"
                l == "live" || l == "livetv" || l == "iptv" || l == "channel" -> out += "Live TV"
                l == "torrent" || l == "torrents" -> out += "Torrents"
                l == "manga" || l == "manhwa" || l == "manhua" -> out += "Manga"
                l == "novel" || l == "novels" || l == "lightnovel" -> out += "Novels"
                l == "asiandrama" -> {
                    out += "Asian Dramas"
                    out += "TV Series"
                }
                l == "cartoon" -> {
                    out += "Cartoons"
                    out += "TV Series"
                }
                l == "documentary" -> {
                    out += "Documentaries"
                    out += "Movies"
                }
            }
        }
        return out.toList().ifEmpty { listOf("Movies", "TV Series") }
    }

    private fun cleanCategories(categories: Set<String>): Set<String> =
        categories.filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }.toSet()

    private fun categoryMatchesSource(source: ExtensionSourceInfo, categories: Set<String>): Boolean {
        val eff = cleanCategories(categories)
        if (eff.isEmpty()) return true
        return eff.any { cat -> source.supportedCategories.any { it.equals(cat, ignoreCase = true) } }
    }

    private fun categoryMatchesItemType(itemType: String, category: String): Boolean {
        if (category == "All" || category.isBlank()) return true
        val t = itemType.lowercase(Locale.US)
        return when (category) {
            "Movies" -> t == "movie"
            "TV Series", "Asian Dramas", "Cartoons" -> t == "tv" || t == "series"
            "Anime" -> t == "anime"
            "Live TV" -> t == "live"
            "Torrents" -> t == "torrent"
            "Manga" -> t == "manga"
            "Novels" -> t == "novel"
            "Documentaries" -> t == "movie" || t == "documentary"
            else -> true
        }
    }

    private fun itemMatchesCategories(item: ExtensionCatalogItem, categories: Set<String>): Boolean {
        val eff = cleanCategories(categories)
        if (eff.isEmpty()) return true
        if (item.categoryTags.isNotEmpty()) {
            return eff.any { cat -> item.categoryTags.any { it.equals(cat, ignoreCase = true) } }
        }
        return eff.any { cat -> categoryMatchesItemType(item.type, cat) }
    }

    internal fun filterItemsByCategories(
        items: List<ExtensionCatalogItem>,
        categories: Set<String>,
        sourceSupportedCategories: Collection<String> = emptyList()
    ): List<ExtensionCatalogItem> {
        val eff = cleanCategories(categories)
        if (eff.isEmpty() || items.isEmpty()) return items
        val strict = items.filter { itemMatchesCategories(it, eff) }
        if (strict.isNotEmpty()) return strict
        val specialtyCategories = setOf("Anime", "Live TV", "Torrents", "Asian Dramas", "Cartoons", "Documentaries")
        val sourceSupportsAnySelected = sourceSupportedCategories.isNotEmpty() &&
            eff.any { cat -> sourceSupportedCategories.any { it.equals(cat, ignoreCase = true) } }
        val sourceCovered = sourceSupportsAnySelected && (
            sourceSupportedCategories.all { s -> eff.any { it.equals(s, ignoreCase = true) } } ||
                eff.any { it in specialtyCategories }
            )
        return if (sourceCovered) items else emptyList()
    }

    private fun resolveExtensionTypeQueryParam(categories: Set<String>): String {
        val eff = cleanCategories(categories)
        if (eff.size != 1) return ""
        return when (eff.first()) {
            "Movies", "Documentaries" -> "movie"
            "TV Series", "Asian Dramas", "Cartoons" -> "tv"
            "Anime" -> "anime"
            "Live TV" -> "live"
            "Torrents" -> "torrent"
            "Manga" -> "manga"
            "Novels" -> "novel"
            else -> ""
        }
    }

    private fun toStremioQueryTail(addon: InstalledExtensionPlugin): Pair<String, String> {
        val mUrl = addon.manifestUrl.ifBlank { addon.sourceUrl }.trim()
        val qIdx = mUrl.indexOf('?')
        val queryTail = if (qIdx >= 0) mUrl.substring(qIdx) else ""
        val clean = if (qIdx >= 0) mUrl.substring(0, qIdx) else mUrl
        val baseUrl = clean.removeSuffix("/manifest.json").trimEnd('/')
        return baseUrl to queryTail
    }

    private fun parseStremioCatalogFilters(addon: InstalledExtensionPlugin): List<ExtensionFilterOption> {
        return addon.types.filter { it.startsWith("stremio_cat:") }.mapIndexedNotNull { idx, marker ->
            val parts = marker.split(":")
            if (parts.size < 4) return@mapIndexedNotNull null
            val catType = parts[1]
            val catId = parts.subList(2, parts.size - 1).joinToString(":")
            val niceType = when (catType.lowercase()) {
                "series" -> "Series"
                "tv", "channel" -> "Live TV"
                "anime" -> "Anime"
                else -> "Movies"
            }
            val niceId = catId.replace("_", " ").replace("-", " ")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            ExtensionFilterOption(
                id = "stremio_${idx}_${catType}_$catId",
                name = "$niceType · $niceId",
                data = "$catType|$catId",
                categoryType = catType
            )
        }
    }

    /**
     * Returns dynamic browse filters exposed directly by the chosen installed extension.
     */
    suspend fun getExtensionFilters(serverId: String): List<ExtensionFilterOption> = withContext(Dispatchers.IO) {
        val ext = ZenkaiPluginManager.findInstalledByServerId(serverId)
        if (ext == null) {
            val spec = ZenkaiPluginManager.plugins.value.firstOrNull { it.spec.id.equals(serverId, true) }?.spec
                ?: return@withContext emptyList()
            return@withContext normalizeCategoryLabels(spec.supportedTypes).map { cat ->
                ExtensionFilterOption(
                    id = "builtin_$cat",
                    name = cat,
                    data = if (cat == "Movies") "movie" else "tv",
                    categoryType = if (cat == "Movies") "movie" else "tv"
                )
            }
        }
        cs3FilterCache[ext.serverId]?.let { if (it.isNotEmpty()) return@withContext it }

        val result = when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> {
                CloudStreamCs3Runtime.getAvailableFilters(ext).map { f ->
                    ExtensionFilterOption(
                        id = f.id,
                        name = f.name,
                        data = f.data,
                        horizontalImages = f.horizontalImages
                    )
                }
            }
            ExtensionKind.STREMIO_ADDON -> parseStremioCatalogFilters(ext)
            else -> emptyList()
        }.ifEmpty {
            normalizeCategoryLabels(ext.types).map { cat ->
                ExtensionFilterOption(
                    id = "type_$cat",
                    name = cat,
                    data = if (cat == "Movies") "movie" else "tv",
                    categoryType = cat
                )
            }
        }
        if (result.isNotEmpty()) cs3FilterCache[ext.serverId] = result
        result
    }

    /**
     * Fetches paginated browse content strictly for a single installed extension and selected filter.
     */
    suspend fun browseExtension(
        serverId: String,
        filter: ExtensionFilterOption?,
        page: Int = 1,
        categories: Set<String> = emptySet()
    ): Pair<List<ExtensionBrowseSection>, Boolean> = withContext(Dispatchers.IO) {
        val ext = ZenkaiPluginManager.findInstalledByServerId(serverId)
        if (ext == null) {
            return@withContext emptyList<ExtensionBrowseSection>() to false
        }
        val extSupportedCats = normalizeCategoryLabels(ext.types)
        when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> {
                val (sections, hasNext) = CloudStreamCs3Runtime.fetchMainPage(
                    plugin = ext,
                    filterData = filter?.data,
                    filterName = filter?.name.orEmpty(),
                    horizontalImages = filter?.horizontalImages ?: false,
                    page = page,
                    filterId = filter?.id
                )
                val mapped = sections.mapNotNull { sec ->
                    val allItems = sec.items.map { m -> m.toCatalogItem(ext.serverId, ext.name) }
                    val filtered = filterItemsByCategories(allItems, categories, extSupportedCats)
                    if (filtered.isEmpty()) null
                    else ExtensionBrowseSection(
                        name = sec.name,
                        isHorizontal = sec.isHorizontal,
                        items = filtered
                    )
                }
                mapped to hasNext
            }
            ExtensionKind.STREMIO_ADDON -> {
                val (baseUrl, queryTail) = toStremioQueryTail(ext)
                val catData = filter?.data?.takeIf { it.contains("|") }
                    ?: parseStremioCatalogFilters(ext).firstOrNull()?.data
                    ?: return@withContext emptyList<ExtensionBrowseSection>() to false
                val catType = catData.substringBefore("|")
                val catId = catData.substringAfter("|")
                val encodedCat = URLEncoder.encode(catId, "UTF-8").replace("+", "%20")
                val skip = ((page - 1) * 20).coerceAtLeast(0)
                val skipSeg = if (skip > 0) "/skip=$skip" else ""
                val url = "$baseUrl/catalog/$catType/$encodedCat$skipSeg.json$queryTail"
                val raw = withTimeoutOrNull(9_000L) {
                    val req = Request.Builder().url(url).header("Accept", "application/json").build()
                    stremioClient.newCall(req).execute().use { if (it.isSuccessful) it.body.string() else null }
                } ?: return@withContext emptyList<ExtensionBrowseSection>() to false
                val parsed = parseStremioMetas(raw, ext.serverId, ext.name, catType)
                val items = filterItemsByCategories(parsed, categories, extSupportedCats)
                if (items.isEmpty()) emptyList<ExtensionBrowseSection>() to false
                else listOf(ExtensionBrowseSection(filter?.name ?: ext.name, false, items)) to (items.size >= 15)
            }
            ExtensionKind.JS_NOVEL_PLUGIN -> {
                val raw = com.nyyrox.aniverse.data.config.ZenkaiJsEngine.fetchPopularNovels(ext, page).map { n ->
                    ExtensionCatalogItem(
                        serverId = ext.serverId,
                        pluginName = ext.name,
                        title = n.title,
                        url = n.slug,
                        posterUrl = n.cover,
                        type = "novel",
                        subtitleTag = n.stats.orEmpty(),
                        scoreText = n.rating,
                        categoryTags = listOf("Novels")
                    )
                }
                val items = filterItemsByCategories(raw, categories, listOf("Novels"))
                if (items.isEmpty()) emptyList<ExtensionBrowseSection>() to false
                else listOf(ExtensionBrowseSection(ext.name, false, items)) to (items.size >= 15)
            }
            ExtensionKind.JS_MANGA_PLUGIN -> {
                val raw = com.nyyrox.aniverse.data.config.ZenkaiJsEngine.fetchPopularManga(ext, page).map { m ->
                    ExtensionCatalogItem(
                        serverId = ext.serverId,
                        pluginName = ext.name,
                        title = m.title,
                        url = m.id,
                        posterUrl = m.poster.orEmpty(),
                        type = "manga",
                        subtitleTag = m.chapter.orEmpty(),
                        scoreText = m.rating,
                        categoryTags = listOf("Manga")
                    )
                }
                val items = filterItemsByCategories(raw, categories, listOf("Manga"))
                if (items.isEmpty()) emptyList<ExtensionBrowseSection>() to false
                else listOf(ExtensionBrowseSection(ext.name, false, items)) to (items.size >= 15)
            }
            else -> emptyList<ExtensionBrowseSection>() to false
        }
    }

    /**
     * Searches strictly a single installed extension (`CS3`, `Stremio`, `JS Manga`, or `JS Novel`)
     * with zero built-in/TMDB fallback.
     */
    suspend fun searchSingleExtension(
        source: ExtensionSourceInfo,
        query: String,
        categories: Set<String> = emptySet()
    ): List<ExtensionCatalogItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val ext = ZenkaiPluginManager.findInstalledByServerId(source.serverId)
            ?: return@withContext emptyList()
        val typeParam = resolveExtensionTypeQueryParam(categories)
        val items = when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> {
                CloudStreamCs3Runtime.searchMatches(ext, q, typeParam).map { it.toCatalogItem(ext.serverId, ext.name) }
            }
            ExtensionKind.STREMIO_ADDON -> {
                searchStremioCatalog(ext, q, typeParam)
            }
            ExtensionKind.JS_NOVEL_PLUGIN -> {
                com.nyyrox.aniverse.data.config.ZenkaiJsEngine.searchNovels(ext, q, 1).map { n ->
                    ExtensionCatalogItem(
                        serverId = ext.serverId,
                        pluginName = ext.name,
                        title = n.title,
                        url = n.slug,
                        posterUrl = n.cover,
                        type = "novel",
                        subtitleTag = n.stats.orEmpty(),
                        scoreText = n.rating,
                        categoryTags = listOf("Novels")
                    )
                }
            }
            ExtensionKind.JS_MANGA_PLUGIN -> {
                com.nyyrox.aniverse.data.config.ZenkaiJsEngine.searchManga(ext, q, 1).map { m ->
                    ExtensionCatalogItem(
                        serverId = ext.serverId,
                        pluginName = ext.name,
                        title = m.title,
                        url = m.id,
                        posterUrl = m.poster.orEmpty(),
                        type = "manga",
                        subtitleTag = m.chapter.orEmpty(),
                        scoreText = m.rating,
                        categoryTags = listOf("Manga")
                    )
                }
            }
            else -> emptyList()
        }
        val effSupportedCats = source.supportedCategories.ifEmpty { normalizeCategoryLabels(ext.types) }
        filterItemsByCategories(items, categories, effSupportedCats)
    }

    /**
     * Searches strictly one installed extension by [serverId] for manual match dialogs (zero TMDB fallback).
     */
    suspend fun searchStrictExtensionMatches(
        serverId: String,
        query: String,
        type: String = ""
    ): List<MovieManualCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val ext = ZenkaiPluginManager.findInstalledByServerId(serverId)
            ?: return@withContext emptyList()
        val items = when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> {
                CloudStreamCs3Runtime.searchMatches(ext, q, type).map { it.toCatalogItem(ext.serverId, ext.name) }
            }
            ExtensionKind.STREMIO_ADDON -> {
                val typeFilter = when {
                    type.equals("tv", true) || type.equals("series", true) -> "series"
                    type.equals("anime", true) -> "anime"
                    type.equals("movie", true) -> "movie"
                    else -> ""
                }
                searchStremioCatalog(ext, q, typeFilter)
            }
            else -> emptyList()
        }
        items.map { item ->
            MovieManualCandidate(
                id = item.url,
                title = item.title,
                url = item.url,
                year = item.year,
                type = item.type,
                posterUrl = item.posterUrl,
                sourceServerId = ext.serverId,
                tmdbId = item.tmdbIdHint,
                imdbId = item.imdbIdHint
            )
        }
    }

    /**
     * Streams grouped extension search sections progressively across matching installed extensions only.
     */
    fun searchGroupedExtensionsFlow(
        query: String,
        categories: Set<String> = emptySet(),
        sources: List<ExtensionSourceInfo>
    ): Flow<List<ExtensionSearchSection>> = channelFlow {
        val clean = query.trim()
        if (clean.length < 2) {
            send(emptyList())
            return@channelFlow
        }
        val matchingSources = sources.filter { it.isInstalledExternal && categoryMatchesSource(it, categories) }
        if (matchingSources.isEmpty()) {
            send(emptyList())
            return@channelFlow
        }
        val resultsMap = ConcurrentHashMap<String, ExtensionSearchSection>()
        val orderMap = matchingSources.mapIndexed { idx, s -> s.serverId to idx }.toMap()

        coroutineScope {
            matchingSources.take(14).forEach { src ->
                launch {
                    val items = runCatching {
                        withTimeoutOrNull(18_000L) {
                            searchSingleExtension(src, clean, categories)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                    if (items.isNotEmpty()) {
                        resultsMap[src.serverId] = ExtensionSearchSection(src, items, isLoading = false)
                        val ordered = resultsMap.values.sortedBy { orderMap[it.source.serverId] ?: 999 }
                        trySend(ordered)
                    }
                }
            }
        }
        val finalOrdered = resultsMap.values.sortedBy { orderMap[it.source.serverId] ?: 999 }
        send(finalOrdered)
        awaitClose {}
    }

    /**
     * Fetches default browse rows across installed extensions when no specific extension is picked.
     */
    suspend fun browseOverviewAcrossExtensions(
        sources: List<ExtensionSourceInfo>,
        categories: Set<String> = emptySet()
    ): List<ExtensionSearchSection> = coroutineScope {
        val cleanCats = cleanCategories(categories)
        val candidates = sources.filter {
            it.isInstalledExternal && it.supportsMainPageBrowse && categoryMatchesSource(it, cleanCats)
        }.take(6)
        candidates.map { src ->
            async(Dispatchers.IO) {
                val filters = getExtensionFilters(src.serverId)
                val preferredFilter = filters.firstOrNull { f ->
                    cleanCats.isEmpty() || cleanCats.any { cat ->
                        val catLower = cat.removeSuffix("s").lowercase(Locale.US)
                        f.name.lowercase(Locale.US).contains(catLower) ||
                            (cat == "Movies" && f.categoryType.equals("movie", true)) ||
                            (cat == "TV Series" && (f.categoryType.equals("series", true) || f.categoryType.equals("tv", true))) ||
                            (cat == "Anime" && f.categoryType.equals("anime", true))
                    }
                } ?: filters.firstOrNull()
                val (sections, _) = browseExtension(src.serverId, preferredFilter, page = 1, categories = cleanCats)
                val flatItems = sections.flatMap { it.items }
                    .distinctBy { it.url }
                    .take(20)
                if (flatItems.isNotEmpty()) ExtensionSearchSection(src, flatItems) else null
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun searchStremioCatalog(
        addon: InstalledExtensionPlugin,
        query: String,
        typeFilter: String
    ): List<ExtensionCatalogItem> {
        val (baseUrl, queryTail) = toStremioQueryTail(addon)
        val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        val cats = parseStremioCatalogFilters(addon)
            .filter { typeFilter.isBlank() || it.categoryType.equals(typeFilter, ignoreCase = true) }
            .ifEmpty {
                listOf(
                    ExtensionFilterOption("m", "Movies", "movie|top", categoryType = "movie"),
                    ExtensionFilterOption("s", "Series", "series|top", categoryType = "series")
                )
            }
        for (cat in cats.take(3)) {
            val catType = cat.data.substringBefore("|")
            val catId = cat.data.substringAfter("|")
            val encCat = URLEncoder.encode(catId, "UTF-8").replace("+", "%20")
            val url = "$baseUrl/catalog/$catType/$encCat/search=$encoded.json$queryTail"
            val raw = withTimeoutOrNull(8_000L) {
                val req = Request.Builder().url(url).header("Accept", "application/json").build()
                stremioClient.newCall(req).execute().use { if (it.isSuccessful) it.body.string() else null }
            } ?: continue
            val parsed = parseStremioMetas(raw, addon.serverId, addon.name, catType)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun parseStremioMetas(
        rawJson: String,
        serverId: String,
        pluginName: String,
        fallbackType: String
    ): List<ExtensionCatalogItem> {
        val metas = runCatching { JSONObject(rawJson).optJSONArray("metas") }.getOrNull() ?: return emptyList()
        val normType = when {
            fallbackType.equals("series", true) -> "tv"
            fallbackType.equals("tv", true) || fallbackType.equals("channel", true) -> "live"
            else -> "movie"
        }
        return buildList {
            for (i in 0 until metas.length()) {
                val m = metas.optJSONObject(i) ?: continue
                val id = m.optString("id").trim()
                val title = m.optString("name").trim()
                if (id.isBlank() || title.isBlank()) continue
                val poster = m.optString("poster").trim()
                val yr = Regex("""\b(19\d{2}|20\d{2})\b""").find(m.optString("releaseInfo"))?.groupValues?.get(1)?.toIntOrNull()
                val rating = m.optString("imdbRating").toDoubleOrNull()?.let { String.format(Locale.US, "%.1f", it) }
                val mType = when (m.optString("type").lowercase()) {
                    "series" -> "tv"
                    "tv", "channel" -> "live"
                    "anime" -> "anime"
                    else -> normType
                }
                val mCatTags = when (mType) {
                    "tv" -> listOf("TV Series")
                    "live" -> listOf("Live TV")
                    "anime" -> listOf("Anime")
                    else -> listOf("Movies")
                }
                add(
                    ExtensionCatalogItem(
                        serverId = serverId,
                        pluginName = pluginName,
                        title = title,
                        url = id,
                        posterUrl = poster,
                        year = yr,
                        type = mType,
                        scoreText = rating,
                        imdbIdHint = id.takeIf { it.startsWith("tt", true) },
                        categoryTags = mCatTags
                    )
                )
            }
        }.distinctBy { it.url }
    }

    private fun CloudStreamCs3Runtime.ManualSearchMatch.toCatalogItem(serverId: String, pluginName: String) =
        ExtensionCatalogItem(
            serverId = serverId,
            pluginName = pluginName,
            title = title,
            url = url,
            posterUrl = posterUrl,
            year = year,
            type = type,
            subtitleTag = episodeSummary,
            qualityTag = qualityTag,
            scoreText = scoreText,
            isHorizontal = isHorizontal,
            categoryTags = categoryTags
        )

    /**
     * Loads full details, seasons, episodes, audio tracks, and recommendations strictly on the basis
     * of its originating extension, with zero TMDB or other-extension fallback.
     */
    suspend fun loadExtensionDetails(requestToken: String): ExtensionDetailState? = withContext(Dispatchers.IO) {
        val req = launchRequests[requestToken] ?: return@withContext null
        val item = req.item
        loadedDetailCache[requestToken]?.takeIf { cached ->
            cached.sourceRequestUrl.equals(item.url, ignoreCase = true) ||
                cached.itemUrl.equals(item.url, ignoreCase = true)
        }?.let { return@withContext it }
        val ext = ZenkaiPluginManager.findInstalledByServerId(item.serverId) ?: return@withContext null

        val state = when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> loadCs3DetailsState(requestToken, ext, item)
            ExtensionKind.STREMIO_ADDON -> loadStremioDetailsState(requestToken, ext, item)
            ExtensionKind.JS_MOVIE_PROVIDER -> buildDirectItemDetailState(requestToken, item, ext.name, ext.serverId)
            ExtensionKind.JS_NOVEL_PLUGIN, ExtensionKind.JS_MANGA_PLUGIN -> null
        }?.copy(sourceRequestUrl = item.url)
        if (state != null) {
            loadedDetailCache[requestToken] = state
        }
        state
    }

    private suspend fun loadCs3DetailsState(
        requestToken: String,
        plugin: InstalledExtensionPlugin,
        item: ExtensionCatalogItem
    ): ExtensionDetailState {
        val loaded = CloudStreamCs3Runtime.loadDetails(plugin, item.url, item.type)
        val effType = loaded?.type ?: item.type
        val detailsType = when (effType) {
            "tv", "anime", "series" -> "tv"
            "live" -> "live"
            "torrent" -> "torrent"
            else -> "movie"
        }
        val synthId = loaded?.tmdbIdHint?.takeIf { it > 0 }
            ?: stableSyntheticMovieId(plugin.serverId, item.url, item.title)

        val dubList = loaded?.dubStatuses.orEmpty().ifEmpty { listOf("None") }
        val epsByDubAndSeason = linkedMapOf<String, MutableMap<Int, MutableList<MovieEpisode>>>()
        val dataUrlMap = mutableMapOf<String, String>()

        loaded?.episodes.orEmpty().forEach { ep ->
            val dubBucket = epsByDubAndSeason.getOrPut(ep.dubStatus) { linkedMapOf() }
            val list = dubBucket.getOrPut(ep.season) { mutableListOf() }
            list += MovieEpisode(
                episodeNumber = ep.episode,
                name = ep.name,
                overview = ep.overview,
                still = ep.posterUrl,
                runtime = ep.runtime,
                airDate = null
            )
            dataUrlMap["${ep.dubStatus}:${ep.season}:${ep.episode}"] = ep.dataUrl
        }

        val sortedEpsByDub = epsByDubAndSeason.mapValues { (_, seasonMap) ->
            seasonMap.toSortedMap().mapValues { (_, list) ->
                list.sortedBy { it.episodeNumber }
            }
        }
        val firstDub = dubList.first()
        val seasonsList = sortedEpsByDub[firstDub].orEmpty().map { (sNum, list) ->
            MovieSeason(sNum, "Season $sNum", list.size)
        }

        val details = MovieDetails(
            id = synthId,
            type = detailsType,
            title = loaded?.title?.ifBlank { item.title } ?: item.title,
            poster = loaded?.posterUrl?.ifBlank { item.posterUrl } ?: item.posterUrl.takeIf { it.isNotBlank() },
            backdrop = loaded?.backdropUrl?.ifBlank { loaded.posterUrl.ifBlank { item.posterUrl } } ?: item.posterUrl.takeIf { it.isNotBlank() },
            year = (loaded?.year ?: item.year)?.toString(),
            rating = loaded?.rating,
            overview = loaded?.plot.orEmpty().ifBlank { "Source: ${plugin.name}" },
            tagline = plugin.name,
            runtime = loaded?.runtimeMinutes,
            status = loaded?.statusText,
            genres = loaded?.tags.orEmpty().mapIndexed { i, t -> MovieGenre(i + 1, t) },
            seasons = seasonsList,
            imdbId = loaded?.imdbIdHint ?: item.imdbIdHint
        )

        val recs = loaded?.recommendations.orEmpty().map { m -> m.toCatalogItem(plugin.serverId, plugin.name) }
        return ExtensionDetailState(
            requestToken = requestToken,
            serverId = plugin.serverId,
            pluginName = plugin.name,
            details = details,
            episodesByDubAndSeason = sortedEpsByDub,
            episodeDataUrlByKey = dataUrlMap,
            dubStatuses = dubList.filterNot { it == "None" },
            recommendations = recs,
            itemUrl = loaded?.url ?: item.url,
            directMovieDataUrl = loaded?.directMovieDataUrl,
            tmdbIdHint = loaded?.tmdbIdHint,
            imdbIdHint = loaded?.imdbIdHint ?: item.imdbIdHint,
            mainApiClassName = loaded?.mainApiClassName,
            resolvedType = effType
        )
    }

    private suspend fun loadStremioDetailsState(
        requestToken: String,
        addon: InstalledExtensionPlugin,
        item: ExtensionCatalogItem
    ): ExtensionDetailState {
        val (baseUrl, queryTail) = toStremioQueryTail(addon)
        val stremioType = when {
            item.type.equals("live", true) -> "tv"
            item.type.equals("tv", true) || item.type.equals("series", true) -> "series"
            else -> "movie"
        }
        val encId = URLEncoder.encode(item.url, "UTF-8").replace("+", "%20")
        val raw = withTimeoutOrNull(8_000L) {
            val req = Request.Builder().url("$baseUrl/meta/$stremioType/$encId.json$queryTail").header("Accept", "application/json").build()
            stremioClient.newCall(req).execute().use { if (it.isSuccessful) it.body.string() else null }
        }
        val metaObj = raw?.let { runCatching { JSONObject(it).optJSONObject("meta") }.getOrNull() }
        if (metaObj == null) {
            return buildDirectItemDetailState(requestToken, item, addon.name, addon.serverId)
        }
        val title = metaObj.optString("name").ifBlank { item.title }
        val poster = metaObj.optString("poster").ifBlank { item.posterUrl }.takeIf { it.isNotBlank() }
        val bg = metaObj.optString("background").ifBlank { poster.orEmpty() }.takeIf { it.isNotBlank() }
        val overview = metaObj.optString("description").ifBlank { "Source: ${addon.name}" }
        val yearStr = Regex("""\b(19\d{2}|20\d{2})\b""").find(metaObj.optString("releaseInfo"))?.groupValues?.get(1)
            ?: item.year?.toString()
        val rating = metaObj.optString("imdbRating").toDoubleOrNull()
        val genres = buildList {
            val arr = metaObj.optJSONArray("genres") ?: metaObj.optJSONArray("genre")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val g = arr.optString(i).trim()
                    if (g.isNotBlank()) add(MovieGenre(i + 1, g))
                }
            }
        }
        val seasonMap = linkedMapOf<Int, MutableList<MovieEpisode>>()
        val dataUrlMap = mutableMapOf<String, String>()
        val videos = metaObj.optJSONArray("videos")
        if (videos != null) {
            for (i in 0 until videos.length()) {
                val v = videos.optJSONObject(i) ?: continue
                val s = v.optInt("season", 1).coerceAtLeast(1)
                val e = v.optInt("episode", i + 1).coerceAtLeast(1)
                val vidId = v.optString("id").ifBlank { "${item.url}:$s:$e" }
                seasonMap.getOrPut(s) { mutableListOf() } += MovieEpisode(
                    episodeNumber = e,
                    name = v.optString("title").ifBlank { v.optString("name") }.ifBlank { "Episode $e" },
                    overview = v.optString("overview"),
                    still = v.optString("thumbnail").takeIf { it.isNotBlank() },
                    runtime = null,
                    airDate = v.optString("released").takeIf { it.isNotBlank() }
                )
                dataUrlMap["None:$s:$e"] = vidId
            }
        }
        val sortedMap = seasonMap.toSortedMap().mapValues { (_, list) -> list.sortedBy { it.episodeNumber } }
        val seasons = sortedMap.map { (s, eps) -> MovieSeason(s, "Season $s", eps.size) }
        val synthId = stableSyntheticMovieId(addon.serverId, item.url, title)
        val details = MovieDetails(
            id = synthId,
            type = when {
                stremioType == "series" -> "tv"
                stremioType == "tv" -> "live"
                else -> "movie"
            },
            title = title,
            poster = poster,
            backdrop = bg,
            year = yearStr,
            rating = rating,
            overview = overview,
            tagline = addon.name,
            runtime = null,
            status = null,
            genres = genres,
            seasons = seasons,
            imdbId = item.imdbIdHint ?: metaObj.optString("imdb_id").takeIf { it.startsWith("tt", true) }
        )
        return ExtensionDetailState(
            requestToken = requestToken,
            serverId = addon.serverId,
            pluginName = addon.name,
            details = details,
            episodesByDubAndSeason = mapOf("None" to sortedMap),
            episodeDataUrlByKey = dataUrlMap,
            dubStatuses = emptyList(),
            recommendations = emptyList(),
            itemUrl = item.url,
            imdbIdHint = details.imdbId
        )
    }

    private fun buildDirectItemDetailState(
        requestToken: String,
        item: ExtensionCatalogItem,
        pluginName: String,
        serverId: String
    ): ExtensionDetailState {
        val normType = when {
            item.type.equals("tv", true) || item.type.equals("anime", true) || item.type.equals("series", true) -> "tv"
            item.type.equals("live", true) -> "live"
            item.type.equals("torrent", true) -> "torrent"
            else -> "movie"
        }
        val effectiveDetails = MovieDetails(
            id = stableSyntheticMovieId(serverId, item.url, item.title),
            type = normType,
            title = item.title,
            poster = item.posterUrl.takeIf { it.isNotBlank() },
            backdrop = item.posterUrl.takeIf { it.isNotBlank() },
            year = item.year?.toString(),
            rating = item.scoreText?.toDoubleOrNull(),
            overview = "Loaded strictly from $pluginName",
            tagline = pluginName,
            runtime = null,
            status = null,
            seasons = if (normType == "tv") listOf(MovieSeason(1, "Season 1", 1)) else emptyList(),
            imdbId = item.imdbIdHint
        )
        return ExtensionDetailState(
            requestToken = requestToken,
            serverId = serverId,
            pluginName = pluginName,
            details = effectiveDetails,
            episodesByDubAndSeason = emptyMap(),
            episodeDataUrlByKey = emptyMap(),
            dubStatuses = emptyList(),
            recommendations = emptyList(),
            itemUrl = item.url,
            tmdbIdHint = item.tmdbIdHint,
            imdbIdHint = item.imdbIdHint
        )
    }

    /**
     * Resolves playable streams strictly through the originating installed extension (`req.item.serverId`),
     * with zero fallback to other extensions, built-in scrapers, or TMDB lookup.
     */
    suspend fun resolveExtensionPlayback(
        req: ExtensionLaunchRequest,
        season: Int,
        episode: Int,
        dubId: String? = null,
        fallbackTmdbId: Int = 0,
        fallbackImdbId: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val item = req.item
        val cached = loadedDetailCache[req.token]?.takeIf { st ->
            st.sourceRequestUrl.equals(item.url, ignoreCase = true) ||
                st.itemUrl.equals(item.url, ignoreCase = true)
        }
        val ext = ZenkaiPluginManager.findInstalledByServerId(item.serverId)
            ?: return@withContext MovieStreamResult(
                success = false,
                server = item.pluginName,
                title = cached?.details?.title ?: item.title,
                streamUrl = "",
                quality = "Auto",
                error = "${item.pluginName} extension is not installed or enabled."
            )
        val resolvedCached = cached ?: run {
            loadExtensionDetails(req.token)
            loadedDetailCache[req.token]?.takeIf { st ->
                st.sourceRequestUrl.equals(item.url, ignoreCase = true) ||
                    st.itemUrl.equals(item.url, ignoreCase = true)
            }
        }
        val effDataUrl = if (resolvedCached != null) {
            updateCachedEpisodeDataUrl(req.token, dubId, season, episode, req.episodeDataUrl)
        } else {
            req.episodeDataUrl
        }
        val resolvedType = resolvedCached?.resolvedType ?: resolvedCached?.details?.type ?: item.type
        val resolvedTitle = resolvedCached?.details?.title ?: item.title

        when (ext.kind) {
            ExtensionKind.CS3_PLUGIN -> CloudStreamCs3Runtime.resolveFromCandidateUrl(
                plugin = ext,
                candidateUrl = item.url,
                candidateTitle = resolvedTitle,
                type = resolvedType,
                season = season,
                episode = episode,
                audio = dubId,
                dataUrlOverride = effDataUrl,
                preferredApiClassName = resolvedCached?.mainApiClassName,
                onPartialResult = onPartialResult
            )
            ExtensionKind.STREMIO_ADDON -> {
                val stremioDirect = StremioAddonAdapter.resolveStreams(
                    addon = ext,
                    tmdbId = cached?.tmdbIdHint ?: item.tmdbIdHint ?: fallbackTmdbId,
                    type = when (resolvedType) {
                        "tv", "anime", "series" -> "tv"
                        else -> resolvedType
                    },
                    season = season,
                    episode = episode,
                    title = resolvedTitle,
                    imdbId = cached?.imdbIdHint ?: item.imdbIdHint ?: fallbackImdbId,
                    onPartialResult = onPartialResult,
                    preferredVideoId = effDataUrl ?: item.url
                )
                stremioDirect ?: MovieStreamResult(
                    success = false,
                    server = ext.name,
                    title = resolvedTitle,
                    streamUrl = "",
                    quality = "Auto",
                    error = "${ext.name} returned no playable streams for \"$resolvedTitle\"."
                )
            }
            ExtensionKind.JS_MOVIE_PROVIDER -> {
                val jsRes = com.nyyrox.aniverse.data.config.ZenkaiJsEngine.resolveMovieStreams(
                    plugin = ext,
                    tmdbId = cached?.tmdbIdHint ?: item.tmdbIdHint ?: fallbackTmdbId,
                    type = when (resolvedType) {
                        "tv", "anime", "series" -> "tv"
                        else -> resolvedType
                    },
                    season = season,
                    episode = episode,
                    title = resolvedTitle,
                    imdbId = cached?.imdbIdHint ?: item.imdbIdHint ?: fallbackImdbId,
                    onPartialResult = onPartialResult
                )
                jsRes ?: MovieStreamResult(
                    success = false,
                    server = ext.name,
                    title = resolvedTitle,
                    streamUrl = "",
                    quality = "Auto",
                    error = "${ext.name} returned no playable streams for \"$resolvedTitle\"."
                )
            }
            ExtensionKind.JS_NOVEL_PLUGIN, ExtensionKind.JS_MANGA_PLUGIN -> MovieStreamResult(
                success = false,
                server = ext.name,
                title = resolvedTitle,
                streamUrl = "",
                quality = "Auto",
                error = "${ext.name} opens in the dedicated reader instead of the video player."
            )
        }
    }
}
