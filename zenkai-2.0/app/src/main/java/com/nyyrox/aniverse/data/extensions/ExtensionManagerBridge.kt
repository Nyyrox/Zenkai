package com.nyyrox.aniverse.data.extensions

import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.settings.CustomExtensionEntry
import com.nyyrox.aniverse.ui2.settings.ExtensionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ExtensionPluginInfo(
    val id: String,
    val name: String,
    val version: String,
    val type: ExtensionType,
    val url: String,
    val description: String = "",
)

/**
 * Lightweight unified runtime bridge for Stremio addon manifests, CS3 repos, and Aniyomi repos.
 * Decoupled cleanly from legacy StreamProxyServer/ZenkaiPlayerEngine.
 */
object ExtensionManagerBridge {
    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun inspectRepo(entry: CustomExtensionEntry): Result<List<ExtensionPluginInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(entry.url)
                    .header("User-Agent", "Zenkai/2.0")
                    .build()
                val raw = http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
                when (entry.type) {
                    ExtensionType.STREMIO -> {
                        val obj = JSONObject(raw)
                        listOf(
                            ExtensionPluginInfo(
                                id = obj.optString("id", entry.id),
                                name = obj.optString("name", entry.name),
                                version = obj.optString("version", "1.0.0"),
                                type = ExtensionType.STREMIO,
                                url = entry.url,
                                description = obj.optString("description", "Stremio addon"),
                            ),
                        )
                    }
                    ExtensionType.CS3, ExtensionType.ANIYOMI -> {
                        val trimmed = raw.trim()
                        val arr = if (trimmed.startsWith("[")) JSONArray(trimmed)
                        else JSONObject(trimmed).optJSONArray("plugins") ?: JSONArray()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val p = arr.optJSONObject(i) ?: continue
                                add(
                                    ExtensionPluginInfo(
                                        id = p.optString("internalName", p.optString("pkg", "${entry.id}_$i")),
                                        name = p.optString("name", "Plugin ${i + 1}"),
                                        version = p.optString("version", "1"),
                                        type = entry.type,
                                        url = p.optString("url", p.optString("apk", entry.url)),
                                        description = p.optString("description", ""),
                                    ),
                                )
                            }
                        }
                    }
                    ExtensionType.BUILTIN -> emptyList()
                }
            }
        }

    suspend fun searchStremioAddon(
        manifestUrl: String,
        query: String,
        media: Media,
    ): List<SearchItem> = withContext(Dispatchers.IO) {
        val base = manifestUrl.removeSuffix("/manifest.json").removeSuffix("/")
        val type = when (media) {
            Media.MOVIES -> "movie"
            Media.SERIES, Media.ANIME -> "series"
            else -> return@withContext emptyList()
        }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$base/catalog/$type/top/search=$encoded.json"
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "Zenkai/2.0").build()
            val body = http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@runCatching emptyList()
                r.body?.string().orEmpty()
            }
            val metas = JSONObject(body).optJSONArray("metas") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until metas.length()) {
                    val m = metas.optJSONObject(i) ?: continue
                    val id = m.optString("id")
                    val title = m.optString("name")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        SearchItem(
                            id = id,
                            media = media,
                            title = title,
                            subtitle = m.optString("releaseInfo", type.replaceFirstChar { it.uppercase() }),
                            imageUrl = m.optString("poster").takeIf { it.isNotBlank() },
                            sourceKey = "stremio:$base",
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
