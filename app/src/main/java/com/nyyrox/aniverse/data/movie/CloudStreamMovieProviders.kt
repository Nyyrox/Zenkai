package com.nyyrox.aniverse.data.movie

import android.util.Log
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URI
import java.net.URLEncoder

/**
 * Curated CloudStream-based direct IMDb & Regional Indian multi-audio providers:
 * - Top IMDb #1: HDHub4u (Dual Audio / 4K / Movies & Series via Pingora JSON)
 * - Top IMDb #2: MoviesDrive (Dual Audio / 4K / Movies & Series via Typesense JSON)
 * - Regional #1: Bollyflix (Hindi + Dual Audio / Series)
 * - Regional #2: RogMovies + VegaMovies fallback (Bollywood & Hindi Dubbed / Google CDN)
 * - Easy JSON Cascade Fallback: tries fast IMDb JSON endpoints automatically when primary fails.
 */
internal object CloudStreamMovieProviders {

    private const val TAG = "CSMovieProviders"

    suspend fun resolveByServer(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: return@withContext null

        val links = kotlinx.coroutines.withTimeoutOrNull(45000L) {
            when (serverId.lowercase()) {
                "hdhub4u" -> resolveHdHub4u(resolvedImdb, targetType, season, episode, title)
                "moviesdrive" -> resolveMoviesDrive(resolvedImdb, targetType, season, episode, title)
                "bollyflix" -> resolveBollyflix(resolvedImdb, targetType, season, episode, title)
                "rogmovies" -> resolveRogOrVega(resolvedImdb, targetType, season, episode, title)
                else -> emptyList()
            }
        }.orEmpty()

        buildResult(
            serverId = serverId,
            tmdbId = tmdbId,
            targetType = targetType,
            season = season,
            episode = episode,
            title = title ?: "Playing",
            imdbId = resolvedImdb,
            links = links
        )
    }

