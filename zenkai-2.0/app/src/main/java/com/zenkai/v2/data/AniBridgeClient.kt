package com.zenkai.v2.data

import android.content.Context
import android.util.JsonReader
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

data class AniBridgeMapping(
    val anilistId: Int,
    val tmdbId: Int?,
    val tmdbKind: MediaKind,
    val season: Int = 1,
    val imdbId: String? = null
)

class AniBridgeClient(
    private val context: Context,
    private val http: HttpClient
) {
    companion object {
        private const val ANIBRIDGE_URL =
            "https://github.com/Nyyrox/anibridge-mappings/releases/download/v3/mappings.min.json"
        private const val ANIBRIDGE_BACKUP_URL =
            "https://raw.githubusercontent.com/Nyyrox/anibridge-mappings/main/data/out/mappings.min.json"
        private const val ANIZIP_URL = "https://api.ani.zip/mappings"
        private const val CACHE_FILE = "anibridge_v3.min.json"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val mappingCache = ConcurrentHashMap<Int, AniBridgeMapping>()
    private val episodeImageCache = ConcurrentHashMap<Int, Map<Int, EpisodeItem>>()
    private val loadMutex = Mutex()
    @Volatile
    private var indexLoaded = false
    private val indexMap = ConcurrentHashMap<Int, AniBridgeMapping>()

    suspend fun ensureIndexLoaded() = withContext(Dispatchers.IO) {
        if (indexLoaded) return@withContext
        loadMutex.withLock {
            if (indexLoaded) return@withLock
            val cacheFile = File(context.filesDir, CACHE_FILE)
            if (!cacheFile.exists() || cacheFile.length() < 10_000L) {
                for (url in listOf(ANIBRIDGE_URL, ANIBRIDGE_BACKUP_URL)) {
                    val ok = runCatching {
                        val text = http.get(url).bodyAsText()
                        if (text.startsWith("{")) {
                            cacheFile.writeText(text)
                            true
                        } else false
                    }.getOrDefault(false)
                    if (ok) break
                }
            }
            if (cacheFile.exists() && cacheFile.length() > 10_000L) {
                runCatching { parseMappingsFile(cacheFile) }
            }
            if (indexMap.isNotEmpty()) {
                indexLoaded = true
            }
        }
    }

    private fun parseMappingsFile(file: File) {
        JsonReader(InputStreamReader(file.inputStream(), "UTF-8")).use { reader ->
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                if (!key.startsWith("anilist:")) {
                    reader.skipValue()
                    continue
                }
                val anilistId = key.removePrefix("anilist:").toIntOrNull()
                if (anilistId == null) {
                    reader.skipValue()
                    continue
                }
                var tmdbShowId: Int? = null
                var tmdbSeason = 1
                var tmdbMovieId: Int? = null
                var imdbId: String? = null

                reader.beginObject()
                while (reader.hasNext()) {
                    val targetKey = reader.nextName()
                    reader.skipValue()
                    when {
                        targetKey.startsWith("tmdb_show:") && tmdbShowId == null -> {
                            val parts = targetKey.split(":")
                            tmdbShowId = parts.getOrNull(1)?.toIntOrNull()
                            tmdbSeason = parts.getOrNull(2)?.removePrefix("s")?.toIntOrNull() ?: 1
                        }
                        targetKey.startsWith("tmdb_movie:") && tmdbMovieId == null -> {
                            tmdbMovieId = targetKey.removePrefix("tmdb_movie:").toIntOrNull()
                        }
                        (targetKey.startsWith("imdb_movie:") || targetKey.startsWith("imdb_show:")) && imdbId == null -> {
                            imdbId = targetKey.split(":").getOrNull(1)
                        }
                    }
                }
                reader.endObject()

                val tmdbId = tmdbShowId ?: tmdbMovieId
                val kind = if (tmdbShowId != null) MediaKind.SERIES else MediaKind.MOVIE
                if (tmdbId != null) {
                    indexMap[anilistId] = AniBridgeMapping(
                        anilistId = anilistId,
                        tmdbId = tmdbId,
                        tmdbKind = kind,
                        season = tmdbSeason,
                        imdbId = imdbId
                    )
                }
            }
            reader.endObject()
        }
    }

    suspend fun resolve(anilistId: Int): AniBridgeMapping? = withContext(Dispatchers.IO) {
        mappingCache[anilistId]?.takeIf { it.tmdbId != null }?.let { return@withContext it }
        ensureIndexLoaded()
        indexMap[anilistId]?.let {
            mappingCache[anilistId] = it
            return@withContext it
        }

        // Fast per-anime fallback via api.ani.zip (also caches episode images)
        val body = runCatching {
            http.get("$ANIZIP_URL?anilist_id=$anilistId").bodyAsText()
        }.getOrNull() ?: return@withContext null

        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return@withContext null

        val mappingsObj = root["mappings"] as? JsonObject
        val tmdbId = (mappingsObj?.get("themoviedb_id") as? JsonPrimitive)?.intOrNull
        val typeStr = (mappingsObj?.get("type") as? JsonPrimitive)?.contentOrNull.orEmpty()
        val imdbId = (mappingsObj?.get("imdb_id") as? JsonPrimitive)?.contentOrNull
        val kind = if (typeStr.equals("MOVIE", ignoreCase = true)) MediaKind.MOVIE else MediaKind.SERIES

        // Parse episode images & titles from ani.zip
        val epsObj = root["episodes"] as? JsonObject
        if (epsObj != null) {
            val epMap = HashMap<Int, EpisodeItem>()
            for ((epKey, epEl) in epsObj) {
                val epNum = epKey.toIntOrNull() ?: continue
                val obj = epEl as? JsonObject ?: continue
                val img = (obj["image"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val titleObj = obj["title"] as? JsonObject
                val epTitle = (titleObj?.get("en") as? JsonPrimitive)?.contentOrNull
                    ?: (titleObj?.get("x-jat") as? JsonPrimitive)?.contentOrNull
                    ?: "Episode $epNum"
                val overview = (obj["overview"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val runtime = (obj["length"] as? JsonPrimitive)?.intOrNull
                epMap[epNum] = EpisodeItem(
                    number = epNum,
                    title = epTitle,
                    overview = overview,
                    stillUrl = img,
                    runtimeMin = runtime
                )
            }
            if (epMap.isNotEmpty()) {
                episodeImageCache[anilistId] = epMap
            }
        }

        val result = AniBridgeMapping(
            anilistId = anilistId,
            tmdbId = tmdbId,
            tmdbKind = kind,
            season = 1,
            imdbId = imdbId
        )
        mappingCache[anilistId] = result
        result
    }

    fun getCachedEpisodeMap(anilistId: Int): Map<Int, EpisodeItem> =
        episodeImageCache[anilistId].orEmpty()
}
