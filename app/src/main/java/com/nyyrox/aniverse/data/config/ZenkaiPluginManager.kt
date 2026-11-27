package com.nyyrox.aniverse.data.config

import android.content.Context
import android.content.SharedPreferences
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

enum class PluginCategory(val label: String) {
    DIRECT_EXTRACTOR("Direct Hosts"),
    STREAM_API("Multi-API"),
    EMBED_DECRYPTOR("AES Decrypt + Sniffer Fallback")
}

data class ZenkaiPluginSpec(
    val id: String,
    val name: String,
    val description: String,
    val category: PluginCategory,
    val urlKey: String = "",
    val defaultBaseUrl: String = "",
    val defaultSearchPath: String = "",
    val defaultArticleSelector: String = "",
    val defaultLinkSelector: String = "",
    val tags: List<String> = emptyList(),
    val isDirectServer: Boolean = true,
    val supportsDirectDecrypt: Boolean = false,
    val supportsFallbackSniffer: Boolean = false,
    val requiresToken: Boolean = false,
    val defaultPriority: Int = 100
)

data class PluginRuleOverride(
    val baseUrl: String? = null,
    val searchPath: String? = null,
    val articleSelector: String? = null,
    val linkSelector: String? = null,
    val version: String? = null,
    val sourceRepo: String? = null
)

data class ZenkaiPluginState(
    val spec: ZenkaiPluginSpec,
    val enabled: Boolean = true,
    val priority: Int = spec.defaultPriority,
    val activeBaseUrl: String = spec.defaultBaseUrl,
    val customOverride: PluginRuleOverride? = null,
    val remoteOverride: PluginRuleOverride? = null,
    val hasRemoteUpdate: Boolean = false,
    val isTokenMissing: Boolean = false
) {
    val effectiveRule: PluginRuleOverride
        get() = PluginRuleOverride(
            baseUrl = customOverride?.baseUrl?.takeIf { it.startsWith("http") }
                ?: remoteOverride?.baseUrl?.takeIf { it.startsWith("http") }
                ?: spec.defaultBaseUrl.takeIf { it.isNotBlank() },
            searchPath = customOverride?.searchPath?.takeIf { it.isNotBlank() }
                ?: remoteOverride?.searchPath?.takeIf { it.isNotBlank() }
                ?: spec.defaultSearchPath.takeIf { it.isNotBlank() },
            articleSelector = customOverride?.articleSelector?.takeIf { it.isNotBlank() }
                ?: remoteOverride?.articleSelector?.takeIf { it.isNotBlank() }
                ?: spec.defaultArticleSelector.takeIf { it.isNotBlank() },
            linkSelector = customOverride?.linkSelector?.takeIf { it.isNotBlank() }
                ?: remoteOverride?.linkSelector?.takeIf { it.isNotBlank() }
                ?: spec.defaultLinkSelector.takeIf { it.isNotBlank() },
            version = remoteOverride?.version ?: "1.0",
            sourceRepo = remoteOverride?.sourceRepo ?: "Built-in"
        )
}

data class PluginRepoSource(
    val id: String,
    val name: String,
    val url: String,
    val kind: String = "auto", // "csx_urls", "cs_plugins", "zenkai_manifest", "auto"
    val isBuiltin: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val discoveredCount: Int = 0,
    val lastError: String? = null
)

data class ExternalRepoPluginEntry(
    val name: String,
    val internalName: String,
    val version: Int = 1,
    val description: String = "",
    val authors: List<String> = emptyList(),
    val status: Int = 1,
    val downloadUrl: String = "",
    val iconUrl: String = "",
    val repoName: String = "",
    val mappedBuiltinId: String? = null
)

/**
 * Hot-swappable Plugin & Extension Rule Engine for Zenkai.
 *
 * Replaces static hardcoded mirrors/endpoints with:
 * - Remotely syncable JSON domain + API + CSS selector overrides (hot-swappable without APK rebuilds)
 * - Multi-repo plugin catalog support (CSX urls.json, CloudStream plugins.json repos, custom Zenkai JSON manifests)
 * - Per-plugin enable/disable toggles, custom URL/CSS selector overrides, and API tokens (ShowBox/WyzieSubs/MultiDecrypt)
 * - Direct AES/HTTP decrypt-first toggle with seamless StreamSniffer WebView fallback.
 */
