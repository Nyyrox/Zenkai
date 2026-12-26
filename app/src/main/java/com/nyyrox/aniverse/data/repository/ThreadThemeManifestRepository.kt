package com.nyyrox.aniverse.data.repository

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

data class ThreadThemeManifestEntry(
    val id: String,
    val name: String,
    val background: String? = null,
    val overlay: String? = null,
    val animation: String? = null,
    val rarity: String = "common",
    val loop: Boolean = true
) {
    fun resolveUrl(fileOrUrl: String?): String? {
        val raw = fileOrUrl?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        return if (raw.startsWith("http://") || raw.startsWith("https://")) {
            raw
        } else {
            "${ThreadThemeManifestRepository.R2_BASE_URL}$raw"
        }
    }

    fun resolveLocalFallbackAsset(fileOrUrl: String?): String? {
        val raw = fileOrUrl?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val fileName = raw.substringAfterLast('/')
        return if (fileName in ThreadThemeManifestRepository.BUNDLED_ASSET_FILES) {
            "file:///android_asset/thread-themes/$fileName"
        } else null
    }
}

object ThreadThemeManifestRepository {
    const val R2_BASE_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev/media/thread-themes/"
    private const val MANIFEST_URL = "${R2_BASE_URL}themes.json"
    private const val PREFS_NAME = "zenkai_thread_themes_cache"
    private const val KEY_JSON = "themes_json"
    private const val KEY_FETCHED_AT = "themes_fetched_at"
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    val BUNDLED_ASSET_FILES = setOf(
        "blood-moon-bg.webp",
        "winter-frost-bg.webp",
        "crimson-christmas-bg.webp",
        "sakura-moon-bg.webp",
        "celestial-astra-bg.webp",
        "golden-dragon-bg.webp",
        "zenkai-cyber-bg.webp",
        "royal-sovereign-bg.webp",
        "aurora-peaks-bg.webp",
        "lantern-night-bg.webp",
        "firefly-grove-bg.webp",
        "deep-tide-bg.webp",
        "storm-ridge-bg.webp",
        "violet-nebula-bg.webp",
        "sunset-torii-bg.webp",
        "cloud-sea-bg.webp",
        "moon-meadow-bg.webp",
        "first-light-bg.webp",
        "ember-camp-bg.webp",
        "starfall-summit-bg.webp"
    )

    private val defaultEntries = listOf(
        ThreadThemeManifestEntry(
            id = "sunset-torii",
            name = "Sunset Torii",
            background = "sunset-torii-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "cloud-sea",
            name = "Cloud Sea",
            background = "cloud-sea-bg.webp",
            rarity = "common",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "moon-meadow",
            name = "Moon Meadow",
            background = "moon-meadow-bg.webp",
            rarity = "common",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "first-light",
            name = "First Light",
            background = "first-light-bg.webp",
            rarity = "common",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "ember-camp",
            name = "Ember Camp",
            background = "ember-camp-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "starfall-summit",
            name = "Starfall Summit",
            background = "starfall-summit-bg.webp",
            rarity = "epic",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "blood-moon",
            name = "Blood Moon",
            background = "blood-moon-bg.webp",
            rarity = "legendary",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "winter-frost",
            name = "Winter Frost",
            background = "winter-frost-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "crimson-christmas",
            name = "Crimson Christmas",
            background = "crimson-christmas-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "sakura-moon",
            name = "Sakura Moon",
            background = "sakura-moon-bg.webp",
            rarity = "epic",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "celestial-astra",
            name = "Celestial Astra",
            background = "celestial-astra-bg.webp",
            rarity = "legendary",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "golden-dragon",
            name = "Golden Dragon",
            background = "golden-dragon-bg.webp",
            rarity = "legendary",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "zenkai-cyber",
            name = "Zenkai Cyber",
            background = "zenkai-cyber-bg.webp",
            rarity = "epic",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "royal-sovereign",
            name = "Royal Sovereign",
            background = "royal-sovereign-bg.webp",
            rarity = "transcendent",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "aurora-peaks",
            name = "Aurora Peaks",
            background = "aurora-peaks-bg.webp",
            rarity = "epic",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "lantern-night",
            name = "Lantern Night",
            background = "lantern-night-bg.webp",
            rarity = "epic",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "firefly-grove",
            name = "Firefly Grove",
            background = "firefly-grove-bg.webp",
            rarity = "common",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "deep-tide",
            name = "Deep Tide",
            background = "deep-tide-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "storm-ridge",
            name = "Storm Ridge",
            background = "storm-ridge-bg.webp",
            rarity = "rare",
            loop = true
        ),
        ThreadThemeManifestEntry(
            id = "violet-nebula",
            name = "Violet Nebula",
            background = "violet-nebula-bg.webp",
            rarity = "epic",
            loop = true
        )
    )

    var themesById by mutableStateOf<Map<String, ThreadThemeManifestEntry>>(
        defaultEntries.associateBy { it.id }
    )
        private set

    @Volatile
    private var refreshStarted = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun ensureLoaded(context: Context) {
        if (refreshStarted) return
        refreshStarted = true
        val appCtx = context.applicationContext
        scope.launch {
            // 1. Load bundled assets/thread-themes/themes.json + prefs cache first
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedJson = prefs.getString(KEY_JSON, null)
            val assetJson = runCatching {
                appCtx.assets.open("thread-themes/themes.json").bufferedReader().use { it.readText() }
            }.getOrNull()

            val merged = defaultEntries.associateBy { it.id }.toMutableMap()
            parseJsonArray(assetJson).forEach { merged[it.id] = it }
            parseJsonArray(cachedJson).forEach { merged[it.id] = it }
            withContext(Dispatchers.Main) {
                themesById = merged.toMap()
            }

            // 2. Refresh from R2 if TTL expired
            val lastFetch = prefs.getLong(KEY_FETCHED_AT, 0L)
            if (System.currentTimeMillis() - lastFetch < CACHE_TTL_MS && !cachedJson.isNullOrBlank()) {
                return@launch
            }
            val remoteJson = runCatching {
                val req = Request.Builder().url(MANIFEST_URL).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
            }.getOrNull()

            if (!remoteJson.isNullOrBlank()) {
                val remoteEntries = parseJsonArray(remoteJson)
                if (remoteEntries.isNotEmpty()) {
                    prefs.edit()
                        .putString(KEY_JSON, remoteJson)
                        .putLong(KEY_FETCHED_AT, System.currentTimeMillis())
                        .apply()
                    val updated = merged.toMutableMap()
                    remoteEntries.forEach { updated[it.id] = it }
                    withContext(Dispatchers.Main) {
                        themesById = updated.toMap()
                    }
                }
            }
        }
    }

    fun get(id: String?): ThreadThemeManifestEntry? {
        val key = id?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "none" && it != "null" }
            ?: return null
        val normalized = key.replace('_', '-')
        return themesById[key] ?: themesById[normalized]
    }

    private fun parseJsonArray(raw: String?): List<ThreadThemeManifestEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim().lowercase()
                    if (id.isBlank()) continue
                    add(
                        ThreadThemeManifestEntry(
                            id = id,
                            name = obj.optString("name", id),
                            background = obj.optString("background", "").takeIf { it.isNotBlank() && it != "null" },
                            overlay = obj.optString("overlay", "").takeIf { it.isNotBlank() && it != "null" },
                            animation = obj.optString("animation", "").takeIf { it.isNotBlank() && it != "null" },
                            rarity = obj.optString("rarity", "common"),
                            loop = obj.optBoolean("loop", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
