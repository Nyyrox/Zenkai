package com.nyyrox.zenkai.helper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class HelperDub(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    val detailPath: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("selected", selected)
        if (!detailPath.isNullOrBlank()) put("detailPath", detailPath)
    }
}

data class HelperStream(
    val quality: String,
    val resolutionNum: Int? = null,
    val format: String = "mp4",
    val size: Long? = null,
    val sizeLabel: String? = null,
    val duration: Double? = null,
    val streamUrl: String,
    val downloadUrl: String,
    val downloadFileName: String? = null,
    val headers: Map<String, String> = emptyMap()
)

data class HelperSubtitle(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val source: String = "MovieBox"
)

data class HelperStreamResult(
    val success: Boolean,
    val server: String,
    val title: String,
    val subjectId: String = "",
    val streamUrl: String,
    val downloadUrl: String? = null,
    val downloadFileName: String? = null,
    val quality: String,
    val format: String = "mp4",
    val duration: Double? = null,
    val dubs: List<HelperDub> = emptyList(),
    val streams: List<HelperStream> = emptyList(),
    val subtitles: List<HelperSubtitle> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val referer: String = "",
    val error: String? = null
)

data class ExtractedVideoLink(
    val source: String,
    val label: String,
    val url: String,
    val qualityLabel: String,
    val resolutionNum: Int,
    val format: String = "mp4",
    val headers: Map<String, String> = emptyMap(),
    val isSeekable: Boolean = false,
    val responseMs: Long = Long.MAX_VALUE
)

object HelperHttp {
    const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"
    const val MOBILE_WEB_UA =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/154.0.0.0 Mobile Safari/537.36"

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 128
            maxRequestsPerHost = 24
        })
        .connectionPool(ConnectionPool(24, 3, TimeUnit.MINUTES))
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val noRedirectClient: OkHttpClient = sharedClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
}

object HelperTmdbClient {
    private const val TMDB_VERCEL_BASE = "https://aniversee.vercel.app/api/tmdb"
    private const val TMDB_DIRECT_API_BASE = "https://api.themoviedb.org/3"
    private const val TMDB_BEARER_TOKEN =
        "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiJjN2RiNjE2OWJmZGQzZmM5ZjdkZDZjNDRlYThhZDEwMCIsIm5iZiI6MTc5NDM3NjY0MC40MDYwMDAxLCJzdWIiOiI2YWY0MDNjOWI4YTRlMzU1YjYzNGVkOTciLCJzY29wZXMiOlsicmVhZCJdLCJ2ZXJzaW9uIjoxfQ.ww3C_pAWxT63xXVM90Akq8aSEyFhmyA5VaobbE-E0y4"