object ZenkaiPluginManager {
    private const val PREFS_NAME = "zenkai_plugins_registry"
    private const val KEY_REPOS = "repos_json"
    private const val KEY_ENABLED_PREFIX = "enabled_"
    private const val KEY_CUSTOM_PREFIX = "custom_"
    private const val KEY_REMOTE_PREFIX = "remote_"
    private const val KEY_DIRECT_DECRYPT_FIRST = "direct_decrypt_first"
    private const val KEY_UNVERIFIED_CDN_FALLBACK = "unverified_cdn_fallback"
    private const val KEY_MULTI_DECRYPT_API = "multi_decrypt_api"
    private const val KEY_SHOWBOX_TOKEN = "showbox_token"
    private const val KEY_WYZIE_SUBS_KEY = "wyzie_subs_key"

    const val CSX_URLS_MANIFEST = "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json"
    const val CSX_REPO_MANIFEST = "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/plugins.json"
    const val PHISHER_REPO_MANIFEST = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/plugins.json"
    const val DEFAULT_MULTI_DECRYPT_API = "https://enc-dec.app/api"

    val builtinSpecs: List<ZenkaiPluginSpec> = listOf(
        ZenkaiPluginSpec(
            id = "moviebox",
            name = "MovieBox",
            description = "Fast native multi-audio & subtitles resolver with cascade fallback",
            category = PluginCategory.DIRECT_EXTRACTOR,
            tags = listOf("Direct", "Multi audio"),
            defaultPriority = 10
        ),
        ZenkaiPluginSpec(
            id = "uhdmovies",
            name = "UHDMovies",
            description = "4K/2K HDR10, Dolby Vision, TrueHD Atmos & DD+ 5.1 via DriveSeed",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "uhdmovies",
            defaultBaseUrl = "https://uhdmovies.ceo",
            defaultSearchPath = "/search/{query}",
            defaultArticleSelector = "article div.entry-image a[href], h2.entry-title a[href]",
            defaultLinkSelector = "div.entry-content p",
            tags = listOf("4K/2K", "HDR", "5.1 Audio"),
            defaultPriority = 20
        ),
        ZenkaiPluginSpec(
            id = "4khdhub",
            name = "4KHDHub",
            description = "4K HDR / Atmos / Dual Audio movies & SxxExx TV packs",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "4khdhub",
            defaultBaseUrl = "https://4khdhub.one",
            defaultSearchPath = "/?s={query}",
            defaultArticleSelector = "div.card-grid > a[href]",
            defaultLinkSelector = "div.download-item a[href], div.episode-download-item a[href]",
            tags = listOf("4K HDR", "Atmos/5.1", "Dual Audio"),
            defaultPriority = 30
        ),
        ZenkaiPluginSpec(
            id = "streamplay",
            name = "StreamPlay Multi-API",
            description = "Combines MoveNerds multi-language HLS + VadaPav 4K HDR/Remux MKV",
            category = PluginCategory.STREAM_API,
            tags = listOf("MoveNerds HLS", "VadaPav 4K HDR"),
            defaultPriority = 40
        ),
        ZenkaiPluginSpec(
            id = "vaplayer",
            name = "VaPlayer",
            description = "Pure JSON HLS & subtitle API (NextGen CloudFabric)",
            category = PluginCategory.STREAM_API,
            urlKey = "vaplayer",
            defaultBaseUrl = "https://streamdata.vaplayer.ru",
            tags = listOf("Direct HLS", "Multi Subs"),
            defaultPriority = 45
        ),
        ZenkaiPluginSpec(
            id = "hdhub4u",
            name = "HDHub4u",
            description = "Pingora Typesense + title-verified Dual Audio 4K/1080p hosts",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "hdhub4u",
            defaultBaseUrl = "https://new17.hdhub4u.cl",
            defaultArticleSelector = "h1.page-title, h2.kno-ecr-pt",
            tags = listOf("IMDb", "Dual Audio", "4K"),
            defaultPriority = 50
        ),
        ZenkaiPluginSpec(
            id = "moviesdrive",
            name = "MoviesDrive",
            description = "Typesense search + HubCloud / GDFlix high-bitrate dual audio",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "moviesdrive",
            defaultBaseUrl = "https://new5.moviesdrive.cyou",
            defaultSearchPath = "/search.php?q={query}&per_page=20",
            tags = listOf("IMDb", "4K", "Series"),
            defaultPriority = 60
        ),
        ZenkaiPluginSpec(
            id = "moviesmod",
            name = "MoviesMod",
            description = "Hindi & English dual-audio archives and multi-season packs",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "moviesmod",
            defaultBaseUrl = "https://moviesmod.free",
            defaultSearchPath = "/search/{query}",
            defaultArticleSelector = "#content_box article > a",
            tags = listOf("Dual Audio", "Multi-Season"),
            defaultPriority = 65
        ),
        ZenkaiPluginSpec(
            id = "dudefilms",
            name = "DudeFilms",
            description = "Hollywood & Hindi dual audio via DFLinks & Workers CDN",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "dudefilms",
            defaultBaseUrl = "https://dudefilms.tours",
            tags = listOf("Dual Audio", "Multi Audio"),
            defaultPriority = 70
        ),
        ZenkaiPluginSpec(
            id = "bollyflix",
            name = "Bollyflix",
            description = "Hindi & Dual Audio fast CDN direct links",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "bollyflix",
            defaultBaseUrl = "https://new1.bollyflix.tours",
            tags = listOf("Hindi", "Dual Audio"),
            defaultPriority = 80
        ),
        ZenkaiPluginSpec(
            id = "rogmovies",
            name = "RogMovies",
            description = "Bollywood & Hindi Dubbed series/movies CDN",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "rogmovies",
            defaultBaseUrl = "https://rogmovies.beauty",
            tags = listOf("Dual Audio", "Hindi", "CDN"),
            defaultPriority = 90
        ),
        ZenkaiPluginSpec(
            id = "showbox",
            name = "ShowBox / FebBox",
            description = "Original 4K / high-bitrate streams (requires optional FebBox ui cookie)",
            category = PluginCategory.DIRECT_EXTRACTOR,
            urlKey = "showbox",
            defaultBaseUrl = "https://showbox.media",
            tags = listOf("4K ORG", "Token"),
            requiresToken = true,
            defaultPriority = 95
        ),
        ZenkaiPluginSpec(
            id = "vidlink",
            name = "VidLink (Iron Man)",
            description = "Direct enc-dec HTTP AES extraction with WebView Sniffer fallback",
            category = PluginCategory.EMBED_DECRYPTOR,
            urlKey = "vidlink",
            defaultBaseUrl = "https://vidlink.pro",
            tags = listOf("4K", "AES HTTP", "Fallback"),
            isDirectServer = false,
            supportsDirectDecrypt = true,
            supportsFallbackSniffer = true,
            defaultPriority = 110
        ),
        ZenkaiPluginSpec(
            id = "vidfast",
            name = "VidFast (Hawkeye)",
            description = "Direct enc-vidfast extraction with WebView Sniffer fallback",
            category = PluginCategory.EMBED_DECRYPTOR,
            urlKey = "vidfast",
            defaultBaseUrl = "https://vidfast.vc",
            tags = listOf("4K", "Fast", "Fallback"),
            isDirectServer = false,
            supportsDirectDecrypt = true,
            supportsFallbackSniffer = true,
            defaultPriority = 120
        ),
        ZenkaiPluginSpec(
            id = "vidcore",
            name = "VidCore (Hulk)",
            description = "Direct enc-vidcore multi-server extraction with Sniffer fallback",
            category = PluginCategory.EMBED_DECRYPTOR,
            urlKey = "vidcore",
            defaultBaseUrl = "https://vidcore.io",
            tags = listOf("HD", "AES HTTP", "Fallback"),
            isDirectServer = false,
            supportsDirectDecrypt = true,
            supportsFallbackSniffer = true,
            defaultPriority = 130
        ),
        ZenkaiPluginSpec(
            id = "vidzee",
            name = "VidZee (Captain America)",
            description = "Local AES-CBC decryptor with WebView Sniffer fallback",
            category = PluginCategory.EMBED_DECRYPTOR,
            urlKey = "vidzee",
            defaultBaseUrl = "https://player.vidzee.wtf",
            tags = listOf("Multi audio", "Local AES", "Fallback"),
            isDirectServer = false,
            supportsDirectDecrypt = true,
            supportsFallbackSniffer = true,
            defaultPriority = 140
        )
    )

