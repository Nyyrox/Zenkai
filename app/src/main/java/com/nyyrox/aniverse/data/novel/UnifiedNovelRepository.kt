package com.nyyrox.aniverse.data.novel

import com.nyyrox.aniverse.data.config.ZenkaiJsEngine
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

class UnifiedNovelRepository(
    val lnori: LnoriRepository = LnoriRepository(),
    val novelFull: NovelFullRepository = NovelFullRepository(),
    val novelFire: NovelFireRepository = NovelFireRepository(),
    val freeWebNovel: FreeWebNovelRepository = FreeWebNovelRepository(),
    val royalRoad: RoyalRoadRepository = RoyalRoadRepository(),
    val wuxiaWorld: WuxiaWorldRepository = WuxiaWorldRepository(),
    val webNovel: WebNovelRepository = WebNovelRepository(royalRoad)
) : INovelSourceRepository {

    private val repositories = mapOf<NovelSource, INovelSourceRepository>(
        NovelSource.LNORI to lnori,
        NovelSource.NOVEL_FULL to novelFull,
        NovelSource.NOVEL_FIRE to novelFire,
        NovelSource.FREE_WEB_NOVEL to freeWebNovel,
        NovelSource.ROYAL_ROAD to royalRoad,
        NovelSource.WUXIA_WORLD to wuxiaWorld,
        NovelSource.WEB_NOVEL to webNovel
    )

    private val _activeSource = MutableStateFlow(NovelSource.NOVEL_FULL)
    val activeSource: StateFlow<NovelSource> = _activeSource.asStateFlow()

    override val source: NovelSource
        get() = _activeSource.value

    fun setSource(newSource: NovelSource) {
        _activeSource.value = newSource
    }

    fun getRepoForSource(src: NovelSource): INovelSourceRepository {
        return repositories[src] ?: novelFull
    }

    private val currentRepo: INovelSourceRepository
        get() = repositories[_activeSource.value] ?: novelFull

    override suspend fun getHome(page: Int): NovelHomeData = currentRepo.getHome(page)

    override suspend fun getRankings(page: Int): List<NovelItem> = currentRepo.getRankings(page)

    override suspend fun getPopular(page: Int): List<NovelItem> = currentRepo.getPopular(page)

    override suspend fun getLatest(page: Int): List<NovelItem> = currentRepo.getLatest(page)

    override suspend fun getLightNovels(page: Int): List<NovelItem> = currentRepo.getLightNovels(page)

    override suspend fun search(query: String, page: Int): List<NovelItem> = search(query, page, null)

    suspend fun search(query: String, page: Int = 1, source: NovelSource? = null): List<NovelItem> = coroutineScope {
        val candidates = mutableListOf(query.trim())
        if (query.contains("class room", ignoreCase = true)) {
            candidates.add(query.replace("class room", "classroom", ignoreCase = true))
        }
        if (query.contains("alya", ignoreCase = true)) {
            candidates.add("alya")
            candidates.add("roshidere")
        }
        if (query.contains("bunny girl", ignoreCase = true)) {
            candidates.add("bunny girl")
            candidates.add("rascal does not dream")
        }
        val words = query.trim().split("\\s+".toRegex())
        if (words.size > 3) {
            candidates.add(words.take(3).joinToString(" "))
            candidates.add(words.take(2).joinToString(" "))
        }

        val targetRepos = if (source != null) {
            listOfNotNull(repositories[source])
        } else {
            listOf(lnori, novelFull, novelFire, freeWebNovel, royalRoad, wuxiaWorld)
        }
        val deferredList = targetRepos.map { repo ->
            async {
                val resultsForRepo = mutableListOf<NovelItem>()
                for (q in candidates.distinct()) {
                    try {
                        withTimeoutOrNull(5000L) {
                            val res = repo.search(q, page)
                            for (item in res) {
                                if (resultsForRepo.none { it.slug == item.slug }) {
                                    resultsForRepo.add(item)
                                }
                            }
                        }
                    } catch (_: Exception) {}
                    if (resultsForRepo.isNotEmpty()) break
                }
                resultsForRepo
            }
        }

        val allResults = mutableListOf<NovelItem>()
        val seenSlugs = mutableSetOf<String>()
        val seenKeys = mutableSetOf<String>()
        for (repoResults in deferredList.awaitAll()) {
            for (item in repoResults) {
                val normTitle = item.title.lowercase().replace("[^a-z0-9]".toRegex(), "")
                val key = "$normTitle:${item.source}"
                if (item.slug !in seenSlugs && key !in seenKeys) {
                    seenSlugs.add(item.slug)
                    seenKeys.add(key)
                    allResults.add(item)
                }
            }
        }
        allResults
    }

    data class ExtensionNovelSourceMatch(
        val pluginId: String,
        val pluginName: String,
        val iconUrl: String,
        val matchedSlug: String,
        val matchedTitle: String,
        val chapterCount: Int,
        val latestChapter: String?,
        val chapters: List<NovelChapter>
    )

    suspend fun findExtensionNovelSourcesProgressive(
        title: String,
        altTitles: List<String> = emptyList(),
        onMatchFound: (ExtensionNovelSourceMatch) -> Unit,
        onProgress: (checked: Int, total: Int) -> Unit
    ): List<ExtensionNovelSourceMatch> = coroutineScope {
        val exts = ZenkaiPluginManager.getInstalledNovelPlugins().filter { it.enabled }
        if (exts.isEmpty()) {
            onProgress(0, 0)
            return@coroutineScope emptyList()
        }
        val names = (listOf(title) + altTitles).map { it.trim() }.filter { it.length >= 2 }.distinct()
        val checked = java.util.concurrent.atomic.AtomicInteger(0)
        val out = java.util.Collections.synchronizedList(mutableListOf<ExtensionNovelSourceMatch>())
        exts.map { ext ->
            async {
                var match: ExtensionNovelSourceMatch? = null
                for (q in names) {
                    try {
                        val results = withTimeoutOrNull(8_000L) { ZenkaiJsEngine.searchNovels(ext, q, 1) }.orEmpty()
                        if (results.isNotEmpty()) {
                            val best = results.firstOrNull { it.title.equals(q, ignoreCase = true) }
                                ?: results.firstOrNull { it.title.contains(q, ignoreCase = true) }
                                ?: results.first()
                            val loaded = withTimeoutOrNull(10_000L) { ZenkaiJsEngine.fetchNovelDetailAndChapters(ext, best.slug) }
                            val chs = loaded?.second.orEmpty()
                            match = ExtensionNovelSourceMatch(
                                pluginId = ext.id,
                                pluginName = ext.name,
                                iconUrl = ext.iconUrl,
                                matchedSlug = best.slug,
                                matchedTitle = best.title,
                                chapterCount = chs.size,
                                latestChapter = chs.lastOrNull()?.number ?: chs.firstOrNull()?.number,
                                chapters = chs
                            )
                            break
                        }
                    } catch (_: Exception) {}
                }
                if (match != null) {
                    out.add(match)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onMatchFound(match) }
                }
                val cur = checked.incrementAndGet()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onProgress(cur, exts.size) }
            }
        }.awaitAll()
        out.toList()
    }

    override suspend fun getDetail(slug: String): NovelDetail? {
        try {
            val res = currentRepo.getDetail(slug)
            if (res != null) return res
        } catch (_: Exception) {}
        for ((s, repo) in repositories) {
            if (s != _activeSource.value) {
                try {
                    val res = repo.getDetail(slug)
                    if (res != null) return res
                } catch (_: Exception) {}
            }
        }
        try {
            val queryCandidate = slug.trim()
            if (queryCandidate.length >= 2) {
                val searchResults = search(queryCandidate, 1)
                if (searchResults.isNotEmpty()) {
                    val matched = searchResults.first()
                    for ((_, repo) in repositories) {
                        try {
                            val res = repo.getDetail(matched.slug)
                            if (res != null) return res
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    override suspend fun getChapters(slug: String, page: Int): Pair<List<NovelChapter>, Int> {
        ZenkaiJsEngine.parsePrefixedNovelPath(slug)?.let { (pluginId, _) ->
            val plugin = ZenkaiPluginManager.getInstalledNovelPlugins().firstOrNull { it.id == pluginId }
            if (plugin != null) {
                val res = ZenkaiJsEngine.fetchNovelDetailAndChapters(plugin, slug)
                return Pair(res?.second.orEmpty(), 1)
            }
        }
        try {
            val (chs, maxP) = currentRepo.getChapters(slug, page)
            if (chs.isNotEmpty()) return Pair(chs, maxP)
        } catch (_: Exception) {}
        for ((s, repo) in repositories) {
            if (s != _activeSource.value) {
                try {
                    val (chs, maxP) = repo.getChapters(slug, page)
                    if (chs.isNotEmpty()) return Pair(chs, maxP)
                } catch (_: Exception) {}
            }
        }
        return Pair(emptyList(), 1)
    }

    override suspend fun getChapterContent(novelSlug: String, chapterSlug: String): NovelChapterContent? {
        ZenkaiJsEngine.parsePrefixedNovelPath(chapterSlug)?.let { (pluginId, _) ->
            val plugin = ZenkaiPluginManager.getInstalledNovelPlugins().firstOrNull { it.id == pluginId }
            if (plugin != null) {
                return ZenkaiJsEngine.fetchNovelChapterContent(plugin, novelSlug, chapterSlug)
            }
        }
        try {
            val content = currentRepo.getChapterContent(novelSlug, chapterSlug)
            if (content != null) return content
        } catch (_: Exception) {}
        for ((s, repo) in repositories) {
            if (s != _activeSource.value) {
                try {
                    val content = repo.getChapterContent(novelSlug, chapterSlug)
                    if (content != null) return content
                } catch (_: Exception) {}
            }
        }
        return null
    }
}
