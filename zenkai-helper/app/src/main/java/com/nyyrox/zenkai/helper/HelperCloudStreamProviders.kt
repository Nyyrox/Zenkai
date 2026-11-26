package com.nyyrox.zenkai.helper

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
 * Multi-server IMDb-verified movie & TV stream providers (HDHub4u, MoviesDrive, Bollyflix, RogMovies)
 * running locally on the Android device for direct Zenkai Web playback.
 */
object HelperCloudStreamProviders {

    suspend fun resolveByServer(
        serverId: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null
    ): HelperStreamResult? = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", true)) "tv" else "movie"
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: HelperTmdbClient.resolveImdbId(tmdbId, targetType)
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

        buildResult(serverId.lowercase(), tmdbId, targetType, season, episode, title ?: "Playing", resolvedImdb, links)
    }

    private fun normalizeTitleForMatch(raw: String): String =
        raw.replace(Regex("""(?i)^\s*download\s+"""), "")
            .replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
            .lowercase()
            .replace("&", " and ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

    private fun cleanSearchTitle(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank()) return ""
        return t.replace(Regex("""(?i)\s*\(\d{4}\)\s*$"""), "")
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
        if (qTokens.isEmpty() || cTokens.isEmpty()) return cNorm.contains(qNorm)
        return qTokens.intersect(cTokens).size.toFloat() / qTokens.size.toFloat() >= 0.75f
    }

    private suspend fun resolveHdHub4u(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String?
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = HelperCloudStreamExtractor.getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl")
        val targetSeasonRegex = Regex("""(?i)(?:Season\s*0*|S0*|-season-0*)$season\b""")
        val cleanTitle = cleanSearchTitle(title)
        val cleanTitleToken = cleanTitle.takeIf { it.length >= 3 }

        suspend fun searchPingora(query: String, requireTitleMatch: Boolean): List<String> {
            val queryBy = if (requireTitleMatch) "post_title" else "post_title%2Ccategory%2Cstars%2Cdirector%2Cimdb_id"
            val searchUrl = "https://search.pingora.fyi/collections/post/documents/search?q=${
                URLEncoder.encode(query, "UTF-8")
            }&query_by=$queryBy&query_by_weights=4%2C2%2C2%2C2%2C4&sort_by=sort_by_date%3Adesc&limit=30&highlight_fields=none&use_cache=true&page=1"
            val jsonStr = HelperCloudStreamExtractor.httpGet(searchUrl, "$base/", mapOf("Accept" to "application/json"), base) ?: return emptyList()
            val hits = runCatching { JSONObject(jsonStr).optJSONArray("hits") }.getOrNull() ?: return emptyList()
            val seasonMatched = mutableListOf<Pair<Int, String>>()
            val others = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                val postTitle = docObj.optString("post_title").orEmpty()
                val hitImdb = docObj.optString("imdb_id").trim()
                if (!requireTitleMatch) {
                    if (hitImdb.isNotBlank() && !hitImdb.equals(imdbId, true)) continue
                } else {
                    if (hitImdb.isNotBlank() && !hitImdb.equals(imdbId, true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                    if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                }
                val rawPerm = docObj.optString("permalink").orEmpty()
                if (rawPerm.isBlank()) continue
                val path = runCatching { URI(rawPerm).rawPath.trimStart('/') }.getOrDefault(rawPerm.trimStart('/'))
                val rewritten = "$base/$path"
                val titleScore = if (cleanTitleToken != null && postTitle.contains(cleanTitleToken, true)) 1 else 0
                if (type == "tv" && (targetSeasonRegex.containsMatchIn(postTitle) || targetSeasonRegex.containsMatchIn(rawPerm))) {
                    if (seasonMatched.none { it.second == rewritten }) seasonMatched += titleScore to rewritten
                } else {
                    if (others.none { it.second == rewritten }) others += titleScore to rewritten
                }
            }
            return (if (type == "tv" && seasonMatched.isNotEmpty()) seasonMatched else seasonMatched + others)
                .sortedByDescending { it.first }.map { it.second }
        }

        val epRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*0*$episode\b""")
        val anyEpRegex = Regex("""(?i)\b(?:EPiSODE|EP|E)[-_\s.:]*\d+\b""")

        suspend fun collectLinks(permalinks: List<String>, requireTitleCheck: Boolean): List<String> {
            val hrefs = mutableListOf<String>()
            for (postUrl in permalinks.take(4)) {
                val html = HelperCloudStreamExtractor.httpGet(postUrl, "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1.page-title, h2.kno-ecr-pt")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                if (type == "movie") {
                    doc.select("main.page-body a[href], .kp-header a[href], .kp-hc a[href], section.left-wrapper a[href], div.mod a[data-wpel-link=external][href], .entry-content a[href]")
                        .map { it.attr("abs:href") }.filter { isSupportedHost(it) }
                        .forEach { if (it !in hrefs) hrefs += it }
                } else {
                    if (!targetSeasonRegex.containsMatchIn(pageTitle)) continue
                    val node: Element? = doc.select("h3, h4, h5, p").firstOrNull { epRegex.containsMatchIn(it.text()) }
                    if (node != null) {
                        node.select("a[href]").map { it.attr("abs:href") }.filter { isSupportedHost(it) }.forEach { if (it !in hrefs) hrefs += it }
                        var sib = node.nextElementSibling()
                        var steps = 0
                        while (sib != null && steps < 8) {
                            val txt = sib.text()
                            if (sib.tagName() == "hr" || (anyEpRegex.containsMatchIn(txt) && !epRegex.containsMatchIn(txt))) break
                            sib.select("a[href]").map { it.attr("abs:href") }.filter { isSupportedHost(it) }.forEach { if (it !in hrefs) hrefs += it }
                            sib = sib.nextElementSibling()
                            steps++
                        }
                    }
                }
                if (hrefs.size >= 10) break
            }
            return hrefs
        }

        val imdbPerms = searchPingora(imdbId, false)
        var candidateHrefs = if (imdbPerms.isNotEmpty()) collectLinks(imdbPerms, false) else emptyList()
        if (candidateHrefs.isEmpty() && cleanTitle.length >= 2) {
            val titlePerms = searchPingora(cleanTitle, true)
            if (titlePerms.isNotEmpty()) candidateHrefs = collectLinks(titlePerms, true)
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
            async { kotlinx.coroutines.withTimeoutOrNull(20000L) { HelperCloudStreamExtractor.extractAny("HDHub4u", link, base) }.orEmpty() }
        }.awaitAll().flatten()
    }

    private suspend fun resolveMoviesDrive(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String?
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = HelperCloudStreamExtractor.getDynamicBaseUrl("moviesdrive", "https://new5.moviesdrive.cyou")
        val cleanTitle = cleanSearchTitle(title)
        val titleClean = title?.trim().orEmpty()

        suspend fun search(query: String, requireTitleMatch: Boolean): List<String> {
            val raw = HelperCloudStreamExtractor.httpGet("$base/search.php?q=${URLEncoder.encode(query, "UTF-8")}", "$base/") ?: return emptyList()
            val hits = runCatching { JSONObject(raw).optJSONArray("hits") }.getOrNull() ?: return emptyList()
            val scored = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                val docImdb = docObj.optString("imdb_id").trim()
                val postTitle = docObj.optString("post_title")
                if (!requireTitleMatch) {
                    if (!docImdb.equals(imdbId, true)) continue
                } else {
                    if (docImdb.isNotBlank() && !docImdb.equals(imdbId, true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                    if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                }
                val perm = docObj.optString("permalink")
                if (perm.isBlank()) continue
                val full = if (perm.startsWith("http")) perm else "$base/${perm.trimStart('/')}"
                var score = 0
                if (titleClean.isNotBlank() && postTitle.contains(titleClean, true)) score += 10
                if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, true)) score += 8
                if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                if (scored.none { it.second == full }) scored += score to full
            }
            return scored.sortedByDescending { it.first }.map { it.second }
        }

        suspend fun collect(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val links = mutableListOf<String>()
            for (postUrl in posts.take(3)) {
                val html = HelperCloudStreamExtractor.httpGet(postUrl, "$base/") ?: continue
                val doc = Jsoup.parse(html, postUrl)
                val pageTitle = doc.selectFirst("h1, h2")?.text().orEmpty() + " " + doc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                if (type == "movie") {
                    val pages = doc.select("h5 > a[href]").map { it.attr("abs:href") }.distinct().take(4)
                    links += pages.map { pUrl -> async { extractMdriveHostLinks(pUrl, postUrl) } }.awaitAll().flatten()
                } else {
                    val sPad = season.toString().padStart(2, '0')
                    val ePad = episode.toString().padStart(2, '0')
                    val sRegex = Regex("""(?i)(?:Season\s*0*$season|S$sPad)\b""")
                    val eRegex = Regex("""(?i)\bEp(?:isode)?\s*(?:0*$episode|$ePad)\b""")
                    val anyEpRegex = Regex("""(?i)\bEp(?:isode)?\s*\d+\b""")
                    for (entry in doc.select("h5").filter { sRegex.containsMatchIn(it.text()) }.take(4)) {
                        var seasonPageUrl = entry.nextElementSibling()?.selectFirst("a[href]")?.attr("abs:href") ?: continue
                        if (seasonPageUrl.contains("hubcloud.ist", true)) {
                            val latestHc = HelperCloudStreamExtractor.getDynamicBaseUrl("hubcloud", "https://hubcloud.mov")
                            seasonPageUrl = seasonPageUrl.replaceFirst(Regex("""(?i)https?://[^/]+"""), latestHc)
                        }
                        val sHtml = HelperCloudStreamExtractor.httpGet(seasonPageUrl, postUrl) ?: continue
                        val epHeader = Jsoup.parse(sHtml, seasonPageUrl).select("h5").firstOrNull { eRegex.containsMatchIn(it.text()) }
                        var sib = epHeader?.nextElementSibling()
                        var count = 0
                        while (sib != null && count < 6) {
                            val sibText = sib.text()
                            if (anyEpRegex.containsMatchIn(sibText) || Regex("""(?i)\bSeason\s*\d+\b""").containsMatchIn(sibText)) break
                            sib.select("a[href]").map { it.attr("abs:href") }.filter { isSupportedHost(it) }.forEach { if (it !in links) links += it }
                            sib = sib.nextElementSibling()
                            count++
                        }
                    }
                }
                if (links.size >= 8) break
            }
            return links
        }

        val posts = search(imdbId, false)
        var hosts = if (posts.isNotEmpty()) collect(posts, false) else emptyList()
        if (hosts.isEmpty() && cleanTitle.length >= 2) {
            val titlePosts = search(cleanTitle, true)
            if (titlePosts.isNotEmpty()) hosts = collect(titlePosts, true)
        }
        hosts.distinct().take(8).map { link ->
            async { kotlinx.coroutines.withTimeoutOrNull(20000L) { HelperCloudStreamExtractor.extractAny("MoviesDrive", link, base) }.orEmpty() }
        }.awaitAll().flatten()
    }

    private suspend fun extractMdriveHostLinks(pageUrl: String, referer: String): List<String> {
        val html = HelperCloudStreamExtractor.httpGet(pageUrl, referer) ?: return emptyList()
        return Jsoup.parse(html, pageUrl).select("a[href]").map { it.attr("abs:href") }.filter { href ->
            val l = href.lowercase()
            l.contains("hubcloud.") || l.contains("gdflix.") || l.contains("gdlink.")
        }.distinct()
    }

    private suspend fun resolveBollyflix(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String?
    ): List<ExtractedVideoLink> = coroutineScope {
        val base = HelperCloudStreamExtractor.getDynamicBaseUrl("bollyflix", "https://new1.bollyflix.tours")
        val cleanTitle = cleanSearchTitle(title)
        val resRegex = if (type == "movie") Regex("""(?i).*(480p|720p|1080p|2160p).*""") else Regex("""(?i).*(?:Season\s*0*$season|S0*$season)\b.*(480p|720p|1080p|2160p).*""")
        val epRegex = Regex("""(?i)\b(?:Episode|Ep|E)\s*:?-?\s*0*$episode\b""")

        suspend fun search(query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            // WordPress ?s= works cleanly for spaces, hyphens, and symbols whereas /search/<query>/ often returns 0 hits
            suspend fun parseSearchHtml(url: String): List<String> {
                val html = kotlinx.coroutines.withTimeoutOrNull(12000L) {
                    HelperCloudStreamExtractor.httpGet(url, "$base/")
                } ?: return emptyList()
                val doc = Jsoup.parse(html, base)
                return doc.select("div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]")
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
                // WP REST API JSON fallback when HTML search wrapper filters out results
                val wpRaw = kotlinx.coroutines.withTimeoutOrNull(9000L) {
                    HelperCloudStreamExtractor.httpGet("$base/wp-json/wp/v2/posts?search=$enc&per_page=8&_fields=link,title", "$base/")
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
            val sorted = candidates.sortedByDescending { u ->
                var s = 0
                if (u.contains("dual", true) || u.contains("hindi", true)) s += 2
                if (type == "tv" && Regex("""(?i)(?:season[-_\s]*0*$season|s0*$season)""").containsMatchIn(u)) s += 3
                s
            }.take(3)
            HelperLogBuffer.info("Bollyflix", "Search '$query' -> ${sorted.size} post(s)")
            return sorted
        }

        suspend fun collect(posts: List<String>, requireTitleCheck: Boolean): List<String> {
            val links = mutableListOf<String>()
            for (postUrl in posts) {
                val postHtml = kotlinx.coroutines.withTimeoutOrNull(14000L) { HelperCloudStreamExtractor.httpGet(postUrl, "$base/") } ?: continue
                val postDoc = Jsoup.parse(postHtml, postUrl)
                val pageTitle = postDoc.selectFirst("h1")?.text().orEmpty() + " " + postDoc.title()
                if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                val tags = "div.thecontent h5, div.thecontent h4, div.post-single-content h5, div.post-single-content h4, div.entry-content h5, div.entry-content h4, article h5, article h4"
                val entries = postDoc.select(tags).filter {
                    val t = it.text()
                    resRegex.matches(t) && !t.contains("Download", true) && !t.contains("Trailer", true)
                }.take(4)
                val resolved = entries.map { entry ->
                    async {
                        kotlinx.coroutines.withTimeoutOrNull(14000L) {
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
                            var targetHref = href ?: return@withTimeoutOrNull null
                            if (!targetHref.contains("fastdlserver", true) && targetHref.contains("?id=")) {
                                val token = targetHref.substringAfter("id=")
                                val sidex = HelperCloudStreamExtractor.httpGet("https://web.sidexfee.com/?id=$token")
                                val encoded = sidex?.substringAfter("\"link\":\"", "")?.substringBefore("\"", "")
                                if (!encoded.isNullOrBlank()) {
                                    val decoded = HelperCloudStreamExtractor.b64Decode(encoded)
                                    if (decoded.startsWith("http")) targetHref = decoded
                                }
                            }
                            if (type == "movie") targetHref
                            else {
                                val epHtml = HelperCloudStreamExtractor.httpGet(targetHref, postUrl) ?: return@withTimeoutOrNull null
                                val epDoc = Jsoup.parse(epHtml, targetHref)
                                epDoc.select("article h3 a[href], div.entry-content a[href], h3 a[href], h4 a[href], p a[href], a[href]")
                                    .firstOrNull { epRegex.containsMatchIn(it.text()) }?.attr("abs:href")
                                    ?: if (episode >= 1) {
                                        epDoc.select("h3 > a[href], article h3 a[href]")
                                            .filter { !it.text().contains("Zip", true) }
                                            .getOrNull(episode - 1)?.attr("abs:href")
                                    } else null
                            }
                        }
                    }
                }.awaitAll().filterNotNull()
                resolved.forEach { if (it !in links) links += it }
                if (links.isNotEmpty()) break
            }
            return links
        }

        var streamLinks = collect(search(imdbId, false), false)
        if (streamLinks.isEmpty() && cleanTitle.length >= 2) streamLinks = collect(search(cleanTitle, true), true)
        HelperLogBuffer.info("Bollyflix", "Extracting ${streamLinks.size} host link(s)")
        streamLinks.distinct().take(4).map { link ->
            async { kotlinx.coroutines.withTimeoutOrNull(20000L) { HelperCloudStreamExtractor.extractAny("Bollyflix", link, base) }.orEmpty() }
        }.awaitAll().flatten()
    }

    private suspend fun resolveRogOrVega(
        imdbId: String,
        type: String,
        season: Int,
        episode: Int,
        title: String?
    ): List<ExtractedVideoLink> = coroutineScope {
        val rogBase = HelperCloudStreamExtractor.getDynamicBaseUrl("rogmovies", "https://rogmovies.beauty")
        val vegaFallback = "https://1vegamovies.shop"
        val vegaBase = HelperCloudStreamExtractor.getDynamicBaseUrl("vegamovies", vegaFallback)
        val titleClean = title?.trim().orEmpty()
        val cleanTitle = cleanSearchTitle(title)

        suspend fun searchDomain(api: String, query: String, requireTitleMatch: Boolean): List<String> {
            val enc = URLEncoder.encode(query, "UTF-8")
            val raw = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                HelperCloudStreamExtractor.httpGet("$api/search.php?q=$enc&page=1", "$api/")
            }
            val hits = raw?.let { runCatching { JSONObject(it).optJSONArray("hits") }.getOrNull() }
            if (hits != null && hits.length() > 0) {
                val scored = mutableListOf<Pair<Int, String>>()
                for (i in 0 until hits.length()) {
                    val docObj = hits.optJSONObject(i)?.optJSONObject("document") ?: continue
                    val docImdb = docObj.optString("imdb_id").trim()
                    val postTitle = docObj.optString("post_title")
                    if (!requireTitleMatch) {
                        if (docImdb.isNotBlank() && !docImdb.equals(imdbId, true)) continue
                    } else {
                        if (docImdb.isNotBlank() && !docImdb.equals(imdbId, true) && !titlesLooselyMatch(postTitle, cleanTitle)) continue
                        if (!titlesLooselyMatch(postTitle, cleanTitle)) continue
                    }
                    val perm = docObj.optString("permalink").orEmpty()
                    if (perm.isBlank()) continue
                    val full = if (perm.startsWith("http")) perm else "$api/${perm.trimStart('/')}"
                    var score = 0
                    if (titleClean.isNotBlank() && postTitle.contains(titleClean, true)) score += 10
                    if (cleanTitle.isNotBlank() && postTitle.contains(cleanTitle, true)) score += 8
                    if (type == "tv" && Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""").containsMatchIn(postTitle)) score += 6
                    if (scored.none { it.second == full }) scored += score to full
                }
                if (scored.isNotEmpty()) return scored.sortedByDescending { it.first }.map { it.second }.take(3)
            }
            // Fallback to WordPress ?s= HTML search if Typesense search.php returned nothing
            val html = kotlinx.coroutines.withTimeoutOrNull(8000L) {
                HelperCloudStreamExtractor.httpGet("$api/?s=$enc", "$api/")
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

        suspend fun resolveAcrossDomains(query: String, requireTitleMatch: Boolean): Pair<String, List<String>> {
            val domainResults = domains.map { d -> async { d to searchDomain(d, query, requireTitleMatch) } }.awaitAll().filter { it.second.isNotEmpty() }
            if (domainResults.isEmpty()) return rogBase to emptyList()
            var activeBase = rogBase
            val resolvedTargets = mutableListOf<String>()
            for ((domainBase, postUrls) in domainResults) {
                for (postUrl in postUrls) {
                    val html = HelperCloudStreamExtractor.httpGet(postUrl, "$domainBase/") ?: continue
                    val doc = Jsoup.parse(html, postUrl)
                    val postImdb = doc.selectFirst("a[href*=\"imdb\"]")?.attr("href")?.substringAfter("title/", "")?.substringBefore("/", "").orEmpty()
                    val pageTitle = doc.selectFirst("h1, h3")?.text().orEmpty() + " " + doc.title()
                    if (!requireTitleMatch) {
                        if (postImdb.isNotBlank() && !postImdb.equals(imdbId, true)) continue
                        if (postImdb.isBlank() && cleanTitle.isNotBlank() && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                    } else {
                        if (postImdb.isNotBlank() && !postImdb.equals(imdbId, true) && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                        if (postImdb.isBlank() && !titlesLooselyMatch(pageTitle, cleanTitle)) continue
                    }
                    activeBase = domainBase
                    if (type == "movie") {
                        doc.select("button.dwd-button").take(4).forEach { btn ->
                            val link = btn.parent()?.attr("abs:href").orEmpty()
                            if (link.startsWith("http") && link !in resolvedTargets) resolvedTargets += link
                        }
                        if (resolvedTargets.isEmpty()) {
                            doc.select("a[href*='nexdrive.'], a[href*='vcloud.'], a[href*='hubcloud.'], a[href*='gdflix.']").take(4).forEach { a ->
                                val link = a.attr("abs:href")
                                if (link.startsWith("http") && link !in resolvedTargets) resolvedTargets += link
                            }
                        }
                    } else {
                        val sRegex = Regex("""(?i)(?:Season\s*0*$season|S0*$season)\b""")
                        val epRegex = Regex("""(?i)\b(?:Episodes?|Ep|E)\s*:?-?\s*0*$episode\b""")
                        for (h in doc.select("h5, h4, h3").filter { sRegex.containsMatchIn(it.text()) }.take(3)) {
                            val epPageUrl = h.selectFirst("a[href]")?.attr("abs:href")
                                ?: h.nextElementSibling()?.selectFirst("a[href]")?.attr("abs:href")
                                ?: h.nextElementSibling()?.nextElementSibling()?.selectFirst("a[href]")?.attr("abs:href")
                                ?: continue
                            val epHtml = HelperCloudStreamExtractor.httpGet(epPageUrl, postUrl) ?: continue
                            val epDoc = Jsoup.parse(epHtml, epPageUrl)
                            val epHeader = epDoc.select("h5, h4, h3, p").firstOrNull { epRegex.containsMatchIn(it.text()) }
                            if (epHeader != null) {
                                epHeader.select("a[href]").forEach { a ->
                                    val link = a.attr("abs:href")
                                    if (link.startsWith("http") && link !in resolvedTargets) resolvedTargets += link
                                }
                                var sib = epHeader.nextElementSibling()
                                var steps = 0
                                while (sib != null && steps < 3) {
                                    if (sib.tagName().matches(Regex("h[2-5]"))) break
                                    sib.select("a[href]").forEach { a ->
                                        val link = a.attr("abs:href")
                                        if (link.startsWith("http") && link !in resolvedTargets) resolvedTargets += link
                                    }
                                    sib = sib.nextElementSibling()
                                    steps++
                                }
                            } else if (episode >= 1) {
                                val idxLink = epDoc.select("p > a[href*='vcloud'], p > a[href*='hubcloud'], h3 > a[href], h4 > a[href]")
                                    .filter { !it.text().contains("Zip", true) }
                                    .getOrNull(episode - 1)?.attr("abs:href")
                                if (!idxLink.isNullOrBlank() && idxLink.startsWith("http") && idxLink !in resolvedTargets) resolvedTargets += idxLink
                            }
                        }
                    }
                    if (resolvedTargets.isNotEmpty()) break
                }
                if (resolvedTargets.isNotEmpty()) break
            }
            HelperLogBuffer.info("RogMovies", "Resolved ${resolvedTargets.size} download target(s) for '$query'")
            return activeBase to resolvedTargets
        }

        var (activeBase, resolvedTargets) = resolveAcrossDomains(imdbId, false)
        if (resolvedTargets.isEmpty() && cleanTitle.length >= 2) {
            val fb = resolveAcrossDomains(cleanTitle, true)
            activeBase = fb.first
            resolvedTargets = fb.second
        }
        resolvedTargets.distinct().take(4).map { link ->
            async { kotlinx.coroutines.withTimeoutOrNull(20000L) { HelperCloudStreamExtractor.extractAny("RogMovies", link, activeBase) }.orEmpty() }
        }.awaitAll().flatten()
    }

    private suspend fun buildResult(
        serverId: String,
        tmdbId: Int,
        targetType: String,
        season: Int,
        episode: Int,
        title: String,
        imdbId: String,
        links: List<ExtractedVideoLink>
    ): HelperStreamResult? = coroutineScope {
        val valid = links.filter { it.url.startsWith("http") }.distinctBy { it.url }
        if (valid.isEmpty()) return@coroutineScope null
        val preSorted = valid.sortedWith(compareByDescending<ExtractedVideoLink> { it.resolutionNum }.thenBy { hostPriority(it) })
        val playable = HelperCloudStreamExtractor.filterPlayable(preSorted)
        if (playable.isEmpty()) return@coroutineScope null

        // Prioritize browser-compatible HLS & MP4 containers first, then seekability & speed
        val sorted = playable.sortedWith(
            compareBy<ExtractedVideoLink> { formatPriority(it.format) }
                .thenByDescending { it.resolutionNum }
                .thenBy { if (it.isSeekable) 0 else 1 }
                .thenBy { hostPriority(it) }
                .thenBy { it.responseMs }
        )

        val subsDeferred = async {
            runCatching { HelperTmdbClient.fetchOpenSubtitlesByTmdb(tmdbId, targetType, season, episode, imdbId) }.getOrDefault(emptyList())
        }

        val usedLabels = mutableMapOf<String, Int>()
        val streams = sorted.map { link ->
            val mirrorTag = mirrorShortTag(link)
            val baseQual = if (sorted.count { it.qualityLabel == link.qualityLabel } > 1 && mirrorTag.isNotBlank()) "${link.qualityLabel} · $mirrorTag" else link.qualityLabel
            val count = (usedLabels[baseQual] ?: 0) + 1
            usedLabels[baseQual] = count
            val qualTag = if (count > 1) "$baseQual #$count" else baseQual
            val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dlFileName = "${safeName}_${link.resolutionNum}p.${if (link.format == "hls") "mp4" else link.format}"
            HelperStream(qualTag, link.resolutionNum, link.format, null, null, null, link.url, link.url, dlFileName, link.headers)
        }

        val primary = streams.first()
        val subs = kotlinx.coroutines.withTimeoutOrNull(2500L) { subsDeferred.await() }.orEmpty()
        HelperStreamResult(
            success = true,
            server = serverId,
            title = title,
            streamUrl = primary.streamUrl,
            downloadUrl = primary.downloadUrl,
            downloadFileName = primary.downloadFileName,
            quality = primary.quality,
            format = primary.format,
            streams = streams,
            subtitles = subs,
            headers = primary.headers,
            referer = primary.headers["Referer"].orEmpty()
        )
    }

    private fun formatPriority(format: String): Int = when (format.lowercase()) {
        "hls" -> 0
        "mp4" -> 1
        "mkv" -> 2
        else -> 3
    }

    private fun mirrorShortTag(link: ExtractedVideoLink): String {
        val u = link.url.lowercase()
        val l = link.label.lowercase()
        return when {
            link.format == "hls" -> "HLS"
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") -> "R2"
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
            u.contains("r2.dev") || u.contains("r2.cloudflarestorage.com") -> 1
            u.contains("pixeldrain") || l.contains("pixeldrain") -> 2
            l.contains("fsl") || l.contains("direct") -> 3
            u.contains("googleusercontent") || l.contains("google cdn") -> 4
            l.contains("10gbps") -> 4
            else -> 5
        }
    }

    private fun isSupportedHost(url: String): Boolean {
        val l = url.lowercase()
        return l.contains("hubcloud.") || l.contains("vcloud.") || l.contains("hubdrive.") ||
            l.contains("hblinks.") || l.contains("gdflix.") || l.contains("gdlink.") ||
            l.contains("fastdlserver.") || l.contains("nexdrive.") || l.contains("fastdl.") ||
            l.contains("hdstream4u.") || l.contains("vidhide") || l.contains("streamtape.") || l.contains("greenmount") ||
            l.contains("greenmotors") || l.contains("gadgetweb") || l.contains("hubcdn.") ||
            l.contains("techyboy") || l.contains("cryptoinsights")
    }
}
