package com.nyyrox.aniverse.data.subtitles

import com.nyyrox.aniverse.data.mapping.AniBridgeResolver
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SubtitleTrack(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val isDefault: Boolean = false,
    val source: String = "OpenSubtitles",
    val langCode: String = SubtitleRepository.isoCodeForLanguage(language),
)

object SubtitleRepository {
    private const val OPENSUBTITLES_BASE = "https://opensubtitles-v3.strem.io/subtitles"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val imdbCache = ConcurrentHashMap<Int, String?>()
    private val imdbByTmdbCache = ConcurrentHashMap<String, String?>()
    private val subCache = ConcurrentHashMap<String, List<SubtitleTrack>>()

    private val languageMap = mapOf(
        "eng" to "English", "en" to "English", "en-us" to "English", "en-gb" to "English", "english" to "English",
        "spa" to "Spanish", "es" to "Spanish", "es-la" to "Spanish", "es-419" to "Spanish", "spanish" to "Spanish", "espanol" to "Spanish",
        "fre" to "French", "fra" to "French", "fr" to "French", "french" to "French", "francais" to "French",
        "deu" to "German", "ger" to "German", "de" to "German", "german" to "German", "deutsch" to "German",
        "ita" to "Italian", "it" to "Italian", "italian" to "Italian", "italiano" to "Italian",
        "por" to "Portuguese", "pt" to "Portuguese", "portuguese" to "Portuguese",
        "pob" to "Portuguese (BR)", "pt-br" to "Portuguese (BR)", "ptbr" to "Portuguese (BR)",
        "ara" to "Arabic", "ar" to "Arabic", "arabic" to "Arabic",
        "rus" to "Russian", "ru" to "Russian", "russian" to "Russian",
        "hin" to "Hindi", "hi" to "Hindi", "hindi" to "Hindi",
        "jpn" to "Japanese", "ja" to "Japanese", "japanese" to "Japanese",
        "chi" to "Chinese", "zho" to "Chinese", "zh" to "Chinese", "zh-cn" to "Chinese", "zh-tw" to "Chinese",
        "ind" to "Indonesian", "id" to "Indonesian", "in" to "Indonesian", "indonesian" to "Indonesian",
        "tha" to "Thai", "th" to "Thai", "thai" to "Thai",
        "vie" to "Vietnamese", "vi" to "Vietnamese", "vietnamese" to "Vietnamese",
        "kor" to "Korean", "ko" to "Korean", "korean" to "Korean",
        "tur" to "Turkish", "tr" to "Turkish", "turkish" to "Turkish",
        "pol" to "Polish", "pl" to "Polish", "polish" to "Polish",
        "nld" to "Dutch", "dut" to "Dutch", "nl" to "Dutch", "dutch" to "Dutch",
        "fil" to "Filipino", "tl" to "Filipino", "tgl" to "Filipino",
        "ms" to "Malay", "msa" to "Malay", "may" to "Malay", "malay" to "Malay",
        "ben" to "Bengali", "bn" to "Bengali", "bengali" to "Bengali",
        "pan" to "Punjabi", "pa" to "Punjabi", "punjabi" to "Punjabi",
        "urd" to "Urdu", "ur" to "Urdu", "urdu" to "Urdu",
        "tam" to "Tamil", "ta" to "Tamil", "tamil" to "Tamil",
        "tel" to "Telugu", "te" to "Telugu", "telugu" to "Telugu",
        "mal" to "Malayalam", "ml" to "Malayalam", "malayalam" to "Malayalam",
        "swa" to "Swahili", "sw" to "Swahili",
        "gre" to "Greek", "ell" to "Greek", "el" to "Greek",
        "heb" to "Hebrew", "he" to "Hebrew", "iw" to "Hebrew",
        "swe" to "Swedish", "sv" to "Swedish",
        "nor" to "Norwegian", "no" to "Norwegian", "nb" to "Norwegian",
        "dan" to "Danish", "da" to "Danish",
        "fin" to "Finnish", "fi" to "Finnish",
        "rum" to "Romanian", "ron" to "Romanian", "ro" to "Romanian",
        "hun" to "Hungarian", "hu" to "Hungarian",
        "cze" to "Czech", "ces" to "Czech", "cs" to "Czech",
        "ukr" to "Ukrainian", "uk" to "Ukrainian",
        "per" to "Persian", "fas" to "Persian", "fa" to "Persian",
    )

    fun normalizeLanguage(code: String): String {
        val raw = code.trim()
        if (raw.isBlank()) return "English"
        val lower = raw.lowercase(Locale.US)
        languageMap[lower]?.let { return it }
        val stripped = raw
            .replace(Regex("""\s*[\[(][^)\]]*[\])]"""), " ")
            .replace(Regex("""\s*[-–—:|].*$"""), "")
            .trim()
            .lowercase(Locale.US)
        languageMap[stripped]?.let { return it }
        return stripped.replaceFirstChar { it.uppercase() }.ifBlank { "English" }
    }