    private val defaultRepos = listOf(
        PluginRepoSource(
            id = "csx_urls",
            name = "CSX Live Domain Mirrors",
            url = CSX_URLS_MANIFEST,
            kind = "csx_urls",
            isBuiltin = true
        ),
        PluginRepoSource(
            id = "csx_repo",
            name = "SaurabhKaperwan CSX Repo",
            url = CSX_REPO_MANIFEST,
            kind = "cs_plugins",
            isBuiltin = true
        ),
        PluginRepoSource(
            id = "phisher_repo",
            name = "Phisher98 Extensions Repo",
            url = PHISHER_REPO_MANIFEST,
            kind = "cs_plugins",
            isBuiltin = true
        )
    )

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _plugins = MutableStateFlow<List<ZenkaiPluginState>>(emptyList())
    val plugins: StateFlow<List<ZenkaiPluginState>> = _plugins.asStateFlow()

    private val _repos = MutableStateFlow<List<PluginRepoSource>>(defaultRepos)
    val repos: StateFlow<List<PluginRepoSource>> = _repos.asStateFlow()

    private val _externalEntries = MutableStateFlow<List<ExternalRepoPluginEntry>>(emptyList())
    val externalEntries: StateFlow<List<ExternalRepoPluginEntry>> = _externalEntries.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _directDecryptFirst = MutableStateFlow(true)
    val directDecryptFirst: StateFlow<Boolean> = _directDecryptFirst.asStateFlow()

