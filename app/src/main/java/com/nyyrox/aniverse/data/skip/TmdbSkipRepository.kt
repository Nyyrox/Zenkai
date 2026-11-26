package com.nyyrox.aniverse.data.skip

import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Fetches community-verified intro, recap, credits/outro, and preview skip intervals
 * for TMDB movies and TV series using TheIntroDB v2 (tmdb_id) and IntroDB.app (imdb_id).
 */
object TmdbSkipRepository {

    private const val THEINTRODB_V2_BASE = "https://api.theintrodb.org/v2/media"
    private const val INTRODB_APP_BASE = "https://api.introdb.app/segments"

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    internal data class RawSegment(
        val startMs: Long,
        val endMs: Long?, // null means "until end of video" (resolved once durationMs is known)
        val skipType: String
    )

    private val cache = ConcurrentHashMap<String, List<RawSegment>>()

    suspend fun getSkipTimes(
        tmdbId: Int,
        imdbId: String? = null,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        durationMs: Long = 0L
    ): List<SkipInterval> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0 && imdbId.isNullOrBlank()) return@withContext emptyList()

        val safeSeason = season.coerceAtLeast(1)
        val safeEp = episode.coerceAtLeast(1)
        val effImdb = imdbId?.takeIf { it.startsWith("tt") }
            ?: if (tmdbId > 0) {
                runCatching {
                    SubtitleRepository.resolveImdbIdForTmdb(tmdbId, if (isTv) "tv" else "movie")
                }.getOrNull()
            } else null

        val cacheKey = "${if (isTv) "tv" else "movie"}:$tmdbId:${effImdb.orEmpty()}:$safeSeason:$safeEp"
        val cached = cache[cacheKey]
        if (cached != null) {
            return@withContext materializeIntervals(cached, durationMs)
        }

        val rawSegments = coroutineScope {
            val theIntroDeferred = if (tmdbId > 0) {
                async { fetchFromTheIntroDbV2(tmdbId, isTv, safeSeason, safeEp) }
            } else null

            val introDbDeferred = if (!effImdb.isNullOrBlank()) {
                async { fetchFromIntroDbApp(effImdb, isTv, safeSeason, safeEp) }
            } else null

            val primary = runCatching { theIntroDeferred?.await() }.getOrNull()
            val secondary = runCatching { introDbDeferred?.await() }.getOrNull()

            if (primary == null && secondary == null) {
                return@coroutineScope null
            }
            mergeRawSegments(primary.orEmpty(), secondary.orEmpty())
        }

        if (rawSegments != null) {
            cache[cacheKey] = rawSegments
            return@withContext materializeIntervals(rawSegments, durationMs)
        }
        emptyList()
    }

    private fun fetchFromTheIntroDbV2(
        tmdbId: Int,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): List<RawSegment>? {
        val url = if (isTv) {
            "$THEINTRODB_V2_BASE?tmdb_id=$tmdbId&season=$season&episode=$episode"
        } else {
            "$THEINTRODB_V2_BASE?tmdb_id=$tmdbId"
        }
        return executeGet(url)?.let { body -> parseTheIntroDbJson(body) }
    }

    private fun fetchFromIntroDbApp(
        imdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): List<RawSegment>? {
        val url = if (isTv) {
            "$INTRODB_APP_BASE?imdb_id=$imdbId&season=$season&episode=$episode"
        } else {
            "$INTRODB_APP_BASE?imdb_id=$imdbId&is_movie=true"
        }
        return executeGet(url)?.let { body -> parseIntroDbAppJson(body) }
    }

    private fun executeGet(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Zenkai/1.7")
                .build()
            client.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> resp.body.string()
                    404 -> "{}"
                    else -> null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.longOrNullField(key: String): Long? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return runCatching { el.jsonPrimitive.longOrNull }.getOrNull()
    }

    private fun JsonObject.doubleOrNullField(key: String): Double? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return runCatching { el.jsonPrimitive.doubleOrNull }.getOrNull()
    }

    internal fun parseTheIntroDbJson(raw: String): List<RawSegment> {
        val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RawSegment>()

        fun parseArray(key: String, skipType: String) {
            val arrEl = root[key] ?: return
            if (arrEl is JsonNull) return
            val arr = runCatching { arrEl.jsonArray }.getOrNull() ?: return
            for (el in arr) {
                val item = runCatching { el.jsonObject }.getOrNull() ?: continue
                val startMs = item.longOrNullField("start_ms")?.coerceAtLeast(0L) ?: 0L
                val rawEnd = item["end_ms"]
                val hasNonNullEnd = rawEnd != null && rawEnd !is JsonNull
                val endMs = item.longOrNullField("end_ms")?.takeIf { it > 0L }
                if (hasNonNullEnd && endMs == null) continue // skip placeholder {"start_ms":0,"end_ms":0}
                if (endMs != null && endMs - startMs < 4_000L) continue
                out += RawSegment(startMs = startMs, endMs = endMs, skipType = skipType)
            }
        }

        parseArray("intro", "op")
        parseArray("recap", "recap")
        parseArray("credits", "ed")
        parseArray("outro", "ed")
        parseArray("preview", "preview")
        return out
    }

    internal fun parseIntroDbAppJson(raw: String): List<RawSegment> {
        val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RawSegment>()

        fun parseObj(key: String, skipType: String) {
            val objEl = root[key] ?: return
            if (objEl is JsonNull) return
            val obj = runCatching { objEl.jsonObject }.getOrNull() ?: return
            val startMs = obj.longOrNullField("start_ms")?.coerceAtLeast(0L)
                ?: obj.doubleOrNullField("start_sec")?.let { (it * 1000.0).toLong().coerceAtLeast(0L) }
                ?: 0L
            val endMs = obj.longOrNullField("end_ms")?.takeIf { it > 0L }
                ?: obj.doubleOrNullField("end_sec")?.takeIf { it > 0.0 }?.let { (it * 1000.0).toLong() }
            if (endMs != null && endMs - startMs < 4_000L) return
            if (endMs == null && startMs == 0L) return
            out += RawSegment(startMs = startMs, endMs = endMs, skipType = skipType)
        }

        parseObj("intro", "op")
        parseObj("recap", "recap")
        parseObj("outro", "ed")
        parseObj("credits", "ed")
        return out
    }

    internal fun mergeRawSegments(
        primary: List<RawSegment>,
        secondary: List<RawSegment>
    ): List<RawSegment> {
        val merged = mutableListOf<RawSegment>()
        merged.addAll(primary)
        val presentTypes = primary.map { it.skipType.lowercase(Locale.US) }.toSet()
        for (seg in secondary) {
            if (seg.skipType.lowercase(Locale.US) !in presentTypes) {
                merged.add(seg)
            }
        }
        return merged.sortedBy { it.startMs }
    }

    internal fun materializeIntervals(
        raw: List<RawSegment>,
        durationMs: Long
    ): List<SkipInterval> {
        if (raw.isEmpty()) return emptyList()
        val out = mutableListOf<SkipInterval>()
        for (seg in raw) {
            val start = seg.startMs.coerceAtLeast(0L)
            val resolvedEnd = when {
                seg.endMs != null -> {
                    if (durationMs > 0L) seg.endMs.coerceAtMost(durationMs) else seg.endMs
                }
                durationMs > start + 4_000L -> durationMs
                else -> continue
            }
            if (resolvedEnd - start < 4_000L) continue
            if (durationMs > 0L && start >= durationMs - 1_000L) continue
            out += SkipInterval(
                startTimeMs = start,
                endTimeMs = resolvedEnd,
                skipType = seg.skipType
            )
        }
        return out.sortedBy { it.startTimeMs }
    }
}