    fun isoCodeForLanguage(langName: String): String = when (langName.lowercase(Locale.US)) {
        "english" -> "en"
        "spanish" -> "es"
        "french" -> "fr"
        "german" -> "de"
        "italian" -> "it"
        "portuguese", "portuguese (br)" -> "pt"
        "arabic" -> "ar"
        "russian" -> "ru"
        "hindi" -> "hi"
        "japanese" -> "ja"
        "chinese" -> "zh"
        "indonesian" -> "id"
        "thai" -> "th"
        "vietnamese" -> "vi"
        "korean" -> "ko"
        "turkish" -> "tr"
        "polish" -> "pl"
        "dutch" -> "nl"
        "bengali" -> "bn"
        "urdu" -> "ur"
        "tamil" -> "ta"
        "telugu" -> "te"
        else -> "en"
    }

    suspend fun resolveImdbIdForTmdb(tmdbId: Int, type: String): String? = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext null
        val t = if (type.equals("movie", ignoreCase = true)) "movie" else "tv"
        val key = "$t:$tmdbId"
        if (imdbByTmdbCache.containsKey(key)) return@withContext imdbByTmdbCache[key]
        val imdb = runCatching {
            val raw = TmdbRepository.executeTmdbGet("/$t/$tmdbId", "append_to_response=external_ids")
            if (raw.isNullOrBlank()) null
            else {
                val json = JSONObject(raw)
                json.optJSONObject("external_ids")?.optString("imdb_id")
                    ?.takeIf { it.isNotBlank() && it.startsWith("tt") }
                    ?: json.optString("imdb_id").takeIf { it.isNotBlank() && it.startsWith("tt") }
            }
        }.getOrNull()
        imdbByTmdbCache[key] = imdb
        imdb
    }

    suspend fun resolveImdbIdForAnime(anilistId: Int, title: String, isMovie: Boolean): String? =
        withContext(Dispatchers.IO) {
            if (anilistId > 0 && imdbCache.containsKey(anilistId)) return@withContext imdbCache[anilistId]
            val bridge = if (anilistId > 0) runCatching { AniBridgeResolver.resolve(anilistId) }.getOrNull() else null
            val directImdb = bridge?.imdbId?.takeIf { it.isNotBlank() && it.startsWith("tt") }
            if (directImdb != null) {
                imdbCache[anilistId] = directImdb
                return@withContext directImdb
            }
            val tmdbId = bridge?.tmdbId?.takeIf { it > 0 }
                ?: runCatching {
                    TmdbRepository.resolveTmdbId(
                        anilistId = anilistId,
                        title = title,
                        format = if (isMovie) "MOVIE" else "TV",
                    )?.id
                }.getOrNull()
            val resolved = if (tmdbId != null && tmdbId > 0) {
                resolveImdbIdForTmdb(tmdbId, if (isMovie) "movie" else "tv")
            } else null
            if (anilistId > 0) imdbCache[anilistId] = resolved
            resolved
        }

    suspend fun fetchSubtitlesForTmdb(
        tmdbId: Int,
        isMovie: Boolean,
        season: Int = 1,
        episode: Int = 1,
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val normType = if (isMovie) "movie" else "tv"
        val cacheKey = "tmdb:$tmdbId:$normType:$season:$episode"
        subCache[cacheKey]?.let { return@withContext it }

        val imdb = resolveImdbIdForTmdb(tmdbId, normType) ?: return@withContext emptyList()
        val tracks = fetchOpenSubtitlesByImdb(imdb, isMovie, season, episode)
        subCache[cacheKey] = tracks
        tracks
    }

    suspend fun fetchAcdnSubtitles(
        anilistId: Int,
        episode: Int,
        title: String = "",
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        if (anilistId <= 0) return@withContext emptyList()
        fetchMegaPlayDirectCaptions(anilistId, episode)
    }

    suspend fun fetchAcdnSubtitles(
        playerUrl: String,
        episode: Int = 1,
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        if (!playerUrl.startsWith("http")) return@withContext emptyList()
        runCatching {
            val html = client.newCall(
                Request.Builder()
                    .url(playerUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://animesalt.cx/")
                    .build(),
            ).execute().use { if (it.isSuccessful) it.body.string() else "" }
            if (html.isBlank()) return@runCatching emptyList()

            val list = mutableListOf<SubtitleTrack>()
            val domain = Regex("""https?://([^/]+)""").find(playerUrl)?.groupValues?.get(1) ?: "animesalt.cx"
            val trackRegex = Regex("""<track[^>]+>""", RegexOption.IGNORE_CASE)
            for (m in trackRegex.findAll(html)) {
                val tag = m.value
                val src = Regex("""src=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1) ?: continue
                val label = Regex("""label=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1) ?: "English"
                val fullUrl = if (src.startsWith("http")) src else "https://$domain${if (src.startsWith("/")) "" else "/"}$src"
                val lang = normalizeLanguage(label)
                list.add(
                    SubtitleTrack(
                        id = "acdn_${episode}_${list.size}",
                        label = label,
                        language = lang,
                        url = fullUrl,
                        isDefault = lang.equals("English", ignoreCase = true),
                        source = "ACDN",
                    ),
                )
            }
            list.distinctBy { it.url }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchSubtitlesForAnime(
        anilistId: Int,
        title: String,
        isMovie: Boolean,
        season: Int = 1,
        episode: Int = 1,
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val cacheKey = "ani:$anilistId:$isMovie:$season:$episode"
        subCache[cacheKey]?.let { return@withContext it }

        val merged = mutableListOf<SubtitleTrack>()
        // 1. Direct anime captions from MegaPlay (fast, episode-accurate)
        if (anilistId > 0) {
            merged.addAll(fetchMegaPlayDirectCaptions(anilistId, episode))
        }
        // 2. OpenSubtitles v3 via AniBridge / TMDB -> IMDb mapping
        val imdb = resolveImdbIdForAnime(anilistId, title, isMovie)
        if (!imdb.isNullOrBlank()) {
            merged.addAll(fetchOpenSubtitlesByImdb(imdb, isMovie, season, episode))
        }

        val finalList = merged
            .distinctBy { "${it.language}:${it.url}" }
            .sortedWith(
                compareByDescending<SubtitleTrack> { it.language.equals("English", ignoreCase = true) }
                    .thenBy { it.language },
            )
        subCache[cacheKey] = finalList
        finalList
    }

    private fun fetchMegaPlayDirectCaptions(
        anilistId: Int,
        episode: Int,
    ): List<SubtitleTrack> {
        val ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        for (aud in listOf("sub", "dub")) {
            for (server in listOf("vidcloud", "megacloud")) {
                val found = runCatching {
                    val pageUrl = "https://megaplay.buzz/stream/ani/$anilistId/$episode/$aud?s=$server"
                    val html = client.newCall(
                        Request.Builder().url(pageUrl)
                            .addHeader("User-Agent", ua)
                            .addHeader("Referer", "https://megaplay.buzz/")
                            .build(),
                    ).execute().use { if (it.isSuccessful) it.body.string() else null } ?: return@runCatching emptyList()

                    val fileId = Regex("""data-id=["']([^"']+)["']""").find(html)?.groupValues?.get(1)
                        ?: return@runCatching emptyList()

                    val arr = client.newCall(
                        Request.Builder().url("https://megaplay.buzz/stream/getSources?id=$fileId&s=$server")
                            .addHeader("User-Agent", ua)
                            .addHeader("Referer", pageUrl)
                            .addHeader("X-Requested-With", "XMLHttpRequest")
                            .build(),
                    ).execute().use { resp ->
                        if (!resp.isSuccessful) null
                        else JSONObject(resp.body.string()).optJSONArray("tracks")
                    } ?: return@runCatching emptyList()

                    buildList {
                        for (i in 0 until arr.length()) {
                            val t = arr.optJSONObject(i) ?: continue
                            val file = t.optString("file").takeIf { it.isNotBlank() && it != "null" }
                                ?: t.optString("url").takeIf { it.isNotBlank() && it != "null" }
                                ?: continue
                            if (!file.startsWith("http")) continue
                            val label = t.optString("label", "English").trim().ifBlank { "English" }
                            val langName = normalizeLanguage(label)
                            add(
                                SubtitleTrack(
                                    id = "mp_${server}_${i}_${file.hashCode()}",
                                    label = label,
                                    language = langName,
                                    langCode = isoCodeForLanguage(langName),
                                    url = file,
                                    isDefault = t.optBoolean("default", langName.equals("English", ignoreCase = true)),
                                    source = "MegaPlay",
                                ),
                            )
                        }
                    }
                }.getOrDefault(emptyList())
                if (found.isNotEmpty()) return found
            }
        }
        return emptyList()
    }

    private fun fetchOpenSubtitlesByImdb(
        imdbId: String,
        isMovie: Boolean,
        season: Int,
        episode: Int,
    ): List<SubtitleTrack> = runCatching {
        val url = if (isMovie) {
            "$OPENSUBTITLES_BASE/movie/$imdbId.json"
        } else {
            "$OPENSUBTITLES_BASE/series/$imdbId:$season:$episode.json"
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body.string()
            val arr = JSONObject(raw).optJSONArray("subtitles") ?: return emptyList()
            val list = ArrayList<SubtitleTrack>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val subUrl = obj.optString("url").trim()
                if (!subUrl.startsWith("http")) continue
                val langRaw = obj.optString("lang").ifBlank { "eng" }
                val langName = normalizeLanguage(langRaw)
                val code = isoCodeForLanguage(langName)
                list.add(
                    SubtitleTrack(
                        id = "os_${i}_${subUrl.hashCode()}",
                        label = langName,
                        language = langName,
                        langCode = code,
                        url = subUrl,
                        isDefault = langName.equals("English", ignoreCase = true),
                        source = "OpenSubtitles",
                    ),
                )
            }
            list.distinctBy { "${it.language}:${it.url}" }
                .sortedWith(
                    compareByDescending<SubtitleTrack> { it.language.equals("English", ignoreCase = true) }
                        .thenBy { it.language },
                )
        }
    }.getOrDefault(emptyList())
}