    private val _unverifiedCdnFallback = MutableStateFlow(true)
    val unverifiedCdnFallback: StateFlow<Boolean> = _unverifiedCdnFallback.asStateFlow()

    private val _multiDecryptApiBase = MutableStateFlow(DEFAULT_MULTI_DECRYPT_API)
    val multiDecryptApiBase: StateFlow<String> = _multiDecryptApiBase.asStateFlow()

    private val _showboxToken = MutableStateFlow("")
    val showboxToken: StateFlow<String> = _showboxToken.asStateFlow()

    private val _wyzieSubsKey = MutableStateFlow("")
    val wyzieSubsKey: StateFlow<String> = _wyzieSubsKey.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = p
            _directDecryptFirst.value = p.getBoolean(KEY_DIRECT_DECRYPT_FIRST, true)
            _unverifiedCdnFallback.value = p.getBoolean(KEY_UNVERIFIED_CDN_FALLBACK, true)
            _multiDecryptApiBase.value = p.getString(KEY_MULTI_DECRYPT_API, DEFAULT_MULTI_DECRYPT_API)
                ?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http") } ?: DEFAULT_MULTI_DECRYPT_API
            _showboxToken.value = p.getString(KEY_SHOWBOX_TOKEN, "").orEmpty().trim()
            _wyzieSubsKey.value = p.getString(KEY_WYZIE_SUBS_KEY, "").orEmpty().trim()
            loadReposFromPrefs(p)
            rebuildPluginStates()
        }
    }

    private fun loadReposFromPrefs(p: SharedPreferences) {
        val raw = p.getString(KEY_REPOS, null)
        if (raw.isNullOrBlank()) {
            _repos.value = defaultRepos
            return
        }
        val custom = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val url = o.optString("url").trim()
                if (!url.startsWith("http")) return@mapNotNull null
                PluginRepoSource(
                    id = o.optString("id").ifBlank { "repo_$idx" },
                    name = o.optString("name").ifBlank { url.substringAfter("//").substringBefore("/") },
                    url = url,
                    kind = o.optString("kind", "auto"),
                    isBuiltin = o.optBoolean("isBuiltin", false),
                    lastSyncedAtMs = o.optLong("lastSyncedAtMs", 0L),
                    discoveredCount = o.optInt("discoveredCount", 0),
                    lastError = o.optString("lastError").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
        val merged = (defaultRepos.map { def ->
            custom.firstOrNull { it.url.equals(def.url, true) }?.copy(isBuiltin = true) ?: def
        } + custom.filter { c -> defaultRepos.none { it.url.equals(c.url, true) } })
        _repos.value = merged
    }

    private fun persistRepos() {
        val p = prefs ?: return
        val arr = JSONArray()
        _repos.value.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("url", r.url)
                put("kind", r.kind)
                put("isBuiltin", r.isBuiltin)
                put("lastSyncedAtMs", r.lastSyncedAtMs)
                put("discoveredCount", r.discoveredCount)
                put("lastError", r.lastError.orEmpty())
            })
        }
        p.edit().putString(KEY_REPOS, arr.toString()).apply()
    }

    private fun readOverride(p: SharedPreferences, key: String): PluginRuleOverride? {
        val raw = p.getString(key, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            PluginRuleOverride(
                baseUrl = o.optString("baseUrl").takeIf { it.isNotBlank() },
                searchPath = o.optString("searchPath").takeIf { it.isNotBlank() },
                articleSelector = o.optString("articleSelector").takeIf { it.isNotBlank() },
                linkSelector = o.optString("linkSelector").takeIf { it.isNotBlank() },
                version = o.optString("version").takeIf { it.isNotBlank() },
                sourceRepo = o.optString("sourceRepo").takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }

    private fun writeOverride(p: SharedPreferences, key: String, ov: PluginRuleOverride?) {
        if (ov == null) {
            p.edit().remove(key).apply()
            return
        }
        val o = JSONObject().apply {
            ov.baseUrl?.let { put("baseUrl", it) }
            ov.searchPath?.let { put("searchPath", it) }
            ov.articleSelector?.let { put("articleSelector", it) }
            ov.linkSelector?.let { put("linkSelector", it) }
            ov.version?.let { put("version", it) }
            ov.sourceRepo?.let { put("sourceRepo", it) }
        }
        p.edit().putString(key, o.toString()).apply()
    }

    private fun rebuildPluginStates() {
        val p = prefs
        val sbTok = _showboxToken.value
        val states = builtinSpecs.map { spec ->
            val enabled = p?.getBoolean(KEY_ENABLED_PREFIX + spec.id, true) ?: true
            val customOv = p?.let { readOverride(it, KEY_CUSTOM_PREFIX + spec.id) }
            val remoteOv = p?.let { readOverride(it, KEY_REMOTE_PREFIX + spec.id) }
            val effectiveUrl = customOv?.baseUrl?.takeIf { it.startsWith("http") }
                ?: remoteOv?.baseUrl?.takeIf { it.startsWith("http") }
                ?: spec.defaultBaseUrl
            ZenkaiPluginState(
                spec = spec,
                enabled = enabled,
                priority = spec.defaultPriority,
                activeBaseUrl = effectiveUrl,
                customOverride = customOv,
                remoteOverride = remoteOv,
                hasRemoteUpdate = false,
                isTokenMissing = spec.requiresToken && sbTok.isBlank()
            )
        }.sortedBy { it.priority }
        _plugins.value = states
    }

    fun isPluginEnabled(pluginId: String): Boolean {
        val norm = pluginId.lowercase().trim()
        val p = prefs
        if (p != null) {
            return p.getBoolean(KEY_ENABLED_PREFIX + norm, true)
        }
        return _plugins.value.firstOrNull { it.spec.id == norm }?.enabled ?: true
    }

    fun setPluginEnabled(context: Context, pluginId: String, enabled: Boolean) {
        init(context)
        val norm = pluginId.lowercase().trim()
        prefs?.edit()?.putBoolean(KEY_ENABLED_PREFIX + norm, enabled)?.apply()
        rebuildPluginStates()
    }

    fun saveCustomRuleOverride(context: Context, pluginId: String, override: PluginRuleOverride?) {
        init(context)
        val p = prefs ?: return
        val norm = pluginId.lowercase().trim()
        writeOverride(p, KEY_CUSTOM_PREFIX + norm, override)
        rebuildPluginStates()
    }

    fun getPluginRule(pluginId: String): PluginRuleOverride? {
        val norm = pluginId.lowercase().trim()
        val st = _plugins.value.firstOrNull { it.spec.id == norm }
        if (st != null) return st.effectiveRule
        val spec = builtinSpecs.firstOrNull { it.id == norm } ?: return null
        return PluginRuleOverride(
            baseUrl = spec.defaultBaseUrl.takeIf { it.isNotBlank() },
            searchPath = spec.defaultSearchPath.takeIf { it.isNotBlank() },
            articleSelector = spec.defaultArticleSelector.takeIf { it.isNotBlank() },
            linkSelector = spec.defaultLinkSelector.takeIf { it.isNotBlank() }
        )
    }

    fun getEffectiveBaseUrl(urlKey: String): String? {
        val k = urlKey.lowercase().trim()
        val state = _plugins.value.firstOrNull { it.spec.urlKey == k || it.spec.id == k }
        val customUrl = state?.customOverride?.baseUrl?.takeIf { it.startsWith("http") }
        if (customUrl != null) return customUrl.trimEnd('/')
        val remoteUrl = state?.remoteOverride?.baseUrl?.takeIf { it.startsWith("http") }
        if (remoteUrl != null) return remoteUrl.trimEnd('/')
        return prefs?.let { readOverride(it, KEY_REMOTE_PREFIX + k)?.baseUrl?.takeIf { u -> u.startsWith("http") }?.trimEnd('/') }
    }

    fun isDirectDecryptFirstEnabled(): Boolean = _directDecryptFirst.value

    fun setDirectDecryptFirst(context: Context, enabled: Boolean) {
        init(context)
        _directDecryptFirst.value = enabled
        prefs?.edit()?.putBoolean(KEY_DIRECT_DECRYPT_FIRST, enabled)?.apply()
    }

    fun isUnverifiedCdnFallbackEnabled(): Boolean = _unverifiedCdnFallback.value

    fun setUnverifiedCdnFallback(context: Context, enabled: Boolean) {
        init(context)
        _unverifiedCdnFallback.value = enabled
        prefs?.edit()?.putBoolean(KEY_UNVERIFIED_CDN_FALLBACK, enabled)?.apply()
    }

    fun getMultiDecryptApiBase(): String = _multiDecryptApiBase.value

    fun setMultiDecryptApiBase(context: Context, url: String) {
        init(context)
        val clean = url.trim().trimEnd('/').takeIf { it.startsWith("http") } ?: DEFAULT_MULTI_DECRYPT_API
        _multiDecryptApiBase.value = clean
        prefs?.edit()?.putString(KEY_MULTI_DECRYPT_API, clean)?.apply()
    }

    fun getShowboxToken(): String = _showboxToken.value

    fun setShowboxToken(context: Context, token: String) {
        init(context)
        val clean = token.trim()
        _showboxToken.value = clean
        prefs?.edit()?.putString(KEY_SHOWBOX_TOKEN, clean)?.apply()
        rebuildPluginStates()
    }

    fun getWyzieSubsKey(): String = _wyzieSubsKey.value

    fun setWyzieSubsKey(context: Context, key: String) {
        init(context)
        val clean = key.trim()
        _wyzieSubsKey.value = clean
        prefs?.edit()?.putString(KEY_WYZIE_SUBS_KEY, clean)?.apply()
    }

    fun addCustomRepo(context: Context, url: String, name: String? = null): Boolean {
        init(context)
        val clean = url.trim()
        if (!clean.startsWith("http")) return false
        if (_repos.value.any { it.url.equals(clean, ignoreCase = true) }) return false
        val guessedName = name?.trim()?.takeIf { it.isNotBlank() }
            ?: clean.substringAfter("//").substringBefore("/").replace("raw.githubusercontent.com", "GitHub Repo")
        val item = PluginRepoSource(
            id = "custom_${System.currentTimeMillis()}",
            name = guessedName,
            url = clean,
            kind = "auto",
            isBuiltin = false
        )
        _repos.value = _repos.value + item
        persistRepos()
        return true
    }

    fun removeCustomRepo(context: Context, repoId: String) {
        init(context)
        _repos.value = _repos.value.filterNot { it.id == repoId && !it.isBuiltin }
        persistRepos()
    }

    suspend fun syncAllRepos(context: Context): Int = withContext(Dispatchers.IO) {
        init(context)
        if (_isSyncing.value) return@withContext 0
        _isSyncing.value = true
        var appliedOverrides = 0
        val collectedEntries = mutableListOf<ExternalRepoPluginEntry>()
        val updatedRepos = mutableListOf<PluginRepoSource>()
        try {
            val p = prefs
            for (repo in _repos.value) {
                var errMsg: String? = null
                var count = repo.discoveredCount
                val raw = runCatching {
                    val req = Request.Builder()
                        .url(repo.url)
                        .header("User-Agent", "Mozilla/5.0 ZenkaiPluginSync/1.0")
                        .build()
                    ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            errMsg = "HTTP ${resp.code}"
                            null
                        } else {
                            resp.body.string()
                        }
                    }
                }.onFailure { errMsg = it.message ?: "Network error" }.getOrNull()

                if (!raw.isNullOrBlank()) {
                    val trimmed = raw.trimStart()
                    if (trimmed.startsWith("[")) {
                        val parsed = parseCloudStreamPluginsRepoJson(raw, repo.name)
                        count = parsed.size
                        collectedEntries += parsed
                    } else if (trimmed.startsWith("{")) {
                        val (rules, multiDec, extList) = parseHotSwappableManifestJson(raw, repo.name)
                        if (!multiDec.isNullOrBlank()) {
                            _multiDecryptApiBase.value = multiDec
                            p?.edit()?.putString(KEY_MULTI_DECRYPT_API, multiDec)?.apply()
                        }
                        if (p != null) {
                            rules.forEach { (id, ov) ->
                                writeOverride(p, KEY_REMOTE_PREFIX + id, ov)
                                ServerExtensionManager.init(context)
                                appliedOverrides++
                            }
                        }
                        collectedEntries += extList
                        count = maxOf(rules.size, extList.size)
                    } else {
                        errMsg = "Unsupported JSON format"
                    }
                }
                updatedRepos += repo.copy(
                    lastSyncedAtMs = if (errMsg == null) System.currentTimeMillis() else repo.lastSyncedAtMs,
                    discoveredCount = count,
                    lastError = errMsg
                )
            }
            _repos.value = updatedRepos
            persistRepos()
            if (collectedEntries.isNotEmpty()) {
                _externalEntries.value = collectedEntries.distinctBy { "${it.repoName}:${it.internalName}:${it.name}" }
            }
            rebuildPluginStates()
        } finally {
            _isSyncing.value = false
        }
        appliedOverrides
    }

    internal data class ParsedManifestResult(
        val ruleOverrides: Map<String, PluginRuleOverride>,
        val multiDecryptApiBase: String? = null,
        val repoPlugins: List<ExternalRepoPluginEntry> = emptyList()
    )

    internal fun parseHotSwappableManifestJson(rawJson: String, repoName: String): ParsedManifestResult {
        val elem = runCatching { Json.parseToJsonElement(rawJson) }.getOrNull()
        val obj = elem as? JsonObject ?: return ParsedManifestResult(emptyMap())
        val out = linkedMapOf<String, PluginRuleOverride>()
        val extraEntries = mutableListOf<ExternalRepoPluginEntry>()

        fun primStr(o: JsonObject, k: String): String? =
            (o[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf { it.isNotBlank() }

        val customDecrypt = primStr(obj, "multiDecryptAPI") ?: primStr(obj, "multiDecryptApi")

        // Format A: Zenkai manifest { "plugins": { "uhdmovies": { "baseUrl": "...", "searchPath": "...", "articleSelector": "..." } } }
        val pluginsSection = obj["plugins"]
        if (pluginsSection is JsonObject) {
            for ((rawKey, v) in pluginsSection) {
                val pObj = v as? JsonObject ?: continue
                val key = rawKey.lowercase().trim()
                val ov = PluginRuleOverride(
                    baseUrl = primStr(pObj, "baseUrl") ?: primStr(pObj, "url"),
                    searchPath = primStr(pObj, "searchPath"),
                    articleSelector = primStr(pObj, "articleSelector"),
                    linkSelector = primStr(pObj, "linkSelector"),
                    version = primStr(pObj, "version"),
                    sourceRepo = repoName
                )
                out[key] = ov
            }
        } else if (pluginsSection is JsonArray) {
            extraEntries += parseCloudStreamPluginsArray(pluginsSection, repoName)
        }

        // Format B: Flat key->url manifest (top-level or nested inside "urls" / "domains")
        fun ingestFlatUrlMap(mapObj: JsonObject) {
            for ((k, v) in mapObj) {
                val rawKey = k.lowercase().trim()
                if (rawKey == "multidecryptapi" || rawKey == "multidecrypt_api") continue
                if (v is JsonPrimitive && v !is JsonNull) {
                    val url = v.content.trim().trimEnd('/')
                    if (url.startsWith("http") && !url.contains("google.com")) {
                        val specMatch = builtinSpecs.firstOrNull { it.id == rawKey || it.urlKey == rawKey }
                        val canonicalKey = specMatch?.id ?: rawKey
                        val existing = out[canonicalKey]
                        if (existing?.baseUrl.isNullOrBlank()) {
                            out[canonicalKey] = existing?.copy(baseUrl = url, sourceRepo = repoName)
                                ?: PluginRuleOverride(baseUrl = url, sourceRepo = repoName)
                        }
                        if (specMatch != null && canonicalKey != rawKey && out[rawKey]?.baseUrl.isNullOrBlank()) {
                            out[rawKey] = PluginRuleOverride(baseUrl = url, sourceRepo = repoName)
                        }
                    }
                }
            }
        }
        (obj["urls"] as? JsonObject)?.let { ingestFlatUrlMap(it) }
        (obj["domains"] as? JsonObject)?.let { ingestFlatUrlMap(it) }
        ingestFlatUrlMap(obj)
        return ParsedManifestResult(out, customDecrypt, extraEntries)
    }

    internal fun parseCloudStreamPluginsRepoJson(rawJson: String, repoName: String): List<ExternalRepoPluginEntry> {
        val arr = runCatching { Json.parseToJsonElement(rawJson) as? JsonArray }.getOrNull() ?: return emptyList()
        return parseCloudStreamPluginsArray(arr, repoName)
    }

    private fun parseCloudStreamPluginsArray(arr: JsonArray, repoName: String): List<ExternalRepoPluginEntry> {
        val out = mutableListOf<ExternalRepoPluginEntry>()
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            fun str(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim().orEmpty()
            val name = str("name")
            if (name.isBlank()) continue
            val internalName = str("internalName").ifBlank { name }
            val ver = (o["version"] as? JsonPrimitive)?.intOrNull ?: 1
            val status = (o["status"] as? JsonPrimitive)?.intOrNull ?: 1
            val desc = str("description")
            val dlUrl = str("url")
            val icon = str("iconUrl")
            val authors = (o["authors"] as? JsonArray)?.mapNotNull {
                (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim()
            }.orEmpty()
            val norm = (name + " " + internalName).lowercase()
            val mapped = when {
                norm.contains("uhdmovies") -> "uhdmovies"
                norm.contains("4khdhub") -> "4khdhub"
                norm.contains("streamplay") -> "streamplay"
                norm.contains("vaplayer") -> "vaplayer"
                norm.contains("hdhub4u") -> "hdhub4u"
                norm.contains("moviesdrive") -> "moviesdrive"
                norm.contains("moviesmod") -> "moviesmod"
                norm.contains("dudefilms") -> "dudefilms"
                norm.contains("bollyflix") -> "bollyflix"
                norm.contains("rogmovies") -> "rogmovies"
                norm.contains("showbox") || norm.contains("febbox") -> "showbox"
                norm.contains("moviebox") -> "moviebox"
                norm.contains("cinestream") -> "streamplay"
                else -> null
            }
            out += ExternalRepoPluginEntry(
                name = name,
                internalName = internalName,
                version = ver,
                description = desc,
                authors = authors,
                status = status,
                downloadUrl = dlUrl,
                iconUrl = icon,
                repoName = repoName,
                mappedBuiltinId = mapped
            )
        }
        return out
    }
}