    /**
     * Easiest pure-HTTP IMDb JSON cascade fallback (HDHub4u Pingora -> MoviesDrive Typesense ->
     * Bollyflix -> RogMovies). Used automatically when MovieBox misses or rejects a mismatch.
     */
    suspend fun resolveEasyFallback(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: return@withContext null

        val tier1 = coroutineScope {
            listOf(
                async {
                    "hdhub4u" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveHdHub4u(resolvedImdb, targetType, season, episode, title)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                },
                async {
                    "moviesdrive" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveMoviesDrive(resolvedImdb, targetType, season, episode, title)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                }
            ).awaitAll()
        }
        for ((srvId, links) in tier1) {
            val res = buildResult(srvId, tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links)
            if (res != null && res.success && res.streams.isNotEmpty()) return@withContext res
        }

        val tier2 = coroutineScope {
            listOf(
                async {
                    "bollyflix" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(15000L) {
                            resolveBollyflix(resolvedImdb, targetType, season, episode, title)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                },
                async {
                    "rogmovies" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(15000L) {
                            resolveRogOrVega(resolvedImdb, targetType, season, episode, title)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                }
            ).awaitAll()
        }
        for ((srvId, links) in tier2) {
            val res = buildResult(srvId, tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links)
            if (res != null && res.success && res.streams.isNotEmpty()) return@withContext res
        }
        null
    }

    data class AnimeTmdbImdbTarget(
        val tmdbId: Int,
        val tmdbType: String,
        val season: Int,
        val episode: Int,
        val imdbId: String?
    )

    /**
     * Resolves an AniList anime episode to TMDB + exact IMDb ID using AniBridge first,
     * falling back to TmdbRepository search + external_ids.
     */
    suspend fun resolveAnimeTmdbImdb(
        anilistId: Int,
        episode: Int,
        title: String,
        year: Int? = null,
        format: String? = null
    ): AnimeTmdbImdbTarget? = withContext(Dispatchers.IO) {
        if (anilistId <= 0) return@withContext null
        val bridge = runCatching {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolve(anilistId)
        }.getOrNull()
        val epMap = runCatching {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolveAniListEpisode(anilistId, episode)
        }.getOrNull()

        var tmdbId = epMap?.tmdbId?.takeIf { it > 0 } ?: bridge?.tmdbId ?: 0
        var tmdbType = epMap?.tmdbType ?: bridge?.tmdbType
        var season = epMap?.tmdbSeason ?: bridge?.defaultSeason ?: 1
        var tmdbEpisode = epMap?.tmdbEpisode ?: episode

        if (tmdbId <= 0 || tmdbType.isNullOrBlank()) {
            val searched = runCatching {
                TmdbRepository.resolveTmdbId(anilistId, title, year, format)
            }.getOrNull()
            if (searched != null && searched.id > 0) {
                tmdbId = searched.id
                tmdbType = searched.type
                if (searched.type == "movie") {
                    season = 1
                    tmdbEpisode = 1
                }
            }
        }

        val resolvedType = if (tmdbType.equals("movie", ignoreCase = true) || format.equals("MOVIE", ignoreCase = true)) "movie" else "tv"
        val resolvedImdb = bridge?.imdbId?.takeIf { it.startsWith("tt") }
            ?: if (tmdbId > 0) resolveImdbId(tmdbId, resolvedType) else null
        if (tmdbId <= 0 && resolvedImdb == null) return@withContext null

        AnimeTmdbImdbTarget(
            tmdbId = tmdbId,
            tmdbType = resolvedType,
            season = season.coerceAtLeast(1),
            episode = tmdbEpisode.coerceAtLeast(1),
            imdbId = resolvedImdb
        )
    }

    private suspend fun resolveImdbId(tmdbId: Int, type: String): String? {
        if (tmdbId <= 0) return null
        return runCatching {
            val raw = TmdbRepository.executeTmdbGet("/$type/$tmdbId/external_ids")
                ?: return@runCatching null
            JSONObject(raw).optString("imdb_id").takeIf { it.startsWith("tt") }
        }.getOrNull()
    }

    private fun normalizeTitleForMatch(raw: String): String {
        return raw
            .replace(Regex("""(?i)^\s*download\s+"""), "")
            .replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
            .lowercase()
            .replace("&", " and ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }

    private fun cleanSearchTitle(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank()) return ""
        return t
            .replace(Regex("""(?i)\s*\(\d{4}\)\s*$"""), "")
            .replace(Regex("""(?i)\s*(?:final\s+season|season\s+\d+|part\s+\d+|cour\s+\d+)\s*$"""), "")
            .replace(Regex("""\s*[-–:]\s*arise\s+from\s+the\s+shadow\s*-?$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun titlesLooselyMatch(candidateTitle: String, queryTitle: String?): Boolean {
        val qNorm = normalizeTitleForMatch(queryTitle.orEmpty())
        if (qNorm.length < 2) return false
        val cNorm = normalizeTitleForMatch(candidateTitle)
        if (cNorm.isBlank()) return false
        if (cNorm == qNorm || cNorm.startsWith("$qNorm ") || qNorm.startsWith("$cNorm ")) return true
        val qTokens = qNorm.split(" ").filter { it.length > 1 }.toSet()
        val cTokens = cNorm.split(" ").filter { it.length > 1 }.toSet()
        // Prevent single-word queries (e.g. "Farzi") from falsely matching unrelated titles ("Ek Farzi Love Story")
        if (qTokens.size == 1 && cTokens.size > 1) return false
        if (qTokens.isEmpty() || cTokens.isEmpty()) return cNorm.contains(qNorm)
        val overlap = qTokens.intersect(cTokens).size.toFloat() / qTokens.size.toFloat()
        return overlap >= 0.75f
    }

    // ── 1. HDHub4u (Pingora Typesense JSON -> HubDrive / HubCloud / HDStream4u) ──

    private suspend fun resolveHdHub4u(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl")
        val targetSeasonRegex = Regex("""(?i)(?:Season\s*0*|S0*|-season-0*)$season\b""")
        val cleanTitle = cleanSearchTitle(title)
        val cleanTitleToken = cleanTitle.takeIf { it.length >= 3 }

        suspend fun searchPingora(query: String, requireTitleMatch: Boolean): List<String> {
            val queryBy = if (requireTitleMatch) "post_title" else "post_title%2Ccategory%2Cstars%2Cdirector%2Cimdb_id"
            val searchUrl =
                "https://search.pingora.fyi/collections/post/documents/search?q=${
                    URLEncoder.encode(query, "UTF-8")
                }&query_by=$queryBy&query_by_weights=4%2C2%2C2%2C2%2C4&sort_by=sort_by_date%3Adesc&limit=30&highlight_fields=none&use_cache=true&page=1"
            val jsonStr = CloudStreamLinkExtractor.httpGet(
                url = searchUrl,
                referer = "$base/",
                origin = base,
                extraHeaders = mapOf("Accept" to "application/json")
            ) ?: return emptyList()
            val hits = runCatching { JSONObject(jsonStr).optJSONArray("hits") }.getOrNull() ?: return emptyList()

            val seasonMatchedPermalinks = mutableListOf<Pair<Int, String>>()
            val otherPermalinks = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                val postTitle = docObj.optString("post_title").orEmpty()
                val hitImdb = docObj.optString("imdb_id").trim()
                if (!requireTitleMatch) {
                    if (hitImdb.isNotBlank() && !hitImdb.equals(imdbId, ignoreCase = true)) continue
                } else {
                    if (hitImdb.isNotBlank() && !hitImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                    if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                }
                val rawPerm = docObj.optString("permalink").orEmpty()
                if (rawPerm.isBlank()) continue
                val path = runCatching { URI(rawPerm).rawPath.trimStart('/') }.getOrDefault(rawPerm.trimStart('/'))
                val rewritten = "$base/$path"
                val titleScore = if (cleanTitleToken != null && postTitle.contains(cleanTitleToken, ignoreCase = true)) 1 else 0
                if (type == "tv" && (targetSeasonRegex.containsMatchIn(postTitle) || targetSeasonRegex.containsMatchIn(rawPerm))) {
                    if (seasonMatchedPermalinks.none { it.second == rewritten }) seasonMatchedPermalinks += titleScore to rewritten
                } else {
                    if (otherPermalinks.none { it.second == rewritten }) otherPermalinks += titleScore to rewritten
                }
            }
            return (if (type == "tv" && seasonMatchedPermalinks.isNotEmpty()) {
                seasonMatchedPermalinks
            } else {
                seasonMatchedPermalinks + otherPermalinks
            }).sortedByDescending { it.first }.map { it.second }
        }

        val epRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*0*$episode\b""")
        val anyEpRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*\d+\b""")

        suspend fun collectCandidateLinks(permalinks: List<String>, requireTitleCheck: Boolean): List<String> {
            val candidateHrefs = mutableListOf<String>()
            for (postUrl in permalinks.take(4)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1.page-title, h2.kno-ecr-pt")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue

                if (type == "movie") {
                    doc.select(
                        "main.page-body a[href], .kp-header a[href], .kp-hc a[href], " +
                            "section.left-wrapper a[href], div.mod a[data-wpel-link=external][href], " +
                            ".entry-content a[href]"
                    )
                        .map { it.attr("abs:href") }
                        .filter { isSupportedHost(it) }
                        .forEach { if (it !in candidateHrefs) candidateHrefs += it }
                } else {
                    if (!targetSeasonRegex.containsMatchIn(pageTitle)) continue

                    val nodes = doc.select("h3, h4, h5, p").filter { epRegex.containsMatchIn(it.text()) }
                    for (node in nodes.take(4)) {
                        node.select("a[href]").map { it.attr("abs:href") }.filter { isSupportedHost(it) }
                            .forEach { if (it !in candidateHrefs) candidateHrefs += it }
                        var sib = node.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 8) {
                            val txt = sib.text()
                            if (sib.tagName() == "hr" || (anyEpRegex.containsMatchIn(txt) && !epRegex.containsMatchIn(txt))) break
                            sib.select("a[href]").map { it.attr("abs:href") }.filter { isSupportedHost(it) }
                                .forEach { if (it !in candidateHrefs) candidateHrefs += it }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                if (candidateHrefs.size >= 10) break
            }
            return candidateHrefs
        }

        val imdbPermalinks = searchPingora(imdbId, requireTitleMatch = false)
        var candidateHrefs = if (imdbPermalinks.isNotEmpty()) {
            collectCandidateLinks(imdbPermalinks, requireTitleCheck = false)
        } else {
            emptyList()
        }

        if (candidateHrefs.isEmpty() && cleanTitle.length >= 2) {
            val titlePermalinks = searchPingora(cleanTitle, requireTitleMatch = true)
            if (titlePermalinks.isNotEmpty()) {
                candidateHrefs = collectCandidateLinks(titlePermalinks, requireTitleCheck = true)
            }
        }

        val prioritized = candidateHrefs.distinct().sortedBy { href ->
            val l = href.lowercase()
            when {
                l.contains("hdstream4u.") || l.contains("vidhide") -> 0
                l.contains("hubcdn.") -> 1
                l.contains("hubdrive.") || l.contains("hubcloud.") -> 2
                l.contains("hblinks.") -> 3
                else -> 4
            }
        }

        prioritized.take(10).map { link ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(20000L) {
                    CloudStreamLinkExtractor.extractAny("HDHub4u", link, base)
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    // ── 2. MoviesDrive (Typesense JSON -> mdrive -> HubCloud / GDFlix) ─────────

    private suspend fun resolveMoviesDrive(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("moviesdrive", "https://new5.moviesdrive.cyou")
        val cleanTitle = cleanSearchTitle(title)
        val titleClean = title?.trim().orEmpty()

        suspend fun searchMoviesDrive(query: String, requireTitleMatch: Boolean): List<String> {
            val searchRaw = CloudStreamLinkExtractor.httpGet(
                "$base/search.php?q=${URLEncoder.encode(query, "UTF-8")}&per_page=20",
                referer = "$base/"
            ) ?: return emptyList()
            val hits = runCatching { JSONObject(searchRaw).optJSONArray("hits") }.getOrNull()
                ?: return emptyList()
            val normClean = normalizeTitleForMatch(cleanTitle)
            val scoredPosts = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                val docImdb = docObj.optString("imdb_id").trim()
                val postTitle = docObj.optString("post_title")
                if (!requireTitleMatch) {
                    if (!docImdb.equals(imdbId, ignoreCase = true)) continue
                } else {
                    if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                    if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                }
                val perm = docObj.optString("permalink")
                if (perm.isBlank()) continue
                val full = if (perm.startsWith("http")) perm else "$base/${perm.trimStart('/')}"
                var score = 0
                val pNorm = normalizeTitleForMatch(postTitle)
                if (normClean.isNotBlank() && (pNorm == normClean || pNorm.startsWith("$normClean "))) score += 25
                if (titleClean.isNotBlank() && postTitle.contains(titleClean, ignoreCase = true)) score += 10
                if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, ignoreCase = true)) score += 8
                if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                if (scoredPosts.none { it.second == full }) scoredPosts += score to full
            }
            return scoredPosts.sortedByDescending { it.first }.map { it.second }
        }

        val sizeHints = mutableMapOf<String, Pair<Long, String>>()

        suspend fun collectMdriveHosts(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val mdriveHostLinks = mutableListOf<String>()
            for (postUrl in posts.take(3)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue

                if (type == "movie") {
                    val pages = doc.select("h5 > a[href]").map { it.attr("abs:href") }.distinct().take(4)
                    val resolvedPages = pages.map { pUrl ->
                        async { extractMdriveHostLinks(pUrl, postUrl) }
                    }.awaitAll().flatten()
                    mdriveHostLinks += resolvedPages
                } else {
                    val sPad = season.toString().padStart(2, '0')
                    val ePad = episode.toString().padStart(2, '0')
                    val sRegex = Regex("""(?i)(?:Season\s*0*$season|S$sPad)\b""")
                    val eRegex = Regex("""(?i)\b(?:Ep|Episode)?\s*(?:0*$episode|$ePad)\b|\bEP?0*$episode\b""")
                    val anyEpRegex = Regex("""(?i)\bEp(?:isode)?\s*\d+\b""")
                    // Prefer Single Episode links over full-season Zip packs
                    val candidates = doc.select("h5").filter { sRegex.containsMatchIn(it.text()) }
                        .mapNotNull { entry ->
                            var anchor = entry.nextElementSibling()?.selectFirst("a[href]")
                            if (anchor == null) anchor = entry.selectFirst("a[href]")
                            val href = anchor?.attr("abs:href")?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                            val aText = (anchor?.text().orEmpty() + " " + entry.text()).lowercase()
                            val isZipOnly = aText.contains("zip") && !aText.contains("single") && !aText.contains("episode")
                            val epHintSize = CloudStreamLinkExtractor.parseSizeInfo(entry.text())
                            Triple(isZipOnly, href, epHintSize)
                        }
                        .filterNot { it.first }
                        .take(4)

                    val resolved = candidates.map { (_, rawSeasonUrl, epHintSize) ->
                        async {
                            var seasonPageUrl = rawSeasonUrl
                            if (seasonPageUrl.contains("hubcloud.ist", ignoreCase = true)) {
                                val latestHc = CloudStreamLinkExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
                                seasonPageUrl = seasonPageUrl.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                            }
                            val sHtml = CloudStreamLinkExtractor.httpGet(seasonPageUrl, referer = postUrl) ?: return@async emptyList()
                            val sDoc = Jsoup.parse(sHtml, seasonPageUrl)
                            val epHeaders = sDoc.select("h5, h4, span").filter { eRegex.containsMatchIn(it.text()) }
                            val found = mutableListOf<String>()
                            for (epHeader in epHeaders) {
                                val epSz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: epHintSize
                                var sib = epHeader.nextElementSibling()
                                var count = 0
                                while (sib != null && count < 6) {
                                    val sibText = sib.text()
                                    if (anyEpRegex.containsMatchIn(sibText) || Regex("""(?i)\bSeason\s*\d+\b""").containsMatchIn(sibText)) {
                                        break
                                    }
                                    sib.select("a[href]")
                                        .map { it.attr("abs:href") }
                                        .filter { isSupportedHost(it) }
                                        .forEach { linkUrl ->
                                            if (epSz != null) sizeHints[linkUrl] = epSz
                                            if (linkUrl !in found) found += linkUrl
                                        }
                                    sib = sib.nextElementSibling()
                                    count++
                                }
                            }
                            found
                        }
                    }.awaitAll().flatten()
                    resolved.forEach { if (it !in mdriveHostLinks) mdriveHostLinks += it }
                }
                if (mdriveHostLinks.size >= 8) break
            }
            return mdriveHostLinks
        }

        val matchedPosts = searchMoviesDrive(imdbId, requireTitleMatch = false)
        var mdriveHostLinks = if (matchedPosts.isNotEmpty()) {
            collectMdriveHosts(matchedPosts, requireTitleCheck = false)
        } else {
            emptyList()
        }
        if (mdriveHostLinks.isEmpty() && cleanTitle.length >= 2) {
            val titlePosts = searchMoviesDrive(cleanTitle, requireTitleMatch = true)
            if (titlePosts.isNotEmpty()) {
                mdriveHostLinks = collectMdriveHosts(titlePosts, requireTitleCheck = true)
            }
        }

        mdriveHostLinks.distinct().take(8).map { link ->
            async {
                val hint = sizeHints[link]
                kotlinx.coroutines.withTimeoutOrNull(20000L) {
                    CloudStreamLinkExtractor.extractAny("MoviesDrive", link, base).map { v ->
                        if (hint != null && v.sizeLabel.isNullOrBlank()) v.copy(sizeBytes = v.sizeBytes ?: hint.first, sizeLabel = hint.second) else v
                    }
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    private suspend fun extractMdriveHostLinks(pageUrl: String, referer: String): List<String> {
        val html = CloudStreamLinkExtractor.httpGet(pageUrl, referer = referer) ?: return emptyList()
        return Jsoup.parse(html, pageUrl).select("a[href]")
            .map { it.attr("abs:href") }
            .filter { href ->
                val l = href.lowercase()
                l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gdlink.")
            }
            .distinct()
    }

    // ── 3. Bollyflix (Hindi + Dual Audio / Series) ────────────────────────────

    private suspend fun resolveBollyflix(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("bollyflix", "https://new1.bollyflix.tours")
        val cleanTitle = cleanSearchTitle(title)
        val resRegex = if (type == "movie") {
            Regex("""(?i).*(480p|720p|1080p|2160p|4k).*""")
        } else {
            Regex("""(?i).*(?:Season\s*0*$season|S0*$season)\b.*(480p|720p|1080p|2160p|4k).*""")
        }
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*0*$episode\b""")

        suspend fun searchBollyflixPosts(query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            suspend fun parseSearchHtml(url: String): List<String> {
                val searchHtml = kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    CloudStreamLinkExtractor.httpGet(url, referer = "$base/")
                } ?: return emptyList()
                val searchDoc = Jsoup.parse(searchHtml, base)
                return searchDoc.select("div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]")
                    .filter { el ->
                        if (!requireTitleMatch) true
                        else {
                            val combinedTitle = listOf(el.text(), el.attr("title"), el.closest("article")?.text().orEmpty())
                                .firstOrNull { it.isNotBlank() }.orEmpty()
                            titlesLooselyMatch(combinedTitle, cleanTitle)
                        }
                    }
                    .map { it.attr("abs:href") }
                    .filter { it.startsWith("http") && !it.contains("/page/") && !it.contains("/category/") }
                    .distinct()
            }

            var candidates = parseSearchHtml("$base/?s=$enc")
            if (candidates.isEmpty()) {
                candidates = parseSearchHtml("$base/search/$enc/")
            }
            if (candidates.isEmpty()) {
                val wpRaw = kotlinx.coroutines.withTimeoutOrNull(9000L) {
                    CloudStreamLinkExtractor.httpGet("$base/wp-json/wp/v2/posts?search=$enc&per_page=8&_fields=link,title", referer = "$base/")
                }
                if (!wpRaw.isNullOrBlank() && wpRaw.trimStart().startsWith("[")) {
                    val arr = runCatching { org.json.JSONArray(wpRaw) }.getOrNull()
                    if (arr != null) {
                        val list = mutableListOf<String>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val link = obj.optString("link")
                            val renderedTitle = obj.optJSONObject("title")?.optString("rendered").orEmpty()
                            if (link.startsWith("http") && (!requireTitleMatch || titlesLooselyMatch(renderedTitle, cleanTitle))) {
                                list += link
                            }
                        }
                        candidates = list.distinct()
                    }
                }
            }
            return candidates
                .sortedByDescending { u ->
                    var s = 0
                    if (u.contains("dual", true) || u.contains("hindi", true)) s += 2
                    if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(u)) s += 3
                    s
                }
                .take(3)
        }

        suspend fun decodeSidexfee(href: String): String {
            if (!href.contains("fastdlserver", true) && href.contains("?id=")) {
                val token = href.substringAfter("id=")
                val sidex = CloudStreamLinkExtractor.httpGet("https://web.sidexfee.com/?id=$token")
                val encoded = sidex?.substringAfter("\"link\":\"", "")?.substringBefore("\"", "")
                if (!encoded.isNullOrBlank()) {
                    val decoded = CloudStreamLinkExtractor.b64Decode(encoded)
                    if (decoded.startsWith("http")) return decoded
                }
            }
            return href
        }

        val sizeHints = mutableMapOf<String, Pair<Long, String>>()

        suspend fun collectBollyflixLinks(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val streamLinks = mutableListOf<String>()
            for (postUrl in posts) {
                val postHtml = kotlinx.coroutines.withTimeoutOrNull(18000L) {
                    CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
                } ?: continue
                val postDoc = Jsoup.parse(postHtml, postUrl)
                val pageTitle = postDoc.selectFirst("h1")?.text().orEmpty() + " " + postDoc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue

                val tags = "div.thecontent h5, div.thecontent h4, div.thecontent h3, div.post-single-content h5, div.post-single-content h4, div.post-single-content h3, div.entry-content h5, div.entry-content h4, div.entry-content h3, article h5, article h4"
                val entries = postDoc.select(tags).filter { el ->
                    val t = el.text()
                    resRegex.containsMatchIn(t) && !t.contains("Download", ignoreCase = true) && !t.contains("Trailer", ignoreCase = true)
                }.take(6)

                var candidateHrefs: List<Pair<String, Pair<Long, String>?>> = if (entries.isNotEmpty()) {
                    entries.map { entry ->
                        async {
                            val entrySize = CloudStreamLinkExtractor.parseSizeInfo(entry.text())
                            kotlinx.coroutines.withTimeoutOrNull(15000L) {
                                var href = entry.selectFirst("a[href]")?.attr("abs:href")
                                if (href.isNullOrBlank()) {
                                    var sib = entry.nextElementSibling()
                                    var steps = 0
                                    while (sib != null && steps < 3) {
                                        if (sib.tagName().matches(Regex("h[2-5]"))) break
                                        val candidate = sib.selectFirst("a[href]")?.attr("abs:href")
                                        if (!candidate.isNullOrBlank() && candidate.startsWith("http")) {
                                            href = candidate
                                            break
                                        }
                                        sib = sib.nextElementSibling()
                                        steps++
                                    }
                                }
                                val targetHref = href ?: return@withTimeoutOrNull null
                                decodeSidexfee(targetHref) to entrySize
                            }
                        }
                    }.awaitAll().filterNotNull()
                } else {
                    // CSX fallback: a.maxbutton-download-links, a.dl, a.btnn
                    postDoc.select("a.maxbutton-download-links, a.dl, a.btnn")
                        .filter { el -> !el.text().contains("Zip", ignoreCase = true) }
                        .take(5)
                        .map { el ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(15000L) {
                                    val raw = el.attr("abs:href")
                                    val sz = CloudStreamLinkExtractor.parseSizeInfo(el.text())
                                    if (raw.startsWith("http")) decodeSidexfee(raw) to sz else null
                                }
                            }
                        }.awaitAll().filterNotNull()
                }

                if (type == "movie") {
                    candidateHrefs.forEach { (u, sz) ->
                        if (sz != null) sizeHints[u] = sz
                        if (u !in streamLinks) streamLinks += u
                    }
                } else {
                    val resolvedEps = candidateHrefs.map { (seasonUrl, sz) ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(15000L) {
                                val epHtml = CloudStreamLinkExtractor.httpGet(seasonUrl, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                val epDoc = Jsoup.parse(epHtml, seasonUrl)
                                val epByText = epDoc.select("article h3 a[href], div.entry-content a[href], h3 a[href], h4 a[href], p a[href], a[href]")
                                    .filter { !it.text().contains("Zip", ignoreCase = true) && epRegex.containsMatchIn(it.text()) }
                                    .map { it.attr("abs:href") }
                                // CSX index-based fallback when Bollyflix episode links don't include literal text
                                val epList = if (epByText.isEmpty() && episode >= 1) {
                                    listOfNotNull(
                                        epDoc.select("h3 > a[href], article h3 a[href]")
                                            .filter { !it.text().contains("Zip", ignoreCase = true) }
                                            .getOrNull(episode - 1)
                                            ?.attr("abs:href")
                                    )
                                } else epByText
                                epList.filter { it.startsWith("http") }.map { it to sz }
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                    resolvedEps.forEach { (u, sz) ->
                        if (sz != null) sizeHints[u] = sz
                        if (u !in streamLinks) streamLinks += u
                    }
                }
                if (streamLinks.isNotEmpty()) break
            }
            return streamLinks
        }

        var streamLinks = collectBollyflixLinks(searchBollyflixPosts(imdbId, requireTitleMatch = false), requireTitleCheck = false)
        if (streamLinks.isEmpty() && cleanTitle.length >= 2) {
            streamLinks = collectBollyflixLinks(searchBollyflixPosts(cleanTitle, requireTitleMatch = true), requireTitleCheck = true)
        }

        streamLinks.distinct().take(6).map { link ->
            async {
                val hint = sizeHints[link]
                kotlinx.coroutines.withTimeoutOrNull(24000L) {
                    CloudStreamLinkExtractor.extractAny("Bollyflix", link, base).map { v ->
                        if (hint != null && v.sizeLabel.isNullOrBlank()) v.copy(sizeBytes = v.sizeBytes ?: hint.first, sizeLabel = hint.second) else v
                    }
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    // ── 4. RogMovies + VegaMovies (Bollywood / Regional Hindi / Google CDN) ──

    private suspend fun resolveRogOrVega(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val rogBase = CloudStreamLinkExtractor.getDynamicBaseUrl("rogmovies", "https://rogmovies.beauty")
        val vegaFallback = "https://1vegamovies.shop"
        val vegaBase = CloudStreamLinkExtractor.getDynamicBaseUrl("vegamovies", vegaFallback)
        val titleClean = title?.trim().orEmpty()
        val cleanTitle = cleanSearchTitle(title)

        suspend fun searchDomain(api: String, query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val normClean = normalizeTitleForMatch(cleanTitle)
            val raw = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                CloudStreamLinkExtractor.httpGet("$api/search.php?q=$enc&per_page=20&page=1", referer = "$api/")
            }
            val hits = raw?.let { runCatching { JSONObject(it).optJSONArray("hits") }.getOrNull() }
            if (hits != null && hits.length() > 0) {
                val scored = mutableListOf<Pair<Int, String>>()
                for (i in 0 until hits.length()) {
                    val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                    val docImdb = docObj.optString("imdb_id").trim()
                    val postTitle = docObj.optString("post_title")
                    if (!requireTitleMatch) {
                        if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true)) continue
                    } else {
                        if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                        if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                    }
                    val perm = docObj.optString("permalink").orEmpty()
                    if (perm.isBlank()) continue
                    val full = if (perm.startsWith("http")) perm else "$api/${perm.trimStart('/')}"
                    var score = 0
                    val pNorm = normalizeTitleForMatch(postTitle)
                    if (normClean.isNotBlank() && (pNorm == normClean || pNorm.startsWith("$normClean "))) score += 25
                    if (titleClean.isNotBlank() && postTitle.contains(titleClean, ignoreCase = true)) score += 10
                    if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, ignoreCase = true)) score += 8
                    if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                    if (scored.none { it.second == full }) scored += score to full
                }
                if (scored.isNotEmpty()) return scored.sortedByDescending { it.first }.map { it.second }.take(3)
            }
            // Fallback to WordPress ?s= HTML search when Typesense returns empty
            val html = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                CloudStreamLinkExtractor.httpGet("$api/?s=$enc", referer = "$api/")
            } ?: return emptyList()
            return Jsoup.parse(html, api).select("article h2 a[href], article h3 a[href], article > a[href]")
                .filter { el ->
                    val t = (el.text() + " " + el.attr("title")).trim()
                    !requireTitleMatch || titlesLooselyMatch(t, cleanTitle)
                }
                .map { it.attr("abs:href") }
                .filter { it.startsWith("http") }
                .distinct()
                .take(3)
        }

        val domains = listOf(rogBase, vegaBase, vegaFallback).distinct()
        val rogSizeHints = mutableMapOf<String, Pair<Long, String>>()

        suspend fun resolveAcrossDomains(query: String, requireTitleMatch: Boolean): Pair<String, List<String>> {
            val domainResults = domains.map { d -> async { d to searchDomain(d, query, requireTitleMatch) } }.awaitAll()
                .filter { it.second.isNotEmpty() }
            if (domainResults.isEmpty()) return rogBase to emptyList()

            var activeBase = rogBase
            val resolvedTargets = mutableListOf<String>()
            for ((domainBase, postUrls) in domainResults) {
                for (postUrl in postUrls) {
                    val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$domainBase/") ?: continue
                    val doc = Jsoup.parse(html, postUrl)
                    val postImdb = doc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                        ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
                    val pageTitle = doc.selectFirst("h1, h3")?.text().orEmpty() + " " + doc.title()
                    if (!requireTitleMatch) {
                        if (postImdb.isNotBlank() && !postImdb.equals(imdbId, ignoreCase = true)) continue
                        if (postImdb.isBlank() && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                    } else {
                        val imdbMatches = postImdb.equals(imdbId, ignoreCase = true)
                        if (postImdb.isNotBlank() && !imdbMatches && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                        if (postImdb.isBlank() && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                    }

                    activeBase = domainBase
                    if (type == "movie") {
                        doc.select("button.dwd-button").take(4).forEach { btn ->
                            val link = btn.parent()?.attr("abs:href").orEmpty()
                            if (link.startsWith("http") && link !in resolvedTargets) {
                                resolvedTargets += link
                            }
                        }
                        if (resolvedTargets.isEmpty()) {
                            doc.select("a[href*='nexdrive.'], a[href*='vcloud.'], a[href*='hubcloud.'], a[href*='gdflix.']").take(4).forEach { a ->
                                val link = a.attr("abs:href")
                                if (link.startsWith("http") && link !in resolvedTargets) resolvedTargets += link
                            }
                        }
                    } else {
                        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
                        val epRegex = Regex("""(?i)(?:\bEpisodes?|\bEp|\bE)\s*:?\s*-?\s*0*$episode\b""")
                        val headers = doc.select("h5, h4, h3").filter { sRegex.containsMatchIn(it.text()) }
                        val epPageTasks = headers.take(5).flatMap { h ->
                            val headerSizeHint = CloudStreamLinkExtractor.parseSizeInfo(h.text())
                            val btnAnchors = mutableListOf<Element>()
                            btnAnchors += h.select("a[href]")
                            var sib = h.nextElementSibling()
                            var steps = 0
                            while (sib != null && steps < 2) {
                                if (sib.tagName().matches(Regex("h[2-5]"))) break
                                btnAnchors += sib.select("a[href]")
                                sib = sib.nextElementSibling()
                                steps++
                            }
                            btnAnchors
                                .filter { el ->
                                    val txt = el.text().lowercase()
                                    val href = el.attr("abs:href").lowercase()
                                    href.startsWith("http") &&
                                        !txt.contains("zip") &&
                                        !txt.contains("batch") &&
                                        !href.contains("gdtot")
                                }
                                .sortedBy { el ->
                                    val txt = el.text().lowercase()
                                    when {
                                        txt.contains("v-cloud") || txt.contains("vcloud") || txt.contains("hubcloud") -> 0
                                        txt.contains("no login") || txt.contains("single") || txt.contains("episode") -> 1
                                        txt.contains("g-direct") || txt.contains("direct") -> 2
                                        else -> 3
                                    }
                                }
                                .distinctBy { it.attr("abs:href") }
                                .take(2)
                                .map { el -> el.attr("abs:href") to headerSizeHint }
                        }

                        val fetched = epPageTasks.map { (epPageUrl, headerSz) ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(12000L) {
                                    if (isSupportedHost(epPageUrl) && !epPageUrl.contains("nexdrive.", true)) {
                                        return@withTimeoutOrNull listOf(epPageUrl to headerSz)
                                    }
                                    val epHtml = CloudStreamLinkExtractor.httpGet(epPageUrl, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                    val epDoc = Jsoup.parse(epHtml, epPageUrl)
                                    val epHeaders = epDoc.select("h5, h4, h3, h2, p").filter { epRegex.containsMatchIn(it.text()) }
                                    val pageFound = mutableListOf<Pair<String, Pair<Long, String>?>>()
                                    for (epHeader in epHeaders) {
                                        val sz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: headerSz
                                        epHeader.select("a[href]").map { it.attr("abs:href") }
                                            .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                            .forEach { link -> pageFound += link to sz }
                                        var sib = epHeader.nextElementSibling()
                                        var steps = 0
                                        while (sib != null && steps < 3) {
                                            if (sib.tagName().matches(Regex("h[2-5]"))) break
                                            sib.select("a[href]").map { it.attr("abs:href") }
                                                .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                                .forEach { link -> pageFound += link to sz }
                                            sib = sib.nextElementSibling()
                                            steps++
                                        }
                                    }
                                    if (pageFound.isEmpty() && episode >= 1) {
                                        val idxLink = epDoc.select("p > a[href*='vcloud'], p > a[href*='hubcloud'], p > a[href*='fastdl'], h3 > a[href], h4 > a[href]")
                                            .filter { !it.text().contains("Zip", ignoreCase = true) && !it.attr("abs:href").contains("gdtot", true) }
                                            .getOrNull(episode - 1)
                                            ?.attr("abs:href")
                                        if (!idxLink.isNullOrBlank() && idxLink.startsWith("http")) {
                                            pageFound += idxLink to headerSz
                                        }
                                    }
                                    pageFound
                                }.orEmpty()
                            }
                        }.awaitAll().flatten()

                        fetched.forEach { (link, sz) ->
                            if (sz != null && !rogSizeHints.containsKey(link)) rogSizeHints[link] = sz
                            if (link !in resolvedTargets) resolvedTargets += link
                        }
                    }
                    if (resolvedTargets.isNotEmpty()) break
                }
                if (resolvedTargets.isNotEmpty()) break
            }
            return activeBase to resolvedTargets
        }

        var (activeBase, resolvedTargets) = resolveAcrossDomains(imdbId, requireTitleMatch = false)
        if (resolvedTargets.isEmpty() && cleanTitle.length >= 2) {
            val fallbackRes = resolveAcrossDomains(cleanTitle, requireTitleMatch = true)
            activeBase = fallbackRes.first
            resolvedTargets = fallbackRes.second
        }

        resolvedTargets.distinct().take(6).map { link ->
            async {
                val hint = rogSizeHints[link]
                kotlinx.coroutines.withTimeoutOrNull(20000L) {
                    CloudStreamLinkExtractor.extractAny("RogMovies", link, activeBase).map { v ->
                        if (hint != null && v.sizeLabel.isNullOrBlank()) v.copy(sizeBytes = v.sizeBytes ?: hint.first, sizeLabel = hint.second) else v
                    }
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    // ── Helper: build MovieStreamResult + attach OpenSubtitles ────────────────

    private suspend fun buildResult(
        serverId: String,
        tmdbId: Int,
        targetType: String,
        season: Int,
        episode: Int,
        title: String,
        imdbId: String,
        links: List<ExtractedVideoLink>
    ): MovieStreamResult? = coroutineScope {
        val valid = links.filter { it.url.startsWith("http") }.distinctBy { it.url }
        if (valid.isEmpty()) return@coroutineScope null

        val preSorted = valid.sortedWith(
            compareByDescending<ExtractedVideoLink> { it.resolutionNum }
                .thenBy { hostPriority(it) }
        )
        val playable = CloudStreamLinkExtractor.filterPlayable(preSorted)
        if (playable.isEmpty()) return@coroutineScope null

        val sorted = playable.sortedWith(
            compareByDescending<ExtractedVideoLink> { it.resolutionNum }
                .thenBy { if (it.format == "hls") 0 else if (it.isSeekable) 1 else 2 }
                .thenBy { hostPriority(it) }
                .thenBy { it.responseMs }
        )

        val subsDeferred = async {
            runCatching {
                SubtitleRepository.fetchOpenSubtitlesByTmdb(
                    tmdbId = tmdbId,
                    type = targetType,
                    title = title,
                    season = season,
                    episode = episode,
                    imdbId = imdbId
                ).mapIndexed { idx, tr ->
                    MovieSubtitle(
                        id = tr.id.ifBlank { "os_$idx" },
                        label = tr.label,
                        language = tr.language,
                        url = tr.url,
                        source = "OpenSubtitles"
                    )
                }
            }.getOrDefault(emptyList())
        }

        val usedLabels = mutableMapOf<String, Int>()
        val streams = sorted.map { link ->
            val mirrorTag = mirrorShortTag(link)
            val baseQual = if (sorted.count { it.qualityLabel == link.qualityLabel } > 1 && mirrorTag.isNotBlank()) {
                "${link.qualityLabel} · $mirrorTag"
            } else {
                link.qualityLabel
            }
            val seenCount = (usedLabels[baseQual] ?: 0) + 1
            usedLabels[baseQual] = seenCount
            val qualTag = if (seenCount > 1) "$baseQual #$seenCount" else baseQual

            MovieStream(
                quality = qualTag,
                resolutionNum = link.resolutionNum,
                format = link.format,
                size = link.sizeBytes,
                sizeLabel = link.sizeLabel,
                streamUrl = link.url,
                downloadUrl = link.url,
                downloadFileName = "${title.replace(Regex("[^a-zA-Z0-9._-]"), "_")}_${link.resolutionNum}p.${if (link.format == "hls") "mp4" else link.format}",
                headers = link.headers
            )
        }

        val primary = streams.first()
        val subs = kotlinx.coroutines.withTimeoutOrNull(2500L) { subsDeferred.await() }.orEmpty()
        Log.d(TAG, "Resolved ${streams.size} stream(s) & ${subs.size} sub(s) via $serverId for $imdbId")

        MovieStreamResult(
            success = true,
            server = serverId,
            title = title,
            streamUrl = primary.streamUrl,
            downloadUrl = primary.downloadUrl,
            quality = primary.quality,
            format = primary.format,
            streams = streams,
            subtitles = subs,
            headers = primary.headers
        )
    }

    private fun mirrorShortTag(link: ExtractedVideoLink): String {
        val u = link.url.lowercase()
        val l = link.label.lowercase()
        return when {
            link.format == "hls" -> "HLS"
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") || l.contains("r2 cloud") -> "R2"
            u.contains("gofile") || l.contains("gofile") -> "GoFile"
            l.contains("fastcloud") -> "FastCloud"
            u.contains("streamtape") || l.contains("streamtape") -> "StreamTape"
            u.contains("pixeldrain") || l.contains("pixeldrain") -> "Pixeldrain"
            l.contains("fsl") -> "FSL"
            l.contains("10gbps") -> "10Gbps"
            l.contains("instant") -> "Instant"
            u.contains("googleusercontent") || l.contains("google cdn") -> "Google"
            u.contains("workers.dev") -> "CF"
            else -> "Direct"
        }
    }

    private fun hostPriority(link: ExtractedVideoLink): Int {
        val u = link.url.lowercase()
        val l = link.label.lowercase()
        return when {
            link.format == "hls" -> 0
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") || l.contains("r2 cloud") -> 1
            u.contains("pixeldrain") || l.contains("pixeldrain") -> 2
            l.contains("fsl") || l.contains("direct") -> 3
            u.contains("gofile") || l.contains("gofile") || l.contains("fastcloud") -> 3
            u.contains("googleusercontent") || l.contains("google cdn") -> 4
            l.contains("10gbps") -> 4
            else -> 5
        }
    }

    private fun isSupportedHost(url: String): Boolean {
        val l = url.lowercase()
        return l.contains("hubcloud.") || l.contains("vcloud.") ||
            l.contains("hubdrive.") || l.contains("hblinks.") ||
            l.contains("gdflix.") || l.contains("gdlink.") ||
            l.contains("fastdlserver.") || l.contains("nexdrive.") ||
            l.contains("fastdl.") || l.contains("hdstream4u.") ||
            l.contains("vidhide") || l.contains("streamtape.") ||
            l.contains("gofile.") || l.contains("greenmount") ||
            l.contains("greenmotors") || l.contains("gadgetweb") ||
            l.contains("hubcdn.") || l.contains("techyboy") ||
            l.contains("cryptoinsights")
    }
}
