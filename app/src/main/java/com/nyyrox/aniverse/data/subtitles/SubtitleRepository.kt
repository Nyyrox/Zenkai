package com.nyyrox.aniverse.data.subtitles

import android.content.Context
import com.nyyrox.aniverse.data.SubtitleCue
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SubtitleTrack(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val isDefault: Boolean = false,
    val source: String = "OpenSubtitles"
)

object SubtitleRepository {
    private const val TMDB_VERCEL_BASE = "https://zenkaii.pages.dev/api/tmdb"
    private const val BARRIER_TOKEN = "zenkai-barrier-apk-2026-v1"
    private const val OPENSUBTITLES_BASE = "https://opensubtitles-v3.strem.io/subtitles"

    fun extractSubtitlesFromPlayer(html: String, domain: String = "ravok.buzz"): List<SubtitleTrack> {
        val list = mutableListOf<SubtitleTrack>()
        val pjsRegex = Regex("""(?:playerjsSubtitle|Subtitle)s*=s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val pjsMatch = pjsRegex.find(html)
        if (pjsMatch != null) {
            val raw = pjsMatch.groupValues[1]
            val chunks = raw.split(",")
            for (chunk in chunks) {
                val m = Regex("""^[(.*?)]s*(https?://.+)""", RegexOption.IGNORE_CASE).find(chunk.trim())
                if (m != null) {
                    val label = m.groupValues[1].trim()
                    val url = m.groupValues[2].trim()
                    list.add(
                        SubtitleTrack(
                            id = "acdn_${list.size}",
                            label = label,
                            language = normalizeLanguage(label),
                            url = url,
                            source = "ACDN"
                        )
                    )
                }
            }
        }

        val trackRegex = Regex("""<track[^>]+>""", RegexOption.IGNORE_CASE)
        for (m in trackRegex.findAll(html)) {
            val tag = m.value
            val srcMatch = Regex("""src=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)
            val labelMatch = Regex("""label=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)
            val src = srcMatch?.groupValues?.get(1)
            val label = labelMatch?.groupValues?.get(1) ?: "English"
            if (!src.isNullOrBlank() && list.none { it.url == src }) {
                val fullUrl = if (src.startsWith("http")) src else "https://$domain${if (src.startsWith("/")) "" else "/"}$src"
                list.add(
                    SubtitleTrack(
                        id = "acdn_${list.size}",
                        label = label,
                        language = normalizeLanguage(label),
                        url = fullUrl,
                        source = "ACDN"
                    )
                )
            }
        }
        return list
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val imdbCache = ConcurrentHashMap<Int, String?>()
    private val imdbByTmdbCache = ConcurrentHashMap<String, String?>()
    private val subCache = ConcurrentHashMap<String, List<SubtitleTrack>>()

    private val languageMap = mapOf(
        "eng" to "English", "en" to "English", "en-us" to "English", "en-gb" to "English", "en_us" to "English", "en_gb" to "English", "english" to "English",
        "spa" to "Spanish", "es" to "Spanish", "es-la" to "Spanish", "es-419" to "Spanish", "esla" to "Spanish", "spanish" to "Spanish", "español" to "Spanish", "espanol" to "Spanish",
        "fre" to "French", "fra" to "French", "fr" to "French", "french" to "French", "français" to "French", "francais" to "French",
        "deu" to "German", "ger" to "German", "de" to "German", "german" to "German", "deutsch" to "German",
        "ita" to "Italian", "it" to "Italian", "italian" to "Italian", "italiano" to "Italian",
        "por" to "Portuguese", "pt" to "Portuguese", "portuguese" to "Portuguese", "português" to "Portuguese", "portugues" to "Portuguese",
        "pob" to "Portuguese (BR)", "pt-br" to "Portuguese (BR)", "ptbr" to "Portuguese (BR)", "portuguese (br)" to "Portuguese (BR)", "brazilian portuguese" to "Portuguese (BR)",
        "ara" to "Arabic", "ar" to "Arabic", "arabic" to "Arabic", "اَلْعَرَبِيَّةُ" to "Arabic", "العربية" to "Arabic",
        "rus" to "Russian", "ru" to "Russian", "russian" to "Russian", "русский" to "Russian",
        "hin" to "Hindi", "hi" to "Hindi", "hindi" to "Hindi", "हिन्दी" to "Hindi",
        "jpn" to "Japanese", "ja" to "Japanese", "japanese" to "Japanese", "日本語" to "Japanese",
        "chi" to "Chinese", "zho" to "Chinese", "zh" to "Chinese", "zh-cn" to "Chinese", "zh-tw" to "Chinese", "chinese" to "Chinese", "中文" to "Chinese",
        "ind" to "Indonesian", "id" to "Indonesian", "in_id" to "Indonesian", "in" to "Indonesian", "indonesian" to "Indonesian", "bahasa indonesia" to "Indonesian",
        "tha" to "Thai", "th" to "Thai", "thai" to "Thai", "ไทย" to "Thai",
        "vie" to "Vietnamese", "vi" to "Vietnamese", "vietnamese" to "Vietnamese", "tiếng việt" to "Vietnamese",
        "kor" to "Korean", "ko" to "Korean", "korean" to "Korean", "한국어" to "Korean",
        "tur" to "Turkish", "tr" to "Turkish", "turkish" to "Turkish", "türkçe" to "Turkish",
        "pol" to "Polish", "pl" to "Polish", "polish" to "Polish", "polski" to "Polish",
        "nld" to "Dutch", "dut" to "Dutch", "nl" to "Dutch", "dutch" to "Dutch", "nederlands" to "Dutch",
        "fil" to "Filipino", "tl" to "Filipino", "tgl" to "Filipino", "filipino" to "Filipino", "tagalog" to "Filipino",
        "ms" to "Malay", "msa" to "Malay", "may" to "Malay", "zsm" to "Malay", "malay" to "Malay", "bahasa melayu" to "Malay",
        "ben" to "Bengali", "bn" to "Bengali", "bengali" to "Bengali", "বাংলা" to "Bengali",
        "pan" to "Punjabi", "pa" to "Punjabi", "punjabi" to "Punjabi", "ਪੰਜਾਬੀ" to "Punjabi",
        "urd" to "Urdu", "ur" to "Urdu", "urdu" to "Urdu", "اردو" to "Urdu",
        "hau" to "Hausa", "ha" to "Hausa", "hausa" to "Hausa", "هَرْشٜن هَوْس" to "Hausa",
        "tam" to "Tamil", "ta" to "Tamil", "tamil" to "Tamil", "தமிழ்" to "Tamil",
        "tel" to "Telugu", "te" to "Telugu", "telugu" to "Telugu", "తెలుగు" to "Telugu",
        "mal" to "Malayalam", "ml" to "Malayalam", "malayalam" to "Malayalam",
        "swa" to "Swahili", "sw" to "Swahili", "swahili" to "Swahili", "kiswahili" to "Swahili",
        "gre" to "Greek", "ell" to "Greek", "el" to "Greek", "greek" to "Greek",
        "heb" to "Hebrew", "he" to "Hebrew", "iw" to "Hebrew", "hebrew" to "Hebrew",
        "swe" to "Swedish", "sv" to "Swedish", "swedish" to "Swedish",
        "nor" to "Norwegian", "no" to "Norwegian", "nb" to "Norwegian", "norwegian" to "Norwegian",
        "dan" to "Danish", "da" to "Danish", "danish" to "Danish",
        "fin" to "Finnish", "fi" to "Finnish", "finnish" to "Finnish",
        "rum" to "Romanian", "ron" to "Romanian", "ro" to "Romanian", "romanian" to "Romanian",
        "hun" to "Hungarian", "hu" to "Hungarian", "hungarian" to "Hungarian",
        "cze" to "Czech", "ces" to "Czech", "cs" to "Czech", "czech" to "Czech",
        "ukr" to "Ukrainian", "uk" to "Ukrainian", "ukrainian" to "Ukrainian",
        "per" to "Persian", "fas" to "Persian", "fa" to "Persian", "persian" to "Persian", "farsi" to "Persian"
    )

    fun normalizeLanguage(code: String): String {
        val rawTrim = code.trim()
        if (rawTrim.isBlank()) return "English"
        val lowerFull = rawTrim.lowercase(Locale.US)
        languageMap[lowerFull]?.let { return it }

        // Strip trailing descriptors such as "(SDH)", "[CC]", "- Forced", "(Latino)", etc.
        val stripped = rawTrim
            .replace(Regex("""\s*[\[(][^)\]]*[\])]"""), " ")
            .replace(Regex("""\s*[-–—:|].*$"""), "")
            .trim()
        val lowerStripped = stripped.lowercase(Locale.US)
        languageMap[lowerStripped]?.let { return it }

        // Prefix matching for locale variants (e.g. "en_US", "es-ES")
        if (lowerStripped.startsWith("en-") || lowerStripped.startsWith("en_")) return "English"
        if (lowerStripped.startsWith("es-") || lowerStripped.startsWith("es_") || lowerStripped.startsWith("spanish")) return "Spanish"
        if (lowerStripped.startsWith("pt-br") || lowerStripped.startsWith("pt_br")) return "Portuguese (BR)"
        if (lowerStripped.startsWith("pt-") || lowerStripped.startsWith("pt_") || lowerStripped.startsWith("portuguese")) return "Portuguese"
        if (lowerStripped.startsWith("fr-") || lowerStripped.startsWith("fr_") || lowerStripped.startsWith("french")) return "French"
        if (lowerStripped.startsWith("de-") || lowerStripped.startsWith("de_") || lowerStripped.startsWith("german")) return "German"
        if (lowerStripped.startsWith("ar-") || lowerStripped.startsWith("ar_") || lowerStripped.startsWith("arabic")) return "Arabic"
        if (lowerStripped.startsWith("zh-") || lowerStripped.startsWith("zh_") || lowerStripped.startsWith("chinese")) return "Chinese"
        if (lowerStripped.startsWith("ja-") || lowerStripped.startsWith("ja_") || lowerStripped.startsWith("japanese")) return "Japanese"
        if (lowerStripped.startsWith("hi-") || lowerStripped.startsWith("hi_") || lowerStripped.startsWith("hindi")) return "Hindi"

        val baseWord = stripped.split(Regex("""\s+""")).firstOrNull()?.lowercase(Locale.US)
        if (!baseWord.isNullOrBlank()) {
            languageMap[baseWord]?.let { return it }
        }

        return stripped.ifBlank { rawTrim }
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    private fun urlShortHash(url: String): String {
        return try {
            val md = java.security.MessageDigest.getInstance("MD5")
            val digest = md.digest(url.toByteArray(Charsets.UTF_8))
            digest.take(5).joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            url.hashCode().toUInt().toString(16)
        }
    }

    suspend fun resolveImdbIdForTmdb(tmdbId: Int, type: String): String? = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext null
        val t = if (type.equals("movie", ignoreCase = true)) "movie" else "tv"
        val cacheKey = "$t:$tmdbId"
        if (imdbByTmdbCache.containsKey(cacheKey)) return@withContext imdbByTmdbCache[cacheKey]
        try {
            val raw = TmdbRepository.executeTmdbGet("/$t/$tmdbId", "append_to_response=external_ids")
            if (raw.isNullOrBlank()) {
                imdbByTmdbCache[cacheKey] = null
                return@withContext null
            }
            val json = JSONObject(raw)
            val extIds = json.optJSONObject("external_ids")
            val imdbId = extIds?.optString("imdb_id")?.takeIf { it.isNotBlank() && it.startsWith("tt") }
                ?: json.optString("imdb_id").takeIf { it.isNotBlank() && it.startsWith("tt") }
            imdbByTmdbCache[cacheKey] = imdbId
            imdbId
        } catch (_: Exception) {
            imdbByTmdbCache[cacheKey] = null
            null
        }
    }

    suspend fun resolveImdbId(
        anilistId: Int,
        title: String,
        isMovie: Boolean = false,
        year: Int? = null
    ): String? = withContext(Dispatchers.IO) {
        if (anilistId > 0 && imdbCache.containsKey(anilistId)) return@withContext imdbCache[anilistId]

        // 1. Check AniBridge first for deterministic IMDb ID matching
        if (anilistId > 0) {
            val aniBridge = com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolve(anilistId)
            if (aniBridge?.imdbId != null && aniBridge.imdbId.isNotBlank() && aniBridge.imdbId.startsWith("tt")) {
                imdbCache[anilistId] = aniBridge.imdbId
                return@withContext aniBridge.imdbId
            }
            if (aniBridge?.tmdbId != null && aniBridge.tmdbId > 0) {
                val tType = aniBridge.tmdbType ?: if (isMovie) "movie" else "tv"
                val byBridgeTmdb = resolveImdbIdForTmdb(aniBridge.tmdbId, tType)
                if (!byBridgeTmdb.isNullOrBlank()) {
                    imdbCache[anilistId] = byBridgeTmdb
                    return@withContext byBridgeTmdb
                }
            }
        }

        // 2. Query resilient TMDB resolver (with animation/Japanese prioritization when anilistId > 0)
        val format = if (isMovie) "MOVIE" else "TV"
        val tmdb = TmdbRepository.resolveTmdbId(
            anilistId = anilistId,
            title = title,
            year = year,
            format = format
        ) ?: TmdbRepository.resolveTmdbId(
            anilistId = anilistId,
            title = com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.cleanFranchiseTitle(title),
            year = year,
            format = format
        ) ?: run {
            if (anilistId > 0) imdbCache[anilistId] = null
            return@withContext null
        }

        val imdbId = resolveImdbIdForTmdb(tmdb.id, tmdb.type)
        if (anilistId > 0) imdbCache[anilistId] = imdbId
        imdbId
    }

    suspend fun fetchOpenSubtitlesByTmdb(
        tmdbId: Int,
        type: String,
        title: String = "",
        season: Int = 1,
        episode: Int = 1,
        imdbId: String? = null
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val isMovie = type.equals("movie", ignoreCase = true)
        val normType = if (isMovie) "movie" else "tv"
        val cacheKey = "tmdb_os:$tmdbId:$normType:$season:$episode"
        subCache[cacheKey]?.let { return@withContext it }

        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") } ?: resolveImdbIdForTmdb(tmdbId, normType)
        if (resolvedImdb.isNullOrBlank()) {
            subCache[cacheKey] = emptyList()
            return@withContext emptyList()
        }

        val tracks = mutableListOf<SubtitleTrack>()
        val primaryUrl = if (isMovie) {
            "$OPENSUBTITLES_BASE/movie/$resolvedImdb.json"
        } else {
            "$OPENSUBTITLES_BASE/series/$resolvedImdb:$season:$episode.json"
        }
        tracks.addAll(queryStremioSubs(primaryUrl))

        val wyzieKey = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.getWyzieSubsKey()
        if (wyzieKey.isNotBlank()) {
            tracks.addAll(queryWyzieSubs(tmdbId, normType, season, episode, wyzieKey))
        }

        val result = tracks.distinctBy { it.url }
            .sortedWith(
                compareByDescending<SubtitleTrack> { it.language.equals("English", ignoreCase = true) }
                    .thenBy { it.language }
            )
        subCache[cacheKey] = result
        result
    }

    private fun queryWyzieSubs(
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        apiKey: String
    ): List<SubtitleTrack> = runCatching {
        if (tmdbId <= 0 || apiKey.isBlank()) return emptyList()
        val url = if (type == "tv") {
            "https://sub.wyzie.io/search?id=$tmdbId&season=$season&episode=$episode&source=all&key=${URLEncoder.encode(apiKey, "UTF-8")}"
        } else {
            "https://sub.wyzie.io/search?id=$tmdbId&source=all&key=${URLEncoder.encode(apiKey, "UTF-8")}"
        }
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body.string()
            if (!raw.trimStart().startsWith("[")) return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val subUrl = obj.optString("url").trim()
                if (!subUrl.startsWith("http")) return@mapNotNull null
                val langRaw = obj.optString("display").ifBlank { obj.optString("language") }.ifBlank { "English" }
                val lang = normalizeLanguage(langRaw)
                SubtitleTrack(
                    id = "wyzie_${idx}_${subUrl.hashCode()}",
                    label = lang,
                    language = lang,
                    url = subUrl,
                    isDefault = lang.equals("English", ignoreCase = true),
                    source = "WyzieSubs"
                )
            }
        }
    }.getOrDefault(emptyList())

    suspend fun fetchOpenSubtitles(
        anilistId: Int,
        title: String,
        episode: Int,
        season: Int = 1,
        isMovie: Boolean = false,
        year: Int? = null
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val resolvedMapping = if (anilistId > 0 && !isMovie) {
            com.nyyrox.aniverse.data.mapping.AniBridgeResolver.resolveAniListEpisode(anilistId, episode)
        } else null

        val trustedMapping = resolvedMapping?.takeIf { it.mappingSource != "fallback" }
        val targetSeason = trustedMapping?.tmdbSeason
            ?: if (season > 1) season else com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(title)
        val targetEpisode = trustedMapping?.tmdbEpisode ?: episode

        val cacheKey = "os:$anilistId:${title.lowercase(Locale.US)}:$targetSeason:$targetEpisode:$isMovie"
        if (subCache.containsKey(cacheKey)) return@withContext subCache[cacheKey] ?: emptyList()

        val imdbId = if (trustedMapping != null && trustedMapping.tmdbId > 0) {
            resolveImdbIdForTmdb(trustedMapping.tmdbId, trustedMapping.tmdbType)
                ?: resolveImdbId(anilistId, title, isMovie, year)
        } else {
            resolveImdbId(anilistId, title, isMovie, year)
        }

        if (imdbId.isNullOrBlank()) {
            subCache[cacheKey] = emptyList()
            return@withContext emptyList()
        }

        val tracks = mutableListOf<SubtitleTrack>()
        val isTargetMovie = isMovie || trustedMapping?.tmdbType == "movie"

        val primaryUrl = if (isTargetMovie) {
            "$OPENSUBTITLES_BASE/movie/$imdbId.json"
        } else {
            "$OPENSUBTITLES_BASE/series/$imdbId:$targetSeason:$targetEpisode.json"
        }

        tracks.addAll(queryStremioSubs(primaryUrl))

        // Only try unmapped raw season/episode if caller gave a non-1 season or mapped episode differed cleanly
        if (!isTargetMovie && tracks.isEmpty() && targetSeason != season) {
            val callerSeason = if (season > 1) season else com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(title)
            val rawUrl = "$OPENSUBTITLES_BASE/series/$imdbId:$callerSeason:$episode.json"
            tracks.addAll(queryStremioSubs(rawUrl))
        }

        // Preserve ALL available tracks per language (deduplicate only exact same URL)
        val result = tracks.distinctBy { it.url }
            .sortedWith(
                compareByDescending<SubtitleTrack> { it.language.equals("English", ignoreCase = true) }
                    .thenBy { it.language }
            )
        subCache[cacheKey] = result
        result
    }

    private fun queryStremioSubs(apiUrl: String): List<SubtitleTrack> {
        try {
            val req = Request.Builder()
                .url(apiUrl)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                .build()

            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body.string()
                val json = JSONObject(body)
                val subsArray = json.optJSONArray("subtitles") ?: return emptyList()

                val list = mutableListOf<SubtitleTrack>()
                val perLangCounts = mutableMapOf<String, Int>()
                for (i in 0 until subsArray.length()) {
                    val item = subsArray.optJSONObject(i) ?: continue
                    val subUrl = item.optString("url")
                    if (subUrl.isBlank()) continue

                    val langRaw = item.optString("lang", "eng")
                    val rawId = item.optString("id", "").takeIf { it.isNotBlank() }
                        ?: "os_${urlShortHash(subUrl)}_$i"
                    val fullLang = normalizeLanguage(langRaw)
                    val langIdx = (perLangCounts[fullLang] ?: 0) + 1
                    perLangCounts[fullLang] = langIdx
                    val label = if (langIdx > 1) "$fullLang #$langIdx" else fullLang

                    list.add(
                        SubtitleTrack(
                            id = "${rawId}_${urlShortHash(subUrl)}",
                            label = label,
                            language = fullLang,
                            url = subUrl,
                            isDefault = fullLang.equals("English", ignoreCase = true) && langIdx == 1,
                            source = "OpenSubtitles"
                        )
                    )
                }
                return list
            }
        } catch (_: Exception) {
            return emptyList()
        }
    }

    /**
     * Searches OpenSubtitles for any show name entered by the user using scored TMDB lookup.
     */
    suspend fun searchSubtitlesByTitle(
        title: String,
        season: Int = 1,
        episode: Int = 1,
        isMovie: Boolean = false
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext emptyList()

        val effectiveSeason = if (!isMovie && season <= 1) {
            com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(cleanTitle)
        } else season

        val cacheKey = "search:${cleanTitle.lowercase(Locale.US)}:$effectiveSeason:$episode:$isMovie"
        if (subCache.containsKey(cacheKey)) return@withContext subCache[cacheKey] ?: emptyList()

        try {
            val format = if (isMovie) "MOVIE" else "TV"
            val matched = TmdbRepository.resolveTmdbId(
                anilistId = 0,
                title = cleanTitle,
                format = format
            ) ?: TmdbRepository.resolveTmdbId(
                anilistId = 0,
                title = com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.cleanFranchiseTitle(cleanTitle),
                format = format
            ) ?: run {
                subCache[cacheKey] = emptyList()
                return@withContext emptyList()
            }

            val imdbId = resolveImdbIdForTmdb(matched.id, matched.type)
            if (imdbId.isNullOrBlank()) {
                subCache[cacheKey] = emptyList()
                return@withContext emptyList()
            }

            val isShowMovie = isMovie || matched.type == "movie"
            val primaryUrl = if (isShowMovie) {
                "$OPENSUBTITLES_BASE/movie/$imdbId.json"
            } else {
                "$OPENSUBTITLES_BASE/series/$imdbId:$effectiveSeason:$episode.json"
            }
            val tracks = queryStremioSubs(primaryUrl).toMutableList()
            if (!isShowMovie && tracks.isEmpty() && effectiveSeason == 1) {
                tracks.addAll(queryStremioSubs("$OPENSUBTITLES_BASE/series/$imdbId:0:$episode.json"))
            }

            val result = tracks.distinctBy { it.url }
                .sortedWith(
                    compareByDescending<SubtitleTrack> { it.language.equals("English", ignoreCase = true) }
                        .thenBy { it.language }
                )
            subCache[cacheKey] = result
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Client-side direct caption system:
     * Directly retrieves timed WebVTT subtitle tracks for the anime and episode from MegaPlay / Vidstream servers.
     */
    suspend fun fetchDirectCaptions(
        anilistId: Int,
        episode: Int,
        audio: String = "sub"
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        if (anilistId <= 0) return@withContext emptyList()
        val cacheKey = "direct:$anilistId:$episode:${audio.lowercase(Locale.US)}"
        subCache[cacheKey]?.let { return@withContext it }

        // Try primary audio mode first, then "sub" if non-sub had no tracks
        val audioModes = if (audio.equals("sub", ignoreCase = true)) listOf("sub") else listOf(audio.lowercase(Locale.US), "sub")
        val serverList = listOf("bcdn", "vidstream", "tcdn")

        for (aud in audioModes) {
            for (server in serverList) {
                try {
                    val pageUrl = "https://megaplay.buzz/stream/ani/$anilistId/$episode/$aud?s=$server"
                    val pageReq = Request.Builder()
                        .url(pageUrl)
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                        .addHeader("Referer", "https://megaplay.buzz/")
                        .build()

                    val html = client.newCall(pageReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        resp.body.string()
                    } ?: continue

                    val fileIdMatch = Regex("""data-id=["']([^"']+)["']""").find(html)
                    val fileId = fileIdMatch?.groupValues?.get(1) ?: continue

                    val sourceReq = Request.Builder()
                        .url("https://megaplay.buzz/stream/getSources?id=$fileId&s=$server")
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                        .addHeader("Referer", pageUrl)
                        .addHeader("X-Requested-With", "XMLHttpRequest")
                        .build()

                    val tracksJson = client.newCall(sourceReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val json = JSONObject(resp.body.string())
                        json.optJSONArray("tracks")
                    } ?: continue

                    val directSubs = mutableListOf<SubtitleTrack>()
                    for (i in 0 until tracksJson.length()) {
                        val t = tracksJson.optJSONObject(i) ?: continue
                        val file = t.optString("file").takeIf { it.isNotBlank() } ?: t.optString("url")
                        val label = t.optString("label", "English").trim()
                        if (file.isNotBlank()) {
                            val normLang = normalizeLanguage(label)
                            val isEng = normLang.equals("English", ignoreCase = true) || label.contains("English", ignoreCase = true)
                            val isDef = t.optBoolean("default", isEng)
                            directSubs.add(
                                SubtitleTrack(
                                    id = "direct-$anilistId-$episode-$server-${urlShortHash(file)}-$i",
                                    label = label,
                                    language = normLang,
                                    url = file,
                                    isDefault = isDef,
                                    source = if (server == "vidstream") "Direct (Vidstream)" else "Direct (MegaPlay)"
                                )
                            )
                        }
                    }

                    if (directSubs.isNotEmpty()) {
                        val sorted = directSubs.sortedWith(
                            compareByDescending<SubtitleTrack> { it.isDefault }
                                .thenByDescending { it.language.equals("English", ignoreCase = true) }
                                .thenBy { it.label }
                        )
                        subCache[cacheKey] = sorted
                        return@withContext sorted
                    }
                } catch (_: Exception) {
                    // Try next server option
                }
            }
        }

        subCache[cacheKey] = emptyList()
        emptyList()
    }

    /**
     * Extracts WebVTT/SRT subtitles from ACDN / AnimeSalt / AnimeDekho players.
     */
    suspend fun fetchAcdnSubtitles(
        anilistId: Int,
        episode: Int,
        animeTitle: String
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        if (anilistId <= 0 || !com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.isMapped(anilistId)) {
            return@withContext emptyList()
        }
        val cacheKey = "acdn:$anilistId:$episode"
        subCache[cacheKey]?.let { return@withContext it }
        try {
            val candidate = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.resolveCandidate(anilistId, episode, animeTitle)
            val saltId = candidate.saltId.ifBlank {
                com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.normalizeAnimeSaltTitle(animeTitle)
            }
            val season = candidate.season ?: 1
            val finalEp = candidate.finalEp
            val isMovie = candidate.isMovie
            val slug = if (isMovie) saltId else "$saltId-${season}x$finalEp"

            val servers = com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.extractServers(slug, isMovie)
            val candidateUrls = listOfNotNull(
                servers.myStreamUrl,
                servers.abyssUrl
            ) + servers.allServers.map { it.url }

            val subs = mutableListOf<SubtitleTrack>()
            val seenUrls = mutableSetOf<String>()

            for (playerUrl in candidateUrls) {
                try {
                    val asCdnMatch = Regex("""https?://([a-zA-Z0-9_.-]+)/video/([a-zA-Z0-9_-]+)""", RegexOption.IGNORE_CASE).find(playerUrl)
                    val targetUrl = if (asCdnMatch != null) {
                        "https://${asCdnMatch.groupValues[1]}/video/${asCdnMatch.groupValues[2]}"
                    } else playerUrl

                    val domain = try { java.net.URI(targetUrl).host ?: "animesalt.cx" } catch (_: Exception) { "animesalt.cx" }
                    val req = Request.Builder()
                        .url(targetUrl)
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                        .addHeader("Referer", "https://animesalt.cx/")
                        .build()
                    val html = client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                    }
                    if (html.isBlank()) continue

                    val pjsRegex = Regex("""(?:playerjsSubtitle|Subtitle)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    val pjsMatch = pjsRegex.find(html)
                    if (pjsMatch != null) {
                        val raw = pjsMatch.groupValues[1].trim()
                        val parts = raw.split(Regex(""",(?=\[|https?://)"""))
                        for (part in parts) {
                            val p = part.trim()
                            if (p.isBlank()) continue
                            val m = Regex("""^\[([^\]]+)\](.*)$""").find(p)
                            val (label, f) = if (m != null) {
                                m.groupValues[1].trim() to m.groupValues[2].trim()
                            } else {
                                "English" to p
                            }
                            var file = if (f.startsWith("//")) "https:$f" else f
                            if (file.startsWith("http") && seenUrls.add(file)) {
                                subs.add(
                                    SubtitleTrack(
                                        id = "acdn-$anilistId-$episode-${urlShortHash(file)}-${subs.size}",
                                        label = label,
                                        language = normalizeLanguage(label),
                                        url = file,
                                        isDefault = subs.isEmpty(),
                                        source = "ACDN"
                                    )
                                )
                            }
                        }
                    }

                    val trackRegex = Regex("""<track[^>]+(?:src|data-src)=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
                    for (tm in trackRegex.findAll(html)) {
                        val tag = tm.value
                        var file = tm.groupValues[1].trim()
                        if (file.startsWith("//")) file = "https:$file"
                        else if (file.startsWith("/")) file = "https://$domain$file"
                        val labelMatch = Regex("""label=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)
                        val langMatch = Regex("""srclang=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)
                        val label = labelMatch?.groupValues?.get(1) ?: langMatch?.groupValues?.get(1) ?: "English"
                        if (file.startsWith("http") && seenUrls.add(file)) {
                            subs.add(
                                SubtitleTrack(
                                    id = "acdn-track-$anilistId-$episode-${urlShortHash(file)}-${subs.size}",
                                    label = label,
                                    language = normalizeLanguage(label),
                                    url = file,
                                    isDefault = subs.isEmpty(),
                                    source = "ACDN"
                                )
                            )
                        }
                    }
                    if (subs.isNotEmpty()) break
                } catch (_: Exception) {}
            }
            if (subs.isNotEmpty()) {
                subCache[cacheKey] = subs
            }
            subs
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Unified client-side subtitle retrieval:
     * Concurrently retrieves captions from FlixCloud, MegaPlay, Vidstream,
     * and Community OpenSubtitles (Stremio), prioritizing the currently playing server's subtitles.
     */
    suspend fun fetchAllSubtitles(
        anilistId: Int,
        title: String,
        episode: Int,
        season: Int = 1,
        isMovie: Boolean = false,
        audio: String = "sub",
        activeServerName: String? = null,
        tmdbId: Int = 0,
        imdbId: String? = null,
        romajiTitle: String? = null
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        coroutineScope {
            if (tmdbId > 0 || anilistId < 0) {
                val resolvedTmdb = if (tmdbId > 0) tmdbId else kotlin.math.abs(anilistId)
                val targetType = if (isMovie) "movie" else "tv"
                val osDeferred = async {
                    try {
                        fetchOpenSubtitlesByTmdb(resolvedTmdb, targetType, title, season, episode, imdbId)
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
                val mbDeferred = async {
                    try {
                        com.nyyrox.aniverse.data.movie.MovieBoxResolver.fetchSubtitlesOnly(
                            tmdbId = resolvedTmdb,
                            type = targetType,
                            season = season,
                            episode = episode,
                            title = title
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
                val combined = (mbDeferred.await() + osDeferred.await()).distinctBy { it.url }
                return@coroutineScope combined.sortedWith(
                    compareByDescending<SubtitleTrack> { it.source.equals("MovieBox", ignoreCase = true) }
                        .thenByDescending { it.isDefault }
                        .thenByDescending { it.language.equals("English", ignoreCase = true) }
                        .thenBy { it.label }
                )
            }

            val effectiveSeason = if (!isMovie && season <= 1) {
                com.nyyrox.aniverse.data.mapping.AnimeSeasonMapper.resolveSeason(title, romajiTitle)
            } else season

            val flixDeferred = async {
                try {
                    val flix = com.nyyrox.aniverse.data.extractor.ReAnimeResolver.resolveStream(
                        anilistId = anilistId,
                        episode = episode,
                        audio = audio,
                        animeTitle = title,
                        preferredServer = "FlixCloud"
                    )
                    flix?.subtitles.orEmpty().map { it.copy(source = "FlixCloud") }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val directDeferred = async {
                try {
                    fetchDirectCaptions(anilistId, episode, audio)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val acdnDeferred = async {
                try {
                    fetchAcdnSubtitles(anilistId, episode, title)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val openSubsDeferred = async {
                try {
                    fetchOpenSubtitles(anilistId, title, episode, effectiveSeason, isMovie)
                } catch (_: Exception) {
                    emptyList()
                }
            }

            val flixList = flixDeferred.await()
            val directList = directDeferred.await()
            val acdnList = acdnDeferred.await()
            val openList = openSubsDeferred.await()

            val combined = mutableListOf<SubtitleTrack>()
            combined.addAll(flixList)
            for (track in directList) {
                if (combined.none { it.url == track.url }) {
                    combined.add(track)
                }
            }
            for (track in acdnList) {
                if (combined.none { it.url == track.url }) {
                    combined.add(track)
                }
            }
            for (openTrack in openList) {
                if (combined.none { it.url == openTrack.url }) {
                    combined.add(openTrack)
                }
            }

            val serverKey = activeServerName?.lowercase(Locale.US) ?: ""

            combined.sortedWith(
                compareByDescending<SubtitleTrack> { track ->
                    val src = track.source.lowercase(Locale.US)
                    when {
                        serverKey.isNotBlank() && (src.contains(serverKey) || serverKey.contains(src)) -> 10
                        (serverKey.contains("acdn") || serverKey.contains("animesalt") || serverKey.contains("dekho")) && src.contains("acdn") -> 10
                        (serverKey.contains("flix") || serverKey.contains("reanime")) && src.contains("flix") -> 10
                        serverKey.contains("megaplay") && src.contains("megaplay") -> 10
                        serverKey.contains("vidstream") && src.contains("vidstream") -> 10
                        src.contains("flixcloud") || src.contains("megaplay") || src.contains("vidstream") || src.contains("acdn") || src.startsWith("direct") -> 2
                        else -> 1
                    }
                }.thenByDescending {
                    it.isDefault
                }.thenByDescending {
                    it.language.equals("English", ignoreCase = true)
                }.thenBy {
                    it.label
                }
            )
        }
    }

    /**
     * Downloads a subtitle file to the local cache with 3-stage fallback
     * (Direct provider CDN headers, Stremio headers, and StreamProxy fallbacks).
     */
    suspend fun downloadSubtitleFile(context: Context, track: SubtitleTrack): Result<File> = withContext(Dispatchers.IO) {
        if (track.url.startsWith("/") || track.url.startsWith("file://")) {
            val cleanPath = track.url.removePrefix("file://")
            val localFile = File(cleanPath)
            if (localFile.exists() && localFile.length() > 0) {
                return@withContext Result.success(localFile)
            }
        }

        val isMovieBoxSub = track.source.contains("MovieBox", ignoreCase = true) ||
                track.url.contains("hakunaymatata.com", ignoreCase = true)

        val isDirectSub = !isMovieBoxSub && (track.source.contains("MegaPlay", ignoreCase = true) ||
                track.source.contains("Vidstream", ignoreCase = true) ||
                track.source.contains("Direct", ignoreCase = true) ||
                track.source.contains("Anikoto", ignoreCase = true) ||
                track.url.contains("megaplay", ignoreCase = true) ||
                track.url.contains("vidstream", ignoreCase = true) ||
                track.url.contains("stellarfrontier", ignoreCase = true) ||
                track.url.contains("nexabloom", ignoreCase = true) ||
                track.url.contains("copperhorizon", ignoreCase = true) ||
                track.url.contains("lunarfrontier", ignoreCase = true) ||
                track.url.contains("crystaldrift", ignoreCase = true) ||
                track.url.contains(".world/") ||
                track.url.contains(".top/") ||
                track.url.contains(".website/"))

        val defaultReferer = when {
            isMovieBoxSub -> "https://123moviesfree.club/"
            isDirectSub -> "https://megaplay.buzz/"
            track.url.contains("strem.io") -> "https://web.stremio.com/"
            else -> "https://flixcloud.cc/"
        }

        val safeId = track.id.replace(Regex("[^a-zA-Z0-9_]"), "_").take(40)
        val urlHash = urlShortHash(track.url)
        val isAss = track.url.contains(".ass", ignoreCase = true) || track.url.contains(".ssa", ignoreCase = true)
        val isSrt = track.url.contains(".srt", ignoreCase = true)
        val ext = when {
            isAss -> ".ass"
            isSrt -> ".srt"
            else -> ".vtt"
        }
        val cachedFile = File(context.cacheDir, "sub_${urlHash}_${safeId}$ext")
        if (cachedFile.exists() && cachedFile.length() > 50) {
            try {
                val head = cachedFile.readText(Charsets.UTF_8).take(120)
                if (!head.contains("<!DOCTYPE", ignoreCase = true) && !head.contains("<html", ignoreCase = true)) {
                    return@withContext Result.success(cachedFile)
                }
            } catch (_: Exception) {}
        }

        val candidateUrls = mutableListOf<String>()

        try {
            val encoded = URLEncoder.encode(track.url, "UTF-8")
            val refEncoded = URLEncoder.encode(defaultReferer, "UTF-8")
            val cfProxy = com.nyyrox.aniverse.data.config.DynamicConfigManager.getWorkerUrl(
                "zenkai_stream_proxy",
                "https://zenkai-stream-proxy.ammhfoo.workers.dev"
            )

            if (isDirectSub) {
                // Official Zenkai Edge Subtitle Download proxy (authenticates APK via X-Zenkai-Client)
                candidateUrls.add("https://zenkai-web.pages.dev/api/subtitles/download?url=$encoded")
                candidateUrls.add("https://zenkai-web.pages.dev/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add("$cfProxy/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add(track.url)
                candidateUrls.add("https://aniversee.vercel.app/api/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add(com.nyyrox.aniverse.player.StreamProxyServer.buildApiProxyUrl(track.url, defaultReferer, defaultReferer.trimEnd('/')))
            } else {
                candidateUrls.add(track.url)
                if (track.url.contains("subs5.strem.io")) {
                    candidateUrls.add(track.url.replace("subs5.strem.io", "subs.strem.io"))
                }
                candidateUrls.add("https://zenkai-web.pages.dev/api/subtitles/download?url=$encoded")
                candidateUrls.add("https://zenkai-web.pages.dev/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add("$cfProxy/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add("https://aniversee.vercel.app/api/proxy?url=$encoded&referer=$refEncoded")
                candidateUrls.add(com.nyyrox.aniverse.player.StreamProxyServer.buildApiProxyUrl(track.url, defaultReferer, defaultReferer.trimEnd('/')))
            }
        } catch (_: Exception) {
            candidateUrls.add(track.url)
        }

        var lastException: Exception? = null

        for (targetUrl in candidateUrls) {
            try {
                val req = Request.Builder()
                    .url(targetUrl)
                    .addHeader("User-Agent", "Zenkai/1.6.5 (Android; Mobile)")
                    .addHeader("X-Zenkai-Barrier", "zenkai-barrier-apk-2026-v1")
                    .addHeader("X-Zenkai-Client", "Zenkai-Android-v1.6.5")
                    .addHeader("X-Aniverse-Client", "true")
                    .addHeader("Referer", defaultReferer)
                    .addHeader("Accept", "text/vtt,text/plain,text/x-ssa,application/x-subrip,*/*")
                    .build()

                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val body = res.body.bytes()
                        if (body.size >= 16) {
                            val peek = String(body.take(150).toByteArray(), Charsets.UTF_8).trimStart()
                            if (!peek.startsWith("<!DOCTYPE", ignoreCase = true) &&
                                !peek.startsWith("<html", ignoreCase = true) &&
                                !peek.contains("SHIELD_VERIFICATION", ignoreCase = true)
                            ) {
                                cachedFile.writeBytes(body)
                                return@withContext Result.success(cachedFile)
                            }
                        }
                    } else {
                        lastException = Exception("HTTP ${res.code} downloading subtitle from $targetUrl")
                    }
                }
            } catch (e: Exception) {
                lastException = e
            }
        }

        Result.failure(lastException ?: Exception("Failed to download subtitle from all available mirrors"))
    }
}

/**
 * High-performance parser for JSON, SRT, WebVTT, and ASS subtitles into memory cues.
 */
object SubtitleParser {
    private fun parseTimestamp(str: String?): Long {
        if (str.isNullOrBlank()) return -1L
        val clean = str.replace(',', '.').trim()
        val parts = clean.split(':')
        return try {
            val seconds = when (parts.size) {
                3 -> parts[0].trim().toDouble() * 3600.0 + parts[1].trim().toDouble() * 60.0 + parts[2].trim().toDouble()
                2 -> parts[0].trim().toDouble() * 60.0 + parts[1].trim().toDouble()
                1 -> parts[0].trim().toDouble()
                else -> return -1L
            }
            Math.round(seconds * 1000.0)
        } catch (_: Exception) {
            -1L
        }
    }

    private fun parseJsonTime(obj: JSONObject, vararg keys: String): Long {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val value = obj.get(k)
                if (value is Number) {
                    val d = value.toDouble()
                    return if (k.contains("ms", ignoreCase = true) || d > 10_000.0) {
                        d.toLong()
                    } else {
                        Math.round(d * 1000.0)
                    }
                } else if (value is String) {
                    val s = value.trim()
                    if (s.contains(":")) {
                        val parsed = parseTimestamp(s)
                        if (parsed >= 0) return parsed
                    } else {
                        val d = s.toDoubleOrNull()
                        if (d != null) {
                            return if (k.contains("ms", ignoreCase = true) || d > 10_000.0) {
                                d.toLong()
                            } else {
                                Math.round(d * 1000.0)
                            }
                        }
                    }
                }
            }
        }
        return -1L
    }

    private fun cleanCueText(rawText: String): String {
        return rawText
            .replace(Regex("""<[^>]+>"""), "")
            .replace(Regex("""\{[^}]*\}"""), "")
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .trim()
    }

    /**
     * Exact replica of Web's parseSubtitleText with added native support for JSON subtitle formats.
     */
    fun parse(content: String): List<SubtitleCue> {
        if (content.isBlank()) return emptyList()
        val trimmed = content.trim()
        val cues = mutableListOf<SubtitleCue>()

        // 1. JSON format subtitles (e.g. [{"start": 12.3, "end": 15.0, "text": "..."}] or {"cues": [...]})
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            try {
                val array: JSONArray? = if (trimmed.startsWith("[")) {
                    JSONArray(trimmed)
                } else {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("cues")
                        ?: obj.optJSONArray("subtitles")
                        ?: obj.optJSONArray("events")
                        ?: obj.optJSONArray("tracks")
                        ?: obj.optJSONArray("dialogue")
                }

                if (array != null) {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val start = parseJsonTime(item, "start", "startTime", "startMs", "from", "Start")
                        val end = parseJsonTime(item, "end", "endTime", "endMs", "to", "End")
                        if (start < 0 || end <= start) continue

                        val rawText = item.optString("text").takeIf { it.isNotBlank() }
                            ?: item.optString("line").takeIf { it.isNotBlank() }
                            ?: item.optString("content").takeIf { it.isNotBlank() }
                            ?: item.optString("dialogue").takeIf { it.isNotBlank() }
                            ?: item.optString("Text").takeIf { it.isNotBlank() }
                            ?: run {
                                val linesArr = item.optJSONArray("lines")
                                if (linesArr != null) {
                                    (0 until linesArr.length()).mapNotNull { linesArr.optString(it).takeIf { l -> l.isNotBlank() } }.joinToString("\n")
                                } else ""
                            }

                        val clean = cleanCueText(rawText)
                        if (clean.isNotBlank()) {
                            cues.add(SubtitleCue(startMs = start, endMs = end, text = clean))
                        }
                    }
                    if (cues.isNotEmpty()) return cues.sortedBy { it.startMs }
                }
            } catch (_: Exception) {}
        }

        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")

        // 2. ASS / SSA format
        if (normalized.contains("Dialogue:", ignoreCase = true)) {
            val lines = normalized.split('\n')
            for (raw in lines) {
                val line = raw.trim()
                if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
                val rest = line.substringAfter(':').trim()
                val parts = rest.split(',')
                if (parts.size < 10) continue
                val start = parseTimestamp(parts[1])
                val end = parseTimestamp(parts[2])
                if (start < 0 || end <= start) continue
                val rawText = parts.subList(9, parts.size).joinToString(",")
                val clean = cleanCueText(rawText)
                if (clean.isNotBlank()) {
                    cues.add(SubtitleCue(startMs = start, endMs = end, text = clean))
                }
            }
            if (cues.isNotEmpty()) return cues.sortedBy { it.startMs }
        }

        // 3. SRT / WebVTT format
        val blocks = normalized.split(Regex("""\n\s*\n"""))
        for (block in blocks) {
            val lines = block.trim().split('\n')
            val at = lines.indexOfFirst { it.contains("-->") }
            if (at < 0) continue
            val arrowParts = lines[at].split("-->")
            if (arrowParts.size < 2) continue
            val a = arrowParts[0].trim().split(Regex("""\s+""")).firstOrNull() ?: ""
            val b = arrowParts[1].trim().split(Regex("""\s+""")).firstOrNull() ?: ""
            val start = parseTimestamp(a)
            val end = parseTimestamp(b)
            if (start < 0 || end <= start) continue
            val rawText = lines.subList(at + 1, lines.size).joinToString("\n")
            val clean = cleanCueText(rawText)
            if (clean.isNotBlank()) {
                cues.add(SubtitleCue(startMs = start, endMs = end, text = clean))
            }
        }
        return cues.sortedBy { it.startMs }
    }
}

/**
 * Exact replica of Web findActiveCue: finds active cue with timing offset.
 */
fun findActiveCue(cues: List<SubtitleCue>, timeMs: Long, offsetMs: Long = 0L): String? {
    val t = timeMs + offsetMs
    for (c in cues) {
        if (t >= c.startMs && t <= c.endMs) return c.text
    }
    return null
}

fun findActiveCuesAt(cues: List<SubtitleCue>, positionMs: Long): List<SubtitleCue> {
    if (cues.isEmpty()) return emptyList()
    var lo = 0
    var hi = cues.lastIndex
    var candidate = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (cues[mid].startMs <= positionMs) {
            candidate = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    if (candidate < 0) return emptyList()
    val active = ArrayList<SubtitleCue>(4)
    var back = candidate
    while (back >= 0) {
        val c = cues[back]
        if (positionMs in c.startMs..c.endMs) {
            active.add(c)
        } else if (positionMs - c.startMs > 60_000L && back < candidate - 5) {
            break
        }
        back--
    }
    return active.reversed()
}

/**
 * Binary-search lookup for the subtitle cue active at [positionMs].
 * O(log n) — replaces the O(n) firstOrNull scan used previously.
 * The cues list MUST be sorted by startMs (SubtitleParser guarantees this).
 */
fun findCueAt(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? {
    val idx = findCueIndexAt(cues, positionMs)
    return if (idx >= 0) cues[idx] else null
}

/**
 * Binary-search lookup for the index of the subtitle cue active at [positionMs].
 * Gracefully checks preceding cues in case of overlapping lines or long-duration cues.
 * Returns -1 if no cue is active at this timestamp.
 */
fun findCueIndexAt(cues: List<SubtitleCue>, positionMs: Long): Int {
    if (cues.isEmpty()) return -1
    var lo = 0
    var hi = cues.lastIndex
    var candidate = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (cues[mid].startMs <= positionMs) {
            candidate = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    if (candidate < 0) return -1
    val cue = cues[candidate]
    if (positionMs <= cue.endMs) return candidate
    for (back in (candidate - 1) downTo (candidate - 6).coerceAtLeast(0)) {
        val prev = cues[back]
        if (positionMs in prev.startMs..prev.endMs) {
            return back
        }
    }
    return -1
}

/**
 * Real-time & Lookahead Subtitle Translation Service.
 * - Lookahead Prefetching: Pre-translates 4-5 cues ahead in single batch HTTP requests.
 * - Dialogue-level Quality: Preprocesses subtitle markup (SSA tags, WebVTT tags, HTML) and postprocesses dialogue flow.
 * - Zero-lag Cache: Expanded in-memory LRU cache (1500 items) provides instant 0ms lookups.
 * - Robust Backends: Google Translate neural engine (GTX) primary with LibreTranslate fallback.
 */
object TranslationService {

    // Language display name -> ISO 639-1 code
    val SUPPORTED_LANGUAGES = linkedMapOf(
        "English"    to "en",
        "Spanish"    to "es",
        "French"     to "fr",
        "German"     to "de",
        "Japanese"   to "ja",
        "Chinese"    to "zh",
        "Hindi"      to "hi",
        "Arabic"     to "ar",
        "Portuguese" to "pt",
        "Russian"    to "ru",
        "Korean"     to "ko",
        "Indonesian" to "id",
        "Turkish"    to "tr",
        "Vietnamese" to "vi",
        "Italian"    to "it"
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // LRU cache keyed by "$targetLangCode:${cleanKey(text)}" — max 1500 entries (~3-4 full episodes)
    private val cache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > 1500
    }

    private fun buildCacheKey(text: String, targetLangCode: String): String {
        val clean = cleanDialogue(text).lowercase(Locale.US).take(140)
        return "$targetLangCode:$clean"
    }

    fun cleanDialogue(rawText: String): String {
        return rawText
            .replace(Regex("""\{[^}]*\}"""), "")       // Strip SSA formatting like {\an8}
            .replace(Regex("""<[^>]+>"""), "")          // Strip HTML tags like <i>, <b>, <font>
            .replace(Regex("""<\d{2}:\d{2}:\d{2}\.\d{3}>"""), "") // Strip WebVTT timestamp tags
            .trim()
    }

    private fun postProcessDialogue(translated: String, hadSpeakerDash: Boolean): String {
        var clean = translated.trim()
        if (hadSpeakerDash && !clean.startsWith("-") && !clean.startsWith("—")) {
            clean = "- $clean"
        }
        return clean
    }

    /**
     * Synchronous cache retrieval for instant 0ms rendering on the active cue.
     */
    fun getCached(text: String?, targetLangCode: String): String? {
        if (text.isNullOrBlank()) return null
        val key = buildCacheKey(text, targetLangCode)
        return synchronized(cache) { cache[key] }
    }

    /**
     * Translates a single text string (returns from cache immediately if present).
     */
    suspend fun translate(text: String, targetLangCode: String): String? = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext null
        val key = buildCacheKey(text, targetLangCode)
        synchronized(cache) { cache[key] }?.let { return@withContext it }

        val clean = cleanDialogue(text)
        if (clean.isBlank()) return@withContext null
        val hadDash = text.trimStart().startsWith("-") || text.trimStart().startsWith("—")

        val rawTranslated = tryGoogleTranslate(clean, targetLangCode)
            ?: tryLibreTranslate(clean, targetLangCode)
            ?: return@withContext null

        val result = postProcessDialogue(rawTranslated, hadDash)
        synchronized(cache) { cache[key] = result }
        result
    }

    /**
     * Lookahead Batch Prefetch:
     * Pre-translates [lookaheadCount] upcoming cues ahead of [currentIndex] in a SINGLE
     * batch HTTP request so they are already cached in memory when playback reaches them.
     */
    suspend fun prefetchUpcomingCues(
        cues: List<SubtitleCue>,
        currentIndex: Int,
        lookaheadCount: Int = 5,
        targetLangCode: String
    ) = withContext(Dispatchers.IO) {
        if (cues.isEmpty() || currentIndex < 0) return@withContext

        val endIndex = (currentIndex + lookaheadCount).coerceAtMost(cues.size)
        val upcomingCues = cues.subList(currentIndex, endIndex)

        // Filter out cues that are already cached
        val uncached = upcomingCues.filter { cue ->
            val key = buildCacheKey(cue.text, targetLangCode)
            synchronized(cache) { !cache.containsKey(key) }
        }

        if (uncached.isEmpty()) return@withContext

        // If only 1 uncached, translate directly
        if (uncached.size == 1) {
            translate(uncached[0].text, targetLangCode)
            return@withContext
        }

        // Batch translate: join cleaned lines with newline
        val cleanedLines = uncached.map { cue ->
            val cleaned = cleanDialogue(cue.text)
            if (cleaned.isBlank()) "..." else cleaned
        }
        val batchPayload = cleanedLines.joinToString("\n")

        try {
            val batchResult = tryGoogleTranslate(batchPayload, targetLangCode)
            if (batchResult != null) {
                val translatedLines = batchResult.split("\n")
                if (translatedLines.size == uncached.size) {
                    for (i in uncached.indices) {
                        val origCue = uncached[i]
                        val hadDash = origCue.text.trimStart().startsWith("-") || origCue.text.trimStart().startsWith("—")
                        val finalTrans = postProcessDialogue(translatedLines[i], hadDash)
                        val key = buildCacheKey(origCue.text, targetLangCode)
                        synchronized(cache) { cache[key] = finalTrans }
                    }
                    return@withContext
                }
            }
        } catch (_: Exception) {}

        // Fallback: translate individually if batch line splitting mismatched
        for (cue in uncached) {
            translate(cue.text, targetLangCode)
        }
    }

    private fun tryGoogleTranslate(text: String, targetCode: String): String? {
        return try {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetCode&dt=t&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) Aniverse/3.0")
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val raw = res.body?.string() ?: return null
                val arr = JSONArray(raw)
                val outer = arr.optJSONArray(0) ?: return null
                val sb = StringBuilder()
                for (i in 0 until outer.length()) {
                    val inner = outer.optJSONArray(i) ?: continue
                    sb.append(inner.optString(0))
                }
                sb.toString().takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) { null }
    }

    private fun tryLibreTranslate(text: String, targetCode: String): String? {
        return try {
            val jsonBody = JSONObject().apply {
                put("q", text)
                put("source", "auto")
                put("target", targetCode)
                put("format", "text")
            }.toString()
            val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("https://libretranslate.com/translate")
                .post(body)
                .addHeader("Accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val json = JSONObject(res.body?.string() ?: return null)
                json.optString("translatedText").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) { null }
    }
}

