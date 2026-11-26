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

    private fun parseTargetYearInt(year: String?): Int? =
        year?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1901..2100 }

    suspend fun resolveByServer(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        year: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val targetYearNum = parseTargetYearInt(year)
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: return@withContext null

        val links = kotlinx.coroutines.withTimeoutOrNull(45000L) {
            when (serverId.lowercase()) {
                "hdhub4u" -> resolveHdHub4u(resolvedImdb, targetType, season, episode, title, targetYearNum)
                "moviesdrive" -> resolveMoviesDrive(resolvedImdb, targetType, season, episode, title, targetYearNum)
                "bollyflix" -> resolveBollyflix(resolvedImdb, targetType, season, episode, title, targetYearNum)
                "rogmovies" -> resolveRogOrVega(resolvedImdb, targetType, season, episode, title, targetYearNum)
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
        imdbId: String? = null,
        year: String? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val targetYearNum = parseTargetYearInt(year)
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: return@withContext null

        val tier1 = coroutineScope {
            listOf(
                async {
                    "hdhub4u" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveHdHub4u(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                },
                async {
                    "moviesdrive" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveMoviesDrive(resolvedImdb, targetType, season, episode, title, targetYearNum)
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
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveBollyflix(resolvedImdb, targetType, season, episode, title, targetYearNum)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                },
                async {
                    "rogmovies" to runCatching {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
                            resolveRogOrVega(resolvedImdb, targetType, season, episode, title, targetYearNum)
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

    private val MATCH_STOP_WORDS = setOf(
        "the", "a", "an", "of", "and", "or", "in", "on", "at", "to", "for", "by", "with", "from"
    )

    private fun extractCandidateYearTokens(raw: String): Set<Int> {
        return Regex("""\b(19\d{2}|20\d{2})\b""")
            .findAll(raw)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it !in setOf(1080, 2160) }
            .toSet()
    }

    private fun extractCoreCandidateHeadline(candidateTitle: String): String {
        val head = candidateTitle.trim()
            .replace(Regex("""(?i)^\s*download\s+"""), "")
            .split(
                Regex("""\s*(?:\((?:19\d{2}|20\d{2}|s\d+|season\b)|\b(?:19\d{2}|20\d{2})\b|480p|720p|1080p|2160p|4k\b|hindi|english|dual\s*audio|multi\s*audio|web-?dl|webrip|bluray|hdrip|hdcam|hdts|camrip|\[)""", RegexOption.IGNORE_CASE),
                limit = 2
            ).firstOrNull()?.trim().orEmpty()
        return head.ifBlank { candidateTitle }
    }

    @JvmOverloads
    internal fun titlesLooselyMatch(
        candidateTitle: String,
        queryTitle: String?,
        targetYear: Int? = null,
        isTv: Boolean = false
    ): Boolean {
        val qNorm = normalizeTitleForMatch(queryTitle.orEmpty())
        if (qNorm.length < 2) return false
        if (targetYear != null && targetYear > 1900) {
            val candYears = extractCandidateYearTokens(candidateTitle)
            if (candYears.isNotEmpty()) {
                val valid = if (isTv) {
                    val maxAllowed = maxOf(
                        targetYear + 15,
                        java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1
                    )
                    // Multi-season series packs on streaming sites often show latest season year (e.g. 2016 show -> 2025 pack)
                    candYears.any { it in (targetYear - 2)..maxAllowed }
                } else {
                    candYears.any { kotlin.math.abs(it - targetYear) <= 1 }
                }
                if (!valid) return false
            }
        }
        val cNorm = normalizeTitleForMatch(candidateTitle)
        if (cNorm.isBlank()) return false
        val cHeadNorm = normalizeTitleForMatch(extractCoreCandidateHeadline(candidateTitle)).ifBlank { cNorm }

        val qAll = qNorm.split(" ").filter { it.length > 1 }
        val cHeadAll = cHeadNorm.split(" ").filter { it.length > 1 }

        // Prevent single-word queries (e.g. "Farzi") from falsely matching unrelated titles ("Ek Farzi Love Story")
        if (qAll.size == 1) {
            return cHeadNorm == qNorm || (cHeadAll.size == 1 && cHeadAll.first() == qAll.first())
        }

        if (cHeadNorm == qNorm ||
            (cHeadNorm.startsWith("$qNorm ") && cHeadAll.size <= qAll.size + 1) ||
            (qAll.size >= 3 && qNorm.startsWith("$cHeadNorm "))
        ) {
            return true
        }

        val qCore = qAll.filter { it !in MATCH_STOP_WORDS }.toSet().ifEmpty { qAll.toSet() }
        val cCore = cHeadAll.filter { it !in MATCH_STOP_WORDS }.toSet().ifEmpty { cHeadAll.toSet() }
        if (qCore.isEmpty() || cCore.isEmpty()) return cHeadNorm == qNorm

        val matchedCount = qCore.intersect(cCore).size
        val queryCoverage = matchedCount.toFloat() / qCore.size.toFloat()
        val candPurity = matchedCount.toFloat() / cCore.size.toFloat()

        return if (qCore.size <= 3) {
            // Every meaningful core word in the movie title (e.g. "heart" & "beast") MUST exist
            // and the candidate headline cannot be dominated by unrelated spinoff subtitles (e.g. "Tales From 85").
            val minPurity = if (qCore.size <= 2) 0.55f else 0.45f
            matchedCount == qCore.size && candPurity >= minPurity
        } else {
            queryCoverage >= 0.75f && candPurity >= 0.50f
        }
    }

    // ── 1. HDHub4u (Pingora Typesense JSON -> HubDrive / HubCloud / HDStream4u + 4KHDHub) ──

    private data class CandidateAnchorHint(
        val url: String,
        val resHint: Int? = null,
        val sizeHint: Pair<Long, String>? = null,
        val specHint: String = "",
        val isLowCam: Boolean = false
    )

    private fun buildAnchorHint(url: String, anchorText: String, contextText: String = ""): CandidateAnchorHint {
        val combined = "$anchorText $contextText".trim()
        val res = CloudStreamLinkExtractor.parseResolutionOrNull(combined)
        val sz = CloudStreamLinkExtractor.parseSizeInfo(combined)
        val spec = CloudStreamLinkExtractor.extractSpecTag(combined)
        val lowCam = Regex("""(?i)\b(?:hdts|hdcam|camrip|cam|telesync)\b""").containsMatchIn(combined)
        return CandidateAnchorHint(url, res, sz, spec, lowCam)
    }

    private suspend fun resolve4kHdHubLinks(
        directUrl: String?,
        cleanTitle: String,
        type: String,
        season: Int,
        episode: Int,
        targetYear: Int?
    ): List<ExtractedVideoLink> = coroutineScope {
        val fourKBase = CloudStreamLinkExtractor.getDynamicBaseUrl("4khdhub", "https://4khdhub.one")
        var postUrl = directUrl?.takeIf { it.contains("4khdhub.", true) }
        if (postUrl.isNullOrBlank() && cleanTitle.length >= 2) {
            val enc = URLEncoder.encode(cleanTitle, "UTF-8")
            val searchHtml = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                CloudStreamLinkExtractor.httpGet("$fourKBase/?s=$enc", referer = "$fourKBase/")
            }
            if (!searchHtml.isNullOrBlank()) {
                val cards = Jsoup.parse(searchHtml, fourKBase).select("div.card-grid > a[href]")
                postUrl = cards.firstOrNull { el ->
                    val content = el.selectFirst("div.movie-card-content")?.text()?.ifBlank { el.text() } ?: el.text()
                    titlesLooselyMatch(content, cleanTitle, targetYear, type == "tv")
                }?.attr("abs:href")
            }
        }
        val targetPost = postUrl ?: return@coroutineScope emptyList()
        val html = kotlinx.coroutines.withTimeoutOrNull(7000L) {
            CloudStreamLinkExtractor.httpGet(targetPost, referer = "$fourKBase/")
        } ?: return@coroutineScope emptyList()
        val doc = Jsoup.parse(html, targetPost)
        val hints = mutableListOf<CandidateAnchorHint>()
        if (type == "movie") {
            doc.select("div.download-item").forEach { item ->
                val headerTxt = item.selectFirst(".download-header, .file-title")?.text().orEmpty()
                item.select("a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), headerTxt)
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
            if (hints.isEmpty()) {
                doc.select("a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), a.parent()?.text().orEmpty())
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
        } else {
            val sPad = season.toString().padStart(2, '0')
            val ePad = episode.toString().padStart(2, '0')
            val epItems = doc.select("div.episode-download-item")
                .filter { it.text().contains("S${sPad}E${ePad}", ignoreCase = true) ||
                    Regex("""(?i)S0*$season\s*E0*$episode\b""").containsMatchIn(it.text()) }
            epItems.forEach { item ->
                val headerTxt = item.selectFirst(".episode-file-title")?.text().orEmpty()
                item.select("div.episode-links > a[href], a[href]").forEach { a ->
                    val href = a.attr("abs:href")
                    if (isSupportedHost(href)) {
                        val h = buildAnchorHint(href, a.text(), headerTxt)
                        if (hints.none { it.url == h.url }) hints += h
                    }
                }
            }
        }
        val nonCam = hints.filterNot { it.isLowCam }.ifEmpty { hints }.take(10)
        nonCam.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(11000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "4KHDHub",
                        rawUrl = h.url,
                        referer = targetPost,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    private suspend fun resolveHdHub4u(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null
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
                    if (hitImdb.isBlank() && cleanTitle.isNotBlank() && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
                } else {
                    if (hitImdb.isNotBlank() && !hitImdb.equals(imdbId, ignoreCase = true)) continue
                    if (!hitImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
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
        var linked4kUrl: String? = null

        suspend fun collectCandidateLinks(permalinks: List<String>, requireTitleCheck: Boolean): List<CandidateAnchorHint> {
            val candidates = mutableListOf<CandidateAnchorHint>()
            for (postUrl in permalinks.take(4)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1.page-title, h2.kno-ecr-pt")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                if (linked4kUrl == null) {
                    linked4kUrl = doc.selectFirst("a[href*='4khdhub.one/'], a[href*='4khdhub.']")
                        ?.attr("abs:href")
                        ?.takeIf { !it.trimEnd('/').equals("https://4khdhub.one", true) && !it.endsWith(".one/") }
                }

                if (type == "movie") {
                    doc.select(
                        "main.page-body a[href], .kp-header a[href], .kp-hc a[href], " +
                            "section.left-wrapper a[href], div.mod a[data-wpel-link=external][href], " +
                            ".entry-content a[href]"
                    ).forEach { a ->
                        val href = a.attr("abs:href")
                        if (isSupportedHost(href) && candidates.none { it.url == href }) {
                            val ctx = listOfNotNull(
                                a.parent()?.text(),
                                a.parent()?.previousElementSibling()?.text()
                            ).joinToString(" ")
                            candidates += buildAnchorHint(href, a.text(), ctx)
                        }
                    }
                } else {
                    if (!targetSeasonRegex.containsMatchIn(pageTitle)) continue

                    val nodes = doc.select("h3, h4, h5, p").filter { epRegex.containsMatchIn(it.text()) }
                    for (node in nodes.take(8)) {
                        val baseCtx = node.text()
                        node.select("a[href]").forEach { a ->
                            val href = a.attr("abs:href")
                            if (isSupportedHost(href) && candidates.none { it.url == href }) {
                                candidates += buildAnchorHint(href, a.text(), baseCtx)
                            }
                        }
                        var sib = node.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 8) {
                            val txt = sib.text()
                            if (sib.tagName() == "hr" || (anyEpRegex.containsMatchIn(txt) && !epRegex.containsMatchIn(txt))) break
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                if (isSupportedHost(href) && candidates.none { it.url == href }) {
                                    candidates += buildAnchorHint(href, a.text(), "$baseCtx $txt")
                                }
                            }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                if (candidates.size >= 16) break
            }
            return candidates
        }

        val imdbPermalinks = searchPingora(imdbId, requireTitleMatch = false)
        var candidateHints = if (imdbPermalinks.isNotEmpty()) {
            collectCandidateLinks(imdbPermalinks, requireTitleCheck = false)
        } else {
            emptyList()
        }

        if (candidateHints.isEmpty() && cleanTitle.length >= 2) {
            val titlePermalinks = searchPingora(cleanTitle, requireTitleMatch = true)
            if (titlePermalinks.isNotEmpty()) {
                candidateHints = collectCandidateLinks(titlePermalinks, requireTitleCheck = true)
            }
        }

        // Balance resolution buckets (4K, 1080p, 720p, 480p, HLS) so lower qualities are NEVER crowded out
        val cleanPool = candidateHints.distinctBy { it.url }.let { all ->
            val nonCam = all.filterNot { it.isLowCam }
            if (nonCam.isNotEmpty()) nonCam else all
        }
        val selected = mutableListOf<CandidateAnchorHint>()
        val byBucket = cleanPool.groupBy { it.resHint ?: 1080 }
        // First take up to 3 links per distinct resolution bucket
        for (resKey in listOf(480, 720, 1080, 2160, 1440, 360)) {
            byBucket[resKey]?.take(3)?.forEach { h -> if (h !in selected) selected += h }
        }
        // Fill remaining slots up to 16 prioritized by fast host order
        cleanPool.sortedBy { h ->
            val l = h.url.lowercase()
            when {
                l.contains("hubcdn.") -> 0
                l.contains("hubdrive.") || l.contains("hubcloud.") -> 1
                l.contains("greenmotors") || l.contains("hblinks.") || l.contains("gadgetweb") -> 2
                l.contains("hdstream4u.") || l.contains("vidhide") || l.contains("hubstream.") -> 3
                else -> 4
            }
        }.forEach { h ->
            if (selected.size < 16 && h !in selected) selected += h
        }

        val hdhubDeferred = selected.map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(11500L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "HDHub4u",
                        rawUrl = h.url,
                        referer = base,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }

        val fourKDeferred = async {
            if (linked4kUrl != null || selected.size < 2) {
                runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(11500L) {
                        resolve4kHdHubLinks(linked4kUrl, cleanTitle, type, season, episode, targetYear)
                    }.orEmpty()
                }.getOrDefault(emptyList())
            } else emptyList()
        }

        (hdhubDeferred.awaitAll().flatten() + fourKDeferred.await()).distinctBy { it.url }
    }

    // ── 2. MoviesDrive (Typesense JSON -> mdrive -> HubCloud / GDFlix) ─────────

    private suspend fun resolveMoviesDrive(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null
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
                    if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true)) continue
                    if (docImdb.isBlank() && cleanTitle.isNotBlank() && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
                } else {
                    if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true)) continue
                    if (!docImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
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

        val anchorHints = mutableMapOf<String, CandidateAnchorHint>()

        suspend fun collectMdriveHosts(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val mdriveHostLinks = mutableListOf<String>()
            for (postUrl in posts.take(3)) {
                val html = CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                if (type == "movie") {
                    val pageHints = doc.select("h5 > a[href]").mapNotNull { a ->
                        val href = a.attr("abs:href").takeIf { it.startsWith("http") } ?: return@mapNotNull null
                        val heading = a.parent()?.previousElementSibling()?.text().orEmpty()
                        buildAnchorHint(href, a.text(), heading)
                    }.distinctBy { it.url }
                    val filteredPages = pageHints.filterNot { it.isLowCam }.ifEmpty { pageHints }.take(8)
                    val resolvedPages = filteredPages.map { ph ->
                        async {
                            if (isSupportedHost(ph.url) && !ph.url.contains("mdrive.", true)) {
                                anchorHints[ph.url] = ph
                                listOf(ph.url)
                            } else {
                                extractMdriveHostLinks(ph.url, postUrl).onEach { hLink ->
                                    anchorHints[hLink] = ph.copy(url = hLink)
                                }
                            }
                        }
                    }.awaitAll().flatten()
                    resolvedPages.forEach { if (it !in mdriveHostLinks) mdriveHostLinks += it }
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
                            val entryHint = buildAnchorHint(href, anchor?.text().orEmpty(), entry.text())
                            Triple(isZipOnly, href, entryHint)
                        }
                        .filterNot { it.first }
                        .take(5)

                    val resolved = candidates.map { (_, rawSeasonUrl, entryHint) ->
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
                                val epSz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: entryHint.sizeHint
                                val epRes = CloudStreamLinkExtractor.parseResolutionOrNull(epHeader.text()) ?: entryHint.resHint
                                val epSpec = CloudStreamLinkExtractor.extractSpecTag(epHeader.text()).ifBlank { entryHint.specHint }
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
                                            anchorHints[linkUrl] = CandidateAnchorHint(linkUrl, epRes, epSz, epSpec)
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
                if (mdriveHostLinks.size >= 12) break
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

        mdriveHostLinks.distinct().take(12).map { link ->
            async {
                val hint = anchorHints[link]
                kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "MoviesDrive",
                        rawUrl = link,
                        referer = base,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()
    }

    private suspend fun extractMdriveHostLinks(pageUrl: String, referer: String): List<String> {
        val html = kotlinx.coroutines.withTimeoutOrNull(6000L) {
            CloudStreamLinkExtractor.httpGet(pageUrl, referer = referer)
        } ?: return emptyList()
        return Jsoup.parse(html, pageUrl).select("a[href]")
            .map { it.attr("abs:href") }
            .filter { href ->
                val l = href.lowercase()
                l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gdlink.") ||
                    l.contains("hubcdn.") || l.contains("hubdrive.")
            }
            .distinct()
    }

    // ── 3. Bollyflix (Hindi + Dual Audio / Series) ────────────────────────────

    private suspend fun resolveBollyflix(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null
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
            val normClean = normalizeTitleForMatch(cleanTitle)
            val scored = linkedMapOf<String, Int>()

            fun scoreCandidate(combinedTitle: String, url: String): Int {
                val head = normalizeTitleForMatch(extractCoreCandidateHeadline(combinedTitle))
                var s = 0
                if (normClean.isNotBlank()) {
                    when {
                        head == normClean -> s += 40
                        head.startsWith("$normClean ") -> s += 12
                        normalizeTitleForMatch(combinedTitle).startsWith(normClean) -> s += 6
                    }
                    // Penalize spinoffs/side-series (e.g. "Stranger Things: Tales From '85") when main title matches
                    val extraWords = (head.split(" ").filter { it.length > 1 } - normClean.split(" ").filter { it.length > 1 }.toSet()).size
                    if (extraWords >= 2) s -= 15
                }
                if (url.contains("dual", true) || url.contains("hindi", true)) s += 2
                if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(url)) s += 3
                return s
            }

            suspend fun parseSearchHtml(url: String): List<Pair<String, Int>> {
                val searchHtml = kotlinx.coroutines.withTimeoutOrNull(10000L) {
                    CloudStreamLinkExtractor.httpGet(url, referer = "$base/")
                } ?: return emptyList()
                val searchDoc = Jsoup.parse(searchHtml, base)
                return searchDoc.select("div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]")
                    .mapNotNull { el ->
                        val href = el.attr("abs:href").trim()
                        if (!href.startsWith("http") || href.contains("/page/") || href.contains("/category/")) return@mapNotNull null
                        val combinedTitle = listOf(el.text(), el.attr("title"), el.closest("article")?.text().orEmpty())
                            .firstOrNull { it.isNotBlank() }.orEmpty()
                        if (requireTitleMatch && !titlesLooselyMatch(combinedTitle, cleanTitle, targetYear, type == "tv")) {
                            return@mapNotNull null
                        }
                        href to scoreCandidate(combinedTitle, href)
                    }
            }

            parseSearchHtml("$base/?s=$enc").forEach { (u, s) -> scored[u] = maxOf(scored[u] ?: Int.MIN_VALUE, s) }
            if (scored.isEmpty()) {
                parseSearchHtml("$base/search/$enc/").forEach { (u, s) -> scored[u] = maxOf(scored[u] ?: Int.MIN_VALUE, s) }
            }
            if (scored.isEmpty()) {
                val wpRaw = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                    CloudStreamLinkExtractor.httpGet("$base/wp-json/wp/v2/posts?search=$enc&per_page=8&_fields=link,title", referer = "$base/")
                }
                if (!wpRaw.isNullOrBlank() && wpRaw.trimStart().startsWith("[")) {
                    val arr = runCatching { org.json.JSONArray(wpRaw) }.getOrNull()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val link = obj.optString("link")
                            val renderedTitle = obj.optJSONObject("title")?.optString("rendered").orEmpty()
                            if (link.startsWith("http") && (!requireTitleMatch || titlesLooselyMatch(renderedTitle, cleanTitle, targetYear, type == "tv"))) {
                                val sc = scoreCandidate(renderedTitle, link)
                                scored[link] = maxOf(scored[link] ?: Int.MIN_VALUE, sc)
                            }
                        }
                    }
                }
            }
            return scored.entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(4)
        }

        suspend fun decodeSidexfee(href: String): String {
            if (!href.contains("fastdlserver", true) && href.contains("?id=")) {
                val token = href.substringAfter("id=")
                val sidex = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                    CloudStreamLinkExtractor.httpGet("https://web.sidexfee.com/?id=$token")
                }
                val encoded = sidex?.substringAfter("\"link\":\"", "")?.substringBefore("\"", "")
                if (!encoded.isNullOrBlank()) {
                    val decoded = CloudStreamLinkExtractor.b64Decode(encoded)
                    if (decoded.startsWith("http")) return decoded
                }
            }
            return href
        }

        val anchorHints = mutableMapOf<String, CandidateAnchorHint>()

        suspend fun collectBollyflixLinks(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val streamLinks = mutableListOf<String>()
            for (postUrl in posts) {
                val postHtml = kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
                } ?: continue
                val postDoc = Jsoup.parse(postHtml, postUrl)
                val pageTitle = postDoc.selectFirst("h1")?.text().orEmpty() + " " + postDoc.title()
                val postImdb = postDoc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                    ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
                if (postImdb.isNotBlank() && !postImdb.equals(imdbId, ignoreCase = true)) continue
                val needMatch = requireTitleCheck || !postImdb.equals(imdbId, ignoreCase = true)
                if (needMatch && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) continue

                val tags = "div.thecontent h5, div.thecontent h4, div.thecontent h3, div.post-single-content h5, div.post-single-content h4, div.post-single-content h3, div.entry-content h5, div.entry-content h4, div.entry-content h3, article h5, article h4"
                val entries = postDoc.select(tags).filter { el ->
                    val t = el.text()
                    val isIntroDump = t.length > 150 ||
                        t.contains("Storyline", ignoreCase = true) ||
                        t.contains("Movie Details", ignoreCase = true) ||
                        Regex("""(?i)480p.*720p.*1080p""").containsMatchIn(t)
                    val isPlainMovieCta = type == "movie" &&
                        t.trim().startsWith("Download", ignoreCase = true) &&
                        !t.contains("[") &&
                        !Regex("""\b(?:MB|GB)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)
                    resRegex.containsMatchIn(t) && !isIntroDump && !isPlainMovieCta && !t.contains("Trailer", ignoreCase = true)
                }.take(10)

                val candidatePairs: List<CandidateAnchorHint> = if (entries.isNotEmpty()) {
                    entries.map { entry ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(10000L) {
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
                                val decodedHref = decodeSidexfee(targetHref)
                                buildAnchorHint(decodedHref, entry.text())
                            }
                        }
                    }.awaitAll().filterNotNull()
                } else {
                    postDoc.select("a.maxbutton-download-links, a.dl, a.btnn")
                        .filter { el -> !el.text().contains("Zip", ignoreCase = true) }
                        .take(6)
                        .map { el ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(10000L) {
                                    val raw = el.attr("abs:href")
                                    if (raw.startsWith("http")) buildAnchorHint(decodeSidexfee(raw), el.text()) else null
                                }
                            }
                        }.awaitAll().filterNotNull()
                }

                val filteredHints = candidatePairs.filterNot { it.isLowCam }.ifEmpty { candidatePairs }
                if (type == "movie") {
                    filteredHints.forEach { ch ->
                        anchorHints[ch.url] = ch
                        if (ch.url !in streamLinks) streamLinks += ch.url
                    }
                } else {
                    val resolvedEps = filteredHints.map { ch ->
                        async {
                            kotlinx.coroutines.withTimeoutOrNull(12000L) {
                                val epHtml = CloudStreamLinkExtractor.httpGet(ch.url, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                val epDoc = Jsoup.parse(epHtml, ch.url)
                                val epByText = epDoc.select("article h3 a[href], div.entry-content a[href], h3 a[href], h4 a[href], p a[href], a[href]")
                                    .filter { !it.text().contains("Zip", ignoreCase = true) && epRegex.containsMatchIn(it.text()) }
                                    .map { it.attr("abs:href") }
                                val epList = if (epByText.isEmpty() && episode >= 1) {
                                    listOfNotNull(
                                        epDoc.select("h3 > a[href], article h3 a[href]")
                                            .filter { !it.text().contains("Zip", ignoreCase = true) }
                                            .getOrNull(episode - 1)
                                            ?.attr("abs:href")
                                    )
                                } else epByText
                                epList.filter { it.startsWith("http") }.map { u -> ch.copy(url = u) }
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                    resolvedEps.forEach { ch ->
                        anchorHints[ch.url] = ch
                        if (ch.url !in streamLinks) streamLinks += ch.url
                    }
                }
                if (streamLinks.isNotEmpty()) break
            }
            return streamLinks
        }

        var streamLinks = collectBollyflixLinks(searchBollyflixPosts(imdbId, requireTitleMatch = false), requireTitleCheck = false)
        if (streamLinks.isEmpty() && cleanTitle.length >= 2) {
            streamLinks = collectBollyflixLinks(searchBollyflixPosts(cleanTitle, requireTitleMatch = true), requireTitleCheck = true)
            if (streamLinks.isEmpty()) {
                val plainTitle = cleanTitle.replace(Regex("""[:'\-–]+"""), " ").replace(Regex("""\s+"""), " ").trim()
                if (plainTitle.isNotBlank() && plainTitle != cleanTitle) {
                    streamLinks = collectBollyflixLinks(searchBollyflixPosts(plainTitle, requireTitleMatch = true), requireTitleCheck = true)
                }
            }
        }

        streamLinks.distinct().take(8).map { link ->
            async {
                val hint = anchorHints[link]
                kotlinx.coroutines.withTimeoutOrNull(22000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "Bollyflix",
                        rawUrl = link,
                        referer = base,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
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
        title: String? = null,
        targetYear: Int? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val rogBase = CloudStreamLinkExtractor.getDynamicBaseUrl("rogmovies", "https://rogmovies.beauty")
        val vegaFallback = "https://1vegamovies.shop"
        val vegaBase = CloudStreamLinkExtractor.getDynamicBaseUrl("vegamovies", vegaFallback)
        val titleClean = title?.trim().orEmpty()
        val cleanTitle = cleanSearchTitle(title)

        suspend fun searchDomain(api: String, query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val normClean = normalizeTitleForMatch(cleanTitle)
            val raw = kotlinx.coroutines.withTimeoutOrNull(7000L) {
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
                        if (docImdb.isBlank() && cleanTitle.isNotBlank() && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
                    } else {
                        if (docImdb.isNotBlank() && !docImdb.equals(imdbId, ignoreCase = true)) continue
                        if (!docImdb.equals(imdbId, ignoreCase = true) && !titlesLooselyMatch(postTitle, cleanTitle, targetYear, type == "tv")) continue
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
            val html = kotlinx.coroutines.withTimeoutOrNull(7000L) {
                CloudStreamLinkExtractor.httpGet("$api/?s=$enc", referer = "$api/")
            } ?: return emptyList()
            return Jsoup.parse(html, api).select("article h2 a[href], article h3 a[href], article > a[href]")
                .filter { el ->
                    val t = (el.text() + " " + el.attr("title")).trim()
                    !requireTitleMatch || titlesLooselyMatch(t, cleanTitle, targetYear, type == "tv")
                }
                .map { it.attr("abs:href") }
                .filter { it.startsWith("http") }
                .distinct()
                .take(3)
        }

        val domains = listOf(rogBase, vegaBase, "https://vegamovies.free", vegaFallback).distinct()
        val rogHints = mutableMapOf<String, CandidateAnchorHint>()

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
                    if (postImdb.isNotBlank() && !postImdb.equals(imdbId, ignoreCase = true)) continue
                    val imdbMatches = postImdb.equals(imdbId, ignoreCase = true)
                    if (!imdbMatches && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) {
                        continue
                    }

                    activeBase = domainBase
                    if (type == "movie") {
                        val movieCandidates = mutableListOf<CandidateAnchorHint>()
                        doc.select("button.dwd-button").forEach { btn ->
                            val link = btn.parent()?.attr("abs:href").orEmpty()
                            if (link.startsWith("http")) {
                                val ctx = btn.parent()?.previousElementSibling()?.text().orEmpty() + " " + btn.parent()?.parent()?.previousElementSibling()?.text().orEmpty()
                                movieCandidates += buildAnchorHint(link, btn.text(), ctx)
                            }
                        }
                        if (movieCandidates.isEmpty()) {
                            doc.select("a[href*='nexdrive.'], a[href*='vcloud.'], a[href*='hubcloud.'], a[href*='gdflix.']").forEach { a ->
                                val link = a.attr("abs:href")
                                if (link.startsWith("http")) {
                                    movieCandidates += buildAnchorHint(link, a.text(), a.parent()?.text().orEmpty())
                                }
                            }
                        }
                        movieCandidates.filterNot { it.isLowCam }.ifEmpty { movieCandidates }.distinctBy { it.url }.take(8).forEach { ch ->
                            rogHints[ch.url] = ch
                            if (ch.url !in resolvedTargets) resolvedTargets += ch.url
                        }
                    } else {
                        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
                        val epRegex = Regex("""(?i)(?:\bEpisodes?|\bEp|\bE)\s*:?\s*-?\s*0*$episode\b""")
                        val headers = doc.select("h5, h4, h3").filter { sRegex.containsMatchIn(it.text()) }
                        val epPageTasks = headers.take(6).flatMap { h ->
                            val headerTxt = h.text()
                            val headerSizeHint = CloudStreamLinkExtractor.parseSizeInfo(headerTxt)
                            val headerResHint = CloudStreamLinkExtractor.parseResolutionOrNull(headerTxt)
                            val headerSpecHint = CloudStreamLinkExtractor.extractSpecTag(headerTxt)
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
                                .map { el -> CandidateAnchorHint(el.attr("abs:href"), headerResHint, headerSizeHint, headerSpecHint) }
                        }

                        val fetched = epPageTasks.map { hItem ->
                            async {
                                kotlinx.coroutines.withTimeoutOrNull(11000L) {
                                    val epPageUrl = hItem.url
                                    if (isSupportedHost(epPageUrl) && !epPageUrl.contains("nexdrive.", true)) {
                                        return@withTimeoutOrNull listOf(hItem)
                                    }
                                    val epHtml = CloudStreamLinkExtractor.httpGet(epPageUrl, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                                    val epDoc = Jsoup.parse(epHtml, epPageUrl)
                                    val epHeaders = epDoc.select("h5, h4, h3, h2, p").filter { epRegex.containsMatchIn(it.text()) }
                                    val pageFound = mutableListOf<CandidateAnchorHint>()
                                    for (epHeader in epHeaders) {
                                        val sz = CloudStreamLinkExtractor.parseSizeInfo(epHeader.text()) ?: hItem.sizeHint
                                        val res = CloudStreamLinkExtractor.parseResolutionOrNull(epHeader.text()) ?: hItem.resHint
                                        val sp = CloudStreamLinkExtractor.extractSpecTag(epHeader.text()).ifBlank { hItem.specHint }
                                        epHeader.select("a[href]").map { it.attr("abs:href") }
                                            .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                            .forEach { link -> pageFound += CandidateAnchorHint(link, res, sz, sp) }
                                        var sib = epHeader.nextElementSibling()
                                        var steps = 0
                                        while (sib != null && steps < 3) {
                                            if (sib.tagName().matches(Regex("h[2-5]"))) break
                                            sib.select("a[href]").map { it.attr("abs:href") }
                                                .filter { it.startsWith("http") && !it.contains("gdtot", true) && !it.contains("filebee", true) }
                                                .forEach { link -> pageFound += CandidateAnchorHint(link, res, sz, sp) }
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
                                            pageFound += hItem.copy(url = idxLink)
                                        }
                                    }
                                    pageFound
                                }.orEmpty()
                            }
                        }.awaitAll().flatten()

                        fetched.forEach { ch ->
                            if (!rogHints.containsKey(ch.url)) rogHints[ch.url] = ch
                            if (ch.url !in resolvedTargets) resolvedTargets += ch.url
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

        val primaryLinks = resolvedTargets.distinct().take(8).map { link ->
            async {
                val hint = rogHints[link]
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "RogMovies",
                        rawUrl = link,
                        referer = activeBase,
                        resolutionHint = hint?.resHint,
                        sizeHint = hint?.sizeHint,
                        specHint = hint?.specHint.orEmpty()
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten()

        if (primaryLinks.isNotEmpty()) return@coroutineScope primaryLinks

        // RogMovies only indexes Indian/Hindi titles and official VegaMovies domains frequently get blocked.
        // Fall back seamlessly to live sister Dual-Audio Hollywood/Series indexes (DudeFilms -> 4KHDHub).
        val dudeLinks = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(16000L) {
                resolveDudeFilms(imdbId, type, season, episode, title, targetYear)
            }.orEmpty()
        }.getOrDefault(emptyList())
        if (dudeLinks.isNotEmpty()) return@coroutineScope dudeLinks

        if (cleanTitle.length >= 2) {
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    resolve4kHdHubLinks(null, cleanTitle, type, season, episode, targetYear)
                }.orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    // ── 4b. DudeFilms (Hollywood & Hindi Dual-Audio -> dflinks.cc / workers.dev / HubCloud / GDLink) ──

    private suspend fun resolveDudeFilms(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String? = null,
        targetYear: Int? = null
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = CloudStreamLinkExtractor.getDynamicBaseUrl("dudefilms", "https://dudefilms.tours")
        val cleanTitle = cleanSearchTitle(title)
        if (cleanTitle.length < 2 && imdbId.isBlank()) return@coroutineScope emptyList()

        suspend fun searchPosts(query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val html = kotlinx.coroutines.withTimeoutOrNull(7500L) {
                CloudStreamLinkExtractor.httpGet("$base/?s=$enc", referer = "$base/")
            } ?: return emptyList()
            val normClean = normalizeTitleForMatch(cleanTitle)
            return Jsoup.parse(html, base)
                .select("article h2 a[href], article h3 a[href], article a[href]")
                .mapNotNull { el ->
                    val href = el.attr("abs:href").trim()
                    if (!href.startsWith("http") || href.contains("/page/") || href.contains("/category/")) return@mapNotNull null
                    val candTitle = (el.text() + " " + el.attr("title")).trim()
                    if (requireTitleMatch && cleanTitle.isNotBlank() && !titlesLooselyMatch(candTitle, cleanTitle, targetYear, type == "tv")) {
                        return@mapNotNull null
                    }
                    val head = normalizeTitleForMatch(extractCoreCandidateHeadline(candTitle))
                    var score = 0
                    if (head == normClean && normClean.isNotBlank()) score += 40 else if (normClean.isNotBlank() && head.startsWith("$normClean ")) score += 12
                    if (href.contains("dual", true) || candTitle.contains("dual", true) || candTitle.contains("hindi", true)) score += 3
                    if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(candTitle + " " + href)) score += 4
                    href to score
                }
                .distinctBy { it.first }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(3)
        }

        val posts = searchPosts(imdbId, requireTitleMatch = false).ifEmpty {
            searchPosts(cleanTitle.replace(":", " ").replace(Regex("\\s+"), " ").trim(), requireTitleMatch = true)
        }
        val hints = mutableListOf<CandidateAnchorHint>()
        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*0*$episode\b""")

        for (postUrl in posts) {
            val html = kotlinx.coroutines.withTimeoutOrNull(8500L) {
                CloudStreamLinkExtractor.httpGet(postUrl, referer = "$base/")
            } ?: continue
            val doc = Jsoup.parse(html, postUrl)
            val postImdb = doc.selectFirst("a[href*=\"imdb\"]")?.attr("href")
                ?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
            if (postImdb.isNotBlank() && !postImdb.equals(imdbId, ignoreCase = true)) continue
            val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
            if (!postImdb.equals(imdbId, ignoreCase = true) && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle, targetYear, type == "tv")) {
                continue
            }

            if (type == "movie") {
                doc.select("div.entry-content h3, div.entry-content h4, div.entry-content h5, div.entry-content p").forEach { el ->
                    val txt = el.text()
                    if (Regex("""(?i)480p|720p|1080p|2160p|4k""").containsMatchIn(txt)) {
                        var sib = el.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 3) {
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                if (isSupportedHost(href)) {
                                    val h = buildAnchorHint(href, a.text(), txt)
                                    if (hints.none { it.url == h.url }) hints += h
                                }
                            }
                            if (hints.any { isSupportedHost(it.url) }) break
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                if (hints.isEmpty()) {
                    doc.select("div.entry-content a[href]").forEach { a ->
                        val href = a.attr("abs:href")
                        if (isSupportedHost(href)) {
                            val h = buildAnchorHint(href, a.text(), a.parent()?.previousElementSibling()?.text().orEmpty())
                            if (hints.none { it.url == h.url }) hints += h
                        }
                    }
                }
            } else {
                val epPages = mutableListOf<CandidateAnchorHint>()
                doc.select("div.entry-content h3, div.entry-content h4, div.entry-content h5").forEach { el ->
                    val txt = el.text()
                    if (sRegex.containsMatchIn(txt)) {
                        var sib = el.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 3) {
                            sib.select("a[href]").forEach { a ->
                                val href = a.attr("abs:href")
                                val atxt = a.text()
                                if (href.startsWith("http") && !atxt.contains("Zip", ignoreCase = true) && isSupportedHost(href)) {
                                    epPages += buildAnchorHint(href, atxt, txt)
                                }
                            }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                epPages.take(4).map { ch ->
                    async {
                        kotlinx.coroutines.withTimeoutOrNull(8500L) {
                            if (!ch.url.contains("dflinks.", true)) return@withTimeoutOrNull listOf(ch)
                            val epHtml = CloudStreamLinkExtractor.httpGet(ch.url, referer = postUrl) ?: return@withTimeoutOrNull emptyList()
                            val epDoc = Jsoup.parse(epHtml, ch.url)
                            val epAnchors = epDoc.select("a[href]")
                                .filter { !it.text().contains("Zip", ignoreCase = true) && epRegex.containsMatchIn(it.text() + " " + it.parent()?.text().orEmpty()) }
                                .mapNotNull { a -> a.attr("abs:href").takeIf { isSupportedHost(it) } }
                            if (epAnchors.isNotEmpty()) {
                                epAnchors.map { ch.copy(url = it) }
                            } else {
                                listOf(ch)
                            }
                        }.orEmpty()
                    }
                }.awaitAll().flatten().forEach { h ->
                    if (hints.none { it.url == h.url }) hints += h
                }
            }
            if (hints.isNotEmpty()) break
        }

        hints.filterNot { it.isLowCam }.ifEmpty { hints }.take(6).map { h ->
            async {
                kotlinx.coroutines.withTimeoutOrNull(14000L) {
                    CloudStreamLinkExtractor.extractAny(
                        sourceName = "DudeFilms",
                        rawUrl = h.url,
                        referer = base,
                        resolutionHint = h.resHint,
                        sizeHint = h.sizeHint,
                        specHint = h.specHint
                    )
                }.orEmpty()
            }
        }.awaitAll().flatten().distinctBy { it.url }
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
                .thenBy { hostPriority(it) }
                .thenBy { if (it.isSeekable) 0 else 1 }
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
            val detailParts = listOfNotNull(
                link.qualityLabel,
                link.specTag.takeIf { it.isNotBlank() },
                mirrorTag.takeIf { it.isNotBlank() && (sorted.size > 1 || link.specTag.isNotBlank()) }
            )
            val baseQual = detailParts.joinToString(" · ")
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
                headers = link.headers,
                isSeekable = link.isSeekable
            )
        }

        val primary = pickOptimalAutoStream(streams) ?: streams.first()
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
            l.contains("buzzserver") || u.contains("fuckingfast") -> "Buzz"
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
        if (!link.isSeekable || u.contains("googleusercontent") || l.contains("google cdn")) return 4
        return when {
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") || l.contains("r2 cloud") -> 0
            l.contains("fsl") || l.contains("fastcloud") -> 0
            link.format == "hls" -> 1
            l.contains("10gbps") || u.contains("workers.dev") -> 2
            u.contains("pixeldrain") || l.contains("pixeldrain") || l.contains("buzzserver") || u.contains("gofile") || l.contains("instant") -> 3
            else -> 5
        }
    }

    private fun isSupportedHost(url: String): Boolean {
        val l = url.lowercase()
        return l.contains("hubcloud.") || l.contains("vcloud.") ||
            l.contains("hubdrive.") || l.contains("hblinks.") ||
            l.contains("gdflix.") || l.contains("gdlink.") ||
            l.contains("dflinks.") || l.contains("workers.dev") ||
            l.contains("fastdlserver.") || l.contains("nexdrive.") ||
            l.contains("fastdl.") || l.contains("hdstream4u.") ||
            l.contains("hubstream.") || l.contains("vidhide") ||
            l.contains("streamtape.") || l.contains("gofile.") ||
            l.contains("greenmount") || l.contains("greenmotors") ||
            l.contains("gadgetweb") || l.contains("hubcdn.") ||
            l.contains("techyboy") || l.contains("cryptoinsights")
    }
}
