package com.nyyrox.aniverse.data.movie

import com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object CricketRepository {

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

    private val client by lazy {
        ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    data class CricketBatterRow(
        val name: String,
        val runs: Int,
        val balls: Int,
        val fours: Int,
        val sixes: Int,
        val strikeRate: String,
        val outDesc: String,
        val isStriker: Boolean = false
    )

    data class CricketBowlerRow(
        val name: String,
        val overs: String,
        val maidens: Int,
        val runs: Int,
        val wickets: Int,
        val economy: String
    )

    data class CricketInningsCard(
        val inningsId: Int,
        val teamName: String,
        val shortName: String,
        val score: Int,
        val wickets: Int,
        val overs: String,
        val runRate: String,
        val batters: List<CricketBatterRow>,
        val bowlers: List<CricketBowlerRow>
    )

    data class CricketMatchSummary(
        val matchId: String,
        val seriesName: String,
        val matchDesc: String,
        val matchFormat: String,
        val state: String,
        val status: String,
        val team1Name: String,
        val team1Short: String,
        val team1Score: String,
        val team2Name: String,
        val team2Short: String,
        val team2Score: String,
        val currentRunRate: String = "",
        val recentOvers: String = "",
        val isLive: Boolean = false,
        val isIndia: Boolean = false
    )

    data class CricketMatchDetail(
        val summary: CricketMatchSummary,
        val striker: CricketBatterRow? = null,
        val nonStriker: CricketBatterRow? = null,
        val bowler: CricketBowlerRow? = null,
        val innings: List<CricketInningsCard> = emptyList(),
        val commentary: List<String> = emptyList()
    )

    data class CricketLiveChannel(
        val title: String,
        val group: String,
        val logoUrl: String,
        val streamUrl: String
    )

    private fun httpGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull()
    }

    suspend fun fetchLiveCricketMatches(): List<CricketMatchSummary> = withContext(Dispatchers.IO) {
        val html = httpGet("https://www.cricbuzz.com/cricket-match/live-scores") ?: return@withContext emptyList()
        val matchRegex = Regex("""/live-cricket-scores/(\d+)/([a-z0-9\-]+)""")
        val ids = linkedMapOf<String, String>()
        for (m in matchRegex.findAll(html)) {
            val id = m.groupValues[1]
            val slug = m.groupValues[2]
            if (!ids.containsKey(id)) ids[id] = slug
            if (ids.size >= 14) break
        }
        val list = coroutineScope {
            ids.keys.map { id ->
                async { fetchMatchSummary(id) }
            }.awaitAll().filterNotNull()
        }
        list.sortedWith(
            compareByDescending<CricketMatchSummary> { it.isLive }
                .thenByDescending { it.isIndia }
        )
    }

    private fun fetchMatchSummary(matchId: String): CricketMatchSummary? {
        val raw = httpGet("https://www.cricbuzz.com/api/mcenter/comm/$matchId") ?: return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val hdr = json.optJSONObject("matchHeader") ?: return null
        val mini = json.optJSONObject("miniscore")
        val state = hdr.optString("state")
        val status = mini?.optString("status").orEmpty().ifBlank { hdr.optString("status") }
        val series = hdr.optString("seriesName").ifBlank { hdr.optString("matchType") }
        val desc = hdr.optString("matchDescription")
        val fmt = hdr.optString("matchFormat")
        val t1Obj = hdr.optJSONObject("team1")
        val t2Obj = hdr.optJSONObject("team2")
        val t1Name = t1Obj?.optString("name").orEmpty().ifBlank { "Team 1" }
        val t1Short = t1Obj?.optString("shortName").orEmpty().ifBlank { t1Name.take(3).uppercase() }
        val t2Name = t2Obj?.optString("name").orEmpty().ifBlank { "Team 2" }
        val t2Short = t2Obj?.optString("shortName").orEmpty().ifBlank { t2Name.take(3).uppercase() }

        val batTeam = mini?.optJSONObject("batTeam")
        val batId = batTeam?.optInt("teamId", -1) ?: -1
        val batScoreStr = if (batTeam != null) {
            val s = batTeam.optInt("teamScore", 0)
            val w = batTeam.optInt("teamWkts", 0)
            val ov = mini.optDouble("overs", 0.0)
            val ovStr = if (ov > 0.0) " (${ov})" else ""
            "$s/$w$ovStr"
        } else ""

        val t1Id = t1Obj?.optInt("id", -2) ?: -2
        val t2Id = t2Obj?.optInt("id", -3) ?: -3
        val t1Score = if (batId == t1Id) batScoreStr else ""
        val t2Score = if (batId == t2Id) batScoreStr else ""
        val isLive = state.contains("Progress", ignoreCase = true) || state.contains("Live", ignoreCase = true) || state.contains("Break", ignoreCase = true)
        val isIndia = t1Short.startsWith("IND", true) || t2Short.startsWith("IND", true) ||
            t1Name.contains("India", true) || t2Name.contains("India", true) ||
            series.contains("India", true) || series.contains("IPL", true)

        return CricketMatchSummary(
            matchId = matchId,
            seriesName = series,
            matchDesc = desc,
            matchFormat = fmt,
            state = state,
            status = status,
            team1Name = t1Name,
            team1Short = t1Short,
            team1Score = t1Score,
            team2Name = t2Name,
            team2Short = t2Short,
            team2Score = t2Score,
            currentRunRate = mini?.optDouble("currentRunRate", 0.0)?.takeIf { it > 0.0 }?.let { "%.2f".format(it) }.orEmpty(),
            recentOvers = mini?.optString("recentOvsStats").orEmpty(),
            isLive = isLive,
            isIndia = isIndia
        )
    }

    suspend fun fetchMatchDetail(matchId: String): CricketMatchDetail? = withContext(Dispatchers.IO) {
        coroutineScope {
            val commDef = async { httpGet("https://www.cricbuzz.com/api/mcenter/comm/$matchId") }
            val scDef = async { httpGet("https://www.cricbuzz.com/api/mcenter/scorecard/$matchId") }

            val commRaw = commDef.await() ?: return@coroutineScope null
            val commJson = runCatching { JSONObject(commRaw) }.getOrNull() ?: return@coroutineScope null
            val summary = fetchMatchSummaryFromJson(matchId, commJson) ?: return@coroutineScope null
            val mini = commJson.optJSONObject("miniscore")

            fun parseMiniBatter(obj: JSONObject?, striker: Boolean): CricketBatterRow? {
                if (obj == null) return null
                val name = obj.optString("name")
                if (name.isBlank()) return null
                return CricketBatterRow(
                    name = name,
                    runs = obj.optInt("runs", 0),
                    balls = obj.optInt("balls", 0),
                    fours = obj.optInt("fours", 0),
                    sixes = obj.optInt("sixes", 0),
                    strikeRate = obj.optString("strikeRate"),
                    outDesc = "not out",
                    isStriker = striker
                )
            }

            val bowlerObj = mini?.optJSONObject("bowlerStriker")
            val curBowler = if (bowlerObj != null && bowlerObj.optString("name").isNotBlank()) {
                CricketBowlerRow(
                    name = bowlerObj.optString("name"),
                    overs = bowlerObj.optString("overs").ifBlank { bowlerObj.optDouble("overs", 0.0).toString() },
                    maidens = bowlerObj.optInt("maidens", 0),
                    runs = bowlerObj.optInt("runs", 0),
                    wickets = bowlerObj.optInt("wickets", 0),
                    economy = bowlerObj.optString("economy").ifBlank { bowlerObj.optDouble("economy", 0.0).toString() }
                )
            } else null

            val commLines = mutableListOf<String>()
            val commMap = commJson.optJSONObject("matchCommentary")
            if (commMap != null) {
                val keys = commMap.keys().asSequence().toList().sortedDescending().take(20)
                for (k in keys) {
                    val item = commMap.optJSONObject(k) ?: continue
                    val txt = item.optString("commText")
                        .replace(Regex("""<[^>]+>"""), "")
                        .replace(Regex("""\$\w+\$"""), "")
                        .trim()
                    if (txt.isNotBlank()) commLines.add(txt)
                }
            }

            val inningsList = mutableListOf<CricketInningsCard>()
            val scRaw = scDef.await()
            val scJson = scRaw?.let { runCatching { JSONObject(it) }.getOrNull() }
            val scArr = scJson?.optJSONArray("scoreCard")
            if (scArr != null) {
                for (i in 0 until scArr.length()) {
                    val inn = scArr.optJSONObject(i) ?: continue
                    val batTeam = inn.optJSONObject("batTeamDetails")
                    val scoreDetails = inn.optJSONObject("scoreDetails")
                    val battersObj = batTeam?.optJSONObject("batsmenData")
                    val batters = mutableListOf<CricketBatterRow>()
                    if (battersObj != null) {
                        for (bk in battersObj.keys()) {
                            val b = battersObj.optJSONObject(bk) ?: continue
                            val name = b.optString("batName")
                            if (name.isBlank()) continue
                            batters.add(
                                CricketBatterRow(
                                    name = name,
                                    runs = b.optInt("runs", 0),
                                    balls = b.optInt("balls", 0),
                                    fours = b.optInt("fours", 0),
                                    sixes = b.optInt("sixes", 0),
                                    strikeRate = b.optDouble("strikeRate", 0.0).let { "%.1f".format(it) },
                                    outDesc = b.optString("outDesc").ifBlank { "not out" }
                                )
                            )
                        }
                    }
                    val bowlTeam = inn.optJSONObject("bowlTeamDetails")
                    val bowlersObj = bowlTeam?.optJSONObject("bowlersData")
                    val bowlers = mutableListOf<CricketBowlerRow>()
                    if (bowlersObj != null) {
                        for (wk in bowlersObj.keys()) {
                            val bw = bowlersObj.optJSONObject(wk) ?: continue
                            val name = bw.optString("bowlName")
                            if (name.isBlank()) continue
                            bowlers.add(
                                CricketBowlerRow(
                                    name = name,
                                    overs = bw.optString("overs").ifBlank { bw.optDouble("overs", 0.0).toString() },
                                    maidens = bw.optInt("maidens", 0),
                                    runs = bw.optInt("runs", 0),
                                    wickets = bw.optInt("wickets", 0),
                                    economy = bw.optDouble("economy", 0.0).let { "%.2f".format(it) }
                                )
                            )
                        }
                    }
                    inningsList.add(
                        CricketInningsCard(
                            inningsId = inn.optInt("inningsId", i + 1),
                            teamName = batTeam?.optString("batTeamName").orEmpty(),
                            shortName = batTeam?.optString("batTeamShortName").orEmpty(),
                            score = scoreDetails?.optInt("runs", 0) ?: 0,
                            wickets = scoreDetails?.optInt("wickets", 0) ?: 0,
                            overs = scoreDetails?.optDouble("overs", 0.0)?.toString().orEmpty(),
                            runRate = scoreDetails?.optDouble("runRate", 0.0)?.let { "%.2f".format(it) }.orEmpty(),
                            batters = batters,
                            bowlers = bowlers
                        )
                    )
                }
            }

            CricketMatchDetail(
                summary = summary,
                striker = parseMiniBatter(mini?.optJSONObject("batsmanStriker"), true),
                nonStriker = parseMiniBatter(mini?.optJSONObject("batsmanNonStriker"), false),
                bowler = curBowler,
                innings = inningsList,
                commentary = commLines
            )
        }
    }

    private fun fetchMatchSummaryFromJson(matchId: String, json: JSONObject): CricketMatchSummary? {
        val hdr = json.optJSONObject("matchHeader") ?: return null
        val mini = json.optJSONObject("miniscore")
        val state = hdr.optString("state")
        val status = mini?.optString("status").orEmpty().ifBlank { hdr.optString("status") }
        val series = hdr.optString("seriesName").ifBlank { hdr.optString("matchType") }
        val desc = hdr.optString("matchDescription")
        val fmt = hdr.optString("matchFormat")
        val t1Obj = hdr.optJSONObject("team1")
        val t2Obj = hdr.optJSONObject("team2")
        val t1Name = t1Obj?.optString("name").orEmpty().ifBlank { "Team 1" }
        val t1Short = t1Obj?.optString("shortName").orEmpty().ifBlank { t1Name.take(3).uppercase() }
        val t2Name = t2Obj?.optString("name").orEmpty().ifBlank { "Team 2" }
        val t2Short = t2Obj?.optString("shortName").orEmpty().ifBlank { t2Name.take(3).uppercase() }
        val batTeam = mini?.optJSONObject("batTeam")
        val batId = batTeam?.optInt("teamId", -1) ?: -1
        val batScoreStr = if (batTeam != null) {
            val s = batTeam.optInt("teamScore", 0)
            val w = batTeam.optInt("teamWkts", 0)
            val ov = mini.optDouble("overs", 0.0)
            val ovStr = if (ov > 0.0) " ($ov)" else ""
            "$s/$w$ovStr"
        } else ""
        val t1Id = t1Obj?.optInt("id", -2) ?: -2
        val t2Id = t2Obj?.optInt("id", -3) ?: -3
        val isLive = state.contains("Progress", ignoreCase = true) || state.contains("Live", ignoreCase = true) || state.contains("Break", ignoreCase = true)
        val isIndia = t1Short.startsWith("IND", true) || t2Short.startsWith("IND", true) ||
            t1Name.contains("India", true) || t2Name.contains("India", true) ||
            series.contains("India", true) || series.contains("IPL", true)
        return CricketMatchSummary(
            matchId = matchId,
            seriesName = series,
            matchDesc = desc,
            matchFormat = fmt,
            state = state,
            status = status,
            team1Name = t1Name,
            team1Short = t1Short,
            team1Score = if (batId == t1Id) batScoreStr else "",
            team2Name = t2Name,
            team2Short = t2Short,
            team2Score = if (batId == t2Id) batScoreStr else "",
            currentRunRate = mini?.optDouble("currentRunRate", 0.0)?.takeIf { it > 0.0 }?.let { "%.2f".format(it) }.orEmpty(),
            recentOvers = mini?.optString("recentOvsStats").orEmpty(),
            isLive = isLive,
            isIndia = isIndia
        )
    }

    suspend fun fetchYouTubeHighlightSources(query: String): List<MovieBoxResolver.MovieBoxLiveSource> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val body = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20250101.00.00")
                    put("hl", "en")
                    put("gl", "US")
                })
            })
            put("query", clean)
        }.toString()
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
            .header("User-Agent", UA)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val raw = runCatching {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull() ?: return@withContext emptyList()
        val videoIds = Regex(""""videoId":"([a-zA-Z0-9_-]{11})"""")
            .findAll(raw)
            .map { it.groupValues[1] }
            .distinct()
            .take(3)
            .toList()
        if (videoIds.isEmpty()) return@withContext emptyList()
        val extracted = YouTubeTrailerExtractor.extractFirstPlayable(videoIds) ?: return@withContext emptyList()
        val out = mutableListOf<MovieBoxResolver.MovieBoxLiveSource>()
        if (extracted.variants.isNotEmpty()) {
            extracted.variants
                .filter { !it.isAdaptiveVideoOnly || !it.audioUrl.isNullOrBlank() || it.isHls }
                .sortedByDescending { it.height }
                .forEach { v ->
                    out.add(
                        MovieBoxResolver.MovieBoxLiveSource(
                            title = v.label.ifBlank { if (v.height > 0) "${v.height}p" else "Auto" },
                            url = v.streamUrl,
                            resolution = if (v.height > 0) "${v.height}" else "Auto",
                            format = if (v.isHls) "HLS" else "MP4",
                            audioUrl = v.audioUrl?.takeIf { it.isNotBlank() && v.isAdaptiveVideoOnly && !v.isHls },
                            userAgent = v.userAgent,
                            audioUserAgent = v.audioUserAgent.orEmpty(),
                            youtubeVideoId = extracted.videoId
                        )
                    )
                }
        }
        if (out.isEmpty()) {
            val fallback = extracted.progressiveFallback
            val url = fallback?.streamUrl ?: extracted.hlsUrl ?: extracted.streamUrl
            if (url.startsWith("http")) {
                val isAdaptive = fallback?.isAdaptiveVideoOnly ?: extracted.isAdaptiveVideoOnly
                val isHls = url.contains(".m3u8")
                out.add(
                    MovieBoxResolver.MovieBoxLiveSource(
                        title = fallback?.label ?: extracted.qualityLabel ?: "Auto",
                        url = url,
                        resolution = fallback?.height?.takeIf { it > 0 }?.toString() ?: "Auto",
                        format = if (isHls) "HLS" else "MP4",
                        audioUrl = (fallback?.audioUrl ?: extracted.audioUrl)?.takeIf { it.isNotBlank() && isAdaptive && !isHls },
                        userAgent = fallback?.userAgent ?: extracted.userAgent,
                        audioUserAgent = (fallback?.audioUserAgent ?: extracted.audioUserAgent).orEmpty(),
                        youtubeVideoId = extracted.videoId
                    )
                )
            }
        }
        out.distinctBy { "${it.url}|${it.audioUrl.orEmpty()}" }
    }

    suspend fun fetchLiveSportsChannels(): List<CricketLiveChannel> = withContext(Dispatchers.IO) {
        coroutineScope {
            val fancodeDef = async {
                httpGet("https://raw.githubusercontent.com/drmlive/fancode-live-events/main/fancode.json")
            }
            val freeTvInDef = async {
                httpGet("https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_india.m3u8")
            }
            val iptvSportsDef = async {
                httpGet("https://iptv-org.github.io/iptv/categories/sports.m3u")
            }

            val out = mutableListOf<CricketLiveChannel>()
            fancodeDef.await()?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching {
                    val arr = JSONObject(raw).optJSONArray("matches") ?: return@runCatching
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val status = m.optString("status")
                        if (!status.equals("LIVE", ignoreCase = true)) continue
                        val streamUrl = m.optString("adfree_url")
                            .ifBlank { m.optString("dai_url") }
                            .ifBlank { m.optString("stream_url") }
                            .trim()
                        if (!streamUrl.startsWith("http")) continue
                        val title = m.optString("title").ifBlank { m.optString("match_name") }.ifBlank { "Live Match" }
                        val group = m.optString("event_name").ifBlank { m.optString("event_category") }.ifBlank { "FanCode Live" }
                        val logo = m.optString("src").trim()
                        out.add(CricketLiveChannel(title, group, logo, streamUrl))
                    }
                }
            }
            freeTvInDef.await()?.takeIf { it.isNotBlank() }?.let {
                val indiaList = mutableListOf<CricketLiveChannel>()
                parseM3u(it, indiaList, defaultGroup = "India Live TV")
                out.addAll(indiaList.take(25))
            }
            iptvSportsDef.await()?.takeIf { it.isNotBlank() }?.let {
                val sportsList = mutableListOf<CricketLiveChannel>()
                parseM3u(it, sportsList, defaultGroup = "Sports Live")
                val prioritized = sportsList.sortedByDescending { ch ->
                    val low = ch.title.lowercase()
                    low.contains("cricket") || low.contains("willow") || low.contains("star") ||
                        low.contains("sony") || low.contains("ten") || low.contains("bein") ||
                        low.contains("5stars") || low.contains("alkass")
                }
                out.addAll(prioritized.take(35))
            }
            out.distinctBy { it.streamUrl }
        }
    }

    private fun parseM3u(raw: String, out: MutableList<CricketLiveChannel>, defaultGroup: String) {
        val lines = raw.lines()
        var pendingName = ""
        var pendingGroup = defaultGroup
        var pendingLogo = ""
        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("#EXTINF", ignoreCase = true)) {
                pendingName = t.substringAfterLast(",").trim()
                pendingGroup = Regex("""group-title="([^"]*)"""").find(t)?.groupValues?.get(1)?.ifBlank { defaultGroup } ?: defaultGroup
                pendingLogo = Regex("""tvg-logo="([^"]*)"""").find(t)?.groupValues?.get(1).orEmpty()
            } else if (t.startsWith("http") && pendingName.isNotBlank()) {
                val low = t.lowercase()
                val isWebPage = low.contains("youtube.com/") || low.contains("youtu.be/") ||
                    low.contains("twitch.tv/") || low.contains("dailymotion.com/")
                if (!isWebPage) {
                    out.add(CricketLiveChannel(pendingName, pendingGroup, pendingLogo, t))
                }
                pendingName = ""
            }
        }
    }
}