    suspend fun get(path: String, query: String = ""): String? = withContext(Dispatchers.IO) {
        val normPath = if (path.startsWith("/")) path else "/$path"
        val cleanQuery = query.trimStart('?', '&')
        val suffix = if (cleanQuery.isNotBlank()) "?$cleanQuery" else ""

        runCatching {
            val req = Request.Builder()
                .url("$TMDB_DIRECT_API_BASE$normPath$suffix")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $TMDB_BEARER_TOKEN")
                .get()
                .build()
            HelperHttp.sharedClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    if (body.isNotBlank()) return@withContext body
                }
            }
        }

        runCatching {
            val req = Request.Builder()
                .url("$TMDB_VERCEL_BASE$normPath$suffix")
                .header("Accept", "application/json")
                .get()
                .build()
            HelperHttp.sharedClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    if (body.isNotBlank()) return@withContext body
                }
            }
        }
        null
    }

    suspend fun resolveImdbId(tmdbId: Int, type: String): String? {
        if (tmdbId <= 0) return null
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        return runCatching {
            val raw = get("/$targetType/$tmdbId/external_ids") ?: return@runCatching null
            JSONObject(raw).optString("imdb_id").takeIf { it.startsWith("tt") }
        }.getOrNull()
    }

    fun normalizeLanguage(raw: String): String {
        val k = raw.trim().lowercase()
        return when {
            k == "en" || k == "eng" || k.startsWith("english") -> "English"
            k == "es" || k == "spa" || k.startsWith("spanish") || k == "esla" -> "Spanish"
            k == "fr" || k == "fre" || k == "fra" || k.startsWith("french") -> "French"
            k == "de" || k == "ger" || k == "deu" || k.startsWith("german") -> "German"
            k == "it" || k == "ita" || k.startsWith("italian") -> "Italian"
            k == "pt" || k == "por" || k == "pob" || k == "ptbr" || k.startsWith("portuguese") -> "Portuguese"
            k == "ar" || k == "ara" || k.startsWith("arabic") -> "Arabic"
            k == "ru" || k == "rus" || k.startsWith("russian") -> "Russian"
            k == "hi" || k == "hin" || k.startsWith("hindi") -> "Hindi"
            k == "ja" || k == "jpn" || k.startsWith("japanese") -> "Japanese"
            k == "ko" || k == "kor" || k.startsWith("korean") -> "Korean"
            k == "zh" || k == "chi" || k == "zho" || k.startsWith("chinese") || k.startsWith("mandarin") -> "Chinese"
            k == "id" || k == "ind" || k.startsWith("indonesian") -> "Indonesian"
            k == "th" || k == "tha" || k.startsWith("thai") -> "Thai"
            k == "vi" || k == "vie" || k.startsWith("vietnamese") -> "Vietnamese"
            k == "tr" || k == "tur" || k.startsWith("turkish") -> "Turkish"
            k == "pl" || k == "pol" || k.startsWith("polish") -> "Polish"
            k == "nl" || k == "dut" || k == "nld" || k.startsWith("dutch") -> "Dutch"
            k == "ta" || k == "tam" || k.startsWith("tamil") -> "Tamil"
            k == "te" || k == "tel" || k.startsWith("telugu") -> "Telugu"
            k == "ml" || k == "mal" || k.startsWith("malayalam") -> "Malayalam"
            k == "bn" || k == "ben" || k.startsWith("bengali") -> "Bengali"
            else -> raw.trim().replaceFirstChar { it.uppercase() }.ifBlank { "English" }
        }
    }

    suspend fun fetchOpenSubtitlesByTmdb(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        imdbId: String? = null
    ): List<HelperSubtitle> = withContext(Dispatchers.IO) {
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val resolvedImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: resolveImdbId(tmdbId, targetType)
            ?: return@withContext emptyList()

        val osUrl = if (targetType == "movie") {
            "https://opensubtitles-v3.strem.io/subtitles/movie/$resolvedImdb.json"
        } else {
            "https://opensubtitles-v3.strem.io/subtitles/series/$resolvedImdb:$season:$episode.json"
        }

        val body = runCatching {
            val req = Request.Builder().url(osUrl).header("Accept", "application/json").get().build()
            HelperHttp.sharedClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body.string() else null
            }
        }.getOrNull() ?: return@withContext emptyList()

        val arr = runCatching { JSONObject(body).optJSONArray("subtitles") }.getOrNull()
            ?: return@withContext emptyList()

        val counts = mutableMapOf<String, Int>()
        val list = mutableListOf<HelperSubtitle>()
        val seenUrls = mutableSetOf<String>()
        for (i in 0 until minOf(arr.length(), 60)) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            if (url.isBlank() || !seenUrls.add(url)) continue
            val langCode = obj.optString("lang", "eng")
            val language = normalizeLanguage(langCode)
            val idx = (counts[language] ?: 0) + 1
            counts[language] = idx
            val label = if (idx > 1) "$language #$idx" else language
            list.add(
                HelperSubtitle(
                    id = obj.optString("id").ifBlank { "os_$i" },
                    label = label,
                    language = language,
                    url = url,
                    source = "OpenSubtitles"
                )
            )
        }
        list
    }
}
