package com.nyyrox.aniverse.data.config

import android.content.Context
import android.content.SharedPreferences
import com.nyyrox.aniverse.data.movie.StremioAddonAdapter
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

enum class ExtensionKind(val serverPrefix: String, val badge: String) {
    STREMIO_ADDON("stremio_", "Stremio"),
    JS_MOVIE_PROVIDER("js_", "JS Video"),
    CS3_PLUGIN("cs3_", "CS3 Plugin"),
    JS_NOVEL_PLUGIN("jsnov_", "JS Novel")
}

data class InstalledExtensionPlugin(
    val id: String,
    val name: String,
    val kind: ExtensionKind,
    val version: String = "1.0.0",
    val manifestUrl: String = "",
    val sourceUrl: String = "",
    val scriptCode: String = "",
    val pluginFilePath: String = "",
    val entryClassName: String = "",
    val iconUrl: String = "",
    val author: String = "",
    val description: String = "",
    val types: List<String> = listOf("movie", "series"),
    val idPrefixes: List<String> = emptyList(),
    val enabled: Boolean = true,
    val repoUrl: String = "",
    val remoteVersion: String? = null
) {
    val serverId: String
        get() = kind.serverPrefix + id

    val hasUpdate: Boolean
        get() = ZenkaiPluginManager.isRemoteExtensionNewer(remoteVersion, version)

    fun supportsMediaType(mediaType: String?): Boolean {
        if (mediaType.isNullOrBlank()) return true
        if (kind == ExtensionKind.JS_NOVEL_PLUGIN) return false
        val normReq = when (mediaType.trim().lowercase()) {
            "tv", "series", "show" -> "series"
            "anime", "ova" -> "anime"
            else -> "movie"
        }
        val normalized = types.map { it.trim().lowercase() }
        if (normalized.isEmpty()) return true
        if ("no_stream" in normalized && "stream_supported" !in normalized) return false
        return when (normReq) {
            "anime" -> "anime" in normalized ||
                "animemovie" in normalized ||
                "ova" in normalized ||
                idPrefixes.any {
                    it.startsWith("kitsu", ignoreCase = true) ||
                        it.startsWith("mal", ignoreCase = true) ||
                        it.startsWith("anilist", ignoreCase = true)
                }
            "series" -> "series" in normalized || "tv" in normalized || "asiandrama" in normalized || "cartoon" in normalized
            else -> "movie" in normalized || "animemovie" in normalized || "documentary" in normalized
        }
    }
}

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
    val supportedTypes: Set<String> = setOf("movie", "series"),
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
    val mappedBuiltinId: String? = null,
    val pluginKind: ExtensionKind? = null,
    val scriptUrl: String? = null,
    val versionText: String = version.toString(),
    val lang: String = "",
    val repoUrl: String = "",
    val tvTypes: List<String> = emptyList()
)

/**
 * Hot-swappable Plugin & Extension Rule Engine for Zenkai (4-Layer Hybrid Architecture):
 *
 * - Layer 1: Native core providers + remotely syncable domain/selector overrides (`urls.json`)
 * - Layer 2: Sandboxed QuickJS JavaScript plugins (Nuvio-style video/series + LNReader-style novel plugins)
 * - Layer 3: Universal Stremio HTTP Addons (`/manifest.json` -> `/stream/{type}/{id}.json`)
 * - Layer 4: CloudStream `.cs3` Android DEX Compatibility Runtime (`DexClassLoader` + `com.lagradost.*` shim)
 */
object ZenkaiPluginManager {
    private const val PREFS_NAME = "zenkai_plugins_registry"
    private const val KEY_REPOS = "repos_json"
    private const val KEY_INSTALLED_EXTENSIONS = "installed_extensions_json"
    private const val KEY_ENABLED_PREFIX = "enabled_"
    private const val KEY_CUSTOM_PREFIX = "custom_"
    private const val KEY_REMOTE_PREFIX = "remote_"
    private const val KEY_DIRECT_DECRYPT_FIRST = "direct_decrypt_first"
    private const val KEY_UNVERIFIED_CDN_FALLBACK = "unverified_cdn_fallback"
    private const val KEY_DOH_ENABLED = "doh_enabled"
    private const val KEY_WORKER_PROXY_FALLBACK = "worker_proxy_fallback"
    private const val KEY_MULTI_DECRYPT_API = "multi_decrypt_api"
    private const val KEY_SHOWBOX_TOKEN = "showbox_token"
    private const val KEY_WYZIE_SUBS_KEY = "wyzie_subs_key"
    private const val KEY_EXTERNAL_ENTRIES = "external_entries_json"

    const val CSX_URLS_MANIFEST = "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/Utils@main/urls.json"
    const val CSX_REPO_MANIFEST = "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/CSX@builds/plugins.json"
    const val PHISHER_REPO_MANIFEST = "https://cdn.jsdelivr.net/gh/phisher98/cloudstream-extensions-phisher@builds/plugins.json"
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
            id = "zenkai_urls",
            name = "Zenkai Config Gateway Mirrors",
            url = "https://zenkai-stream-proxy.ammhfoo.workers.dev/api/config/urls.json",
            kind = "csx_urls",
            isBuiltin = true
        ),
        PluginRepoSource(
            id = "csx_urls",
            name = "CSX Live Domain Mirrors (jsDelivr)",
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

    @Volatile
    private var pluginScriptsDir: java.io.File? = null

    fun isRemoteExtensionNewer(remoteVer: String?, currentVer: String?): Boolean {
        val rem = remoteVer?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        val cur = currentVer?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        if (rem.isBlank() || rem.equals(cur, ignoreCase = true)) return false
        val remParts = Regex("""\d+""").findAll(rem).mapNotNull { it.value.toIntOrNull() }.toList()
        val curParts = Regex("""\d+""").findAll(cur).mapNotNull { it.value.toIntOrNull() }.toList()
        if (remParts.isEmpty()) return false
        val len = maxOf(remParts.size, curParts.size)
        for (i in 0 until len) {
            val rv = remParts.getOrElse(i) { 0 }
            val cv = curParts.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return false
    }

    private val _plugins = MutableStateFlow<List<ZenkaiPluginState>>(emptyList())
    val plugins: StateFlow<List<ZenkaiPluginState>> = _plugins.asStateFlow()

    private val _repos = MutableStateFlow<List<PluginRepoSource>>(defaultRepos)
    val repos: StateFlow<List<PluginRepoSource>> = _repos.asStateFlow()

    private val _externalEntries = MutableStateFlow<List<ExternalRepoPluginEntry>>(emptyList())
    val externalEntries: StateFlow<List<ExternalRepoPluginEntry>> = _externalEntries.asStateFlow()

    private val _installedExtensions = MutableStateFlow<List<InstalledExtensionPlugin>>(emptyList())
    val installedExtensions: StateFlow<List<InstalledExtensionPlugin>> = _installedExtensions.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _directDecryptFirst = MutableStateFlow(true)
    val directDecryptFirst: StateFlow<Boolean> = _directDecryptFirst.asStateFlow()

    private val _unverifiedCdnFallback = MutableStateFlow(true)
    val unverifiedCdnFallback: StateFlow<Boolean> = _unverifiedCdnFallback.asStateFlow()

    private val _dohEnabled = MutableStateFlow(true)
    val dohEnabled: StateFlow<Boolean> = _dohEnabled.asStateFlow()

    private val _workerProxyFallback = MutableStateFlow(true)
    val workerProxyFallback: StateFlow<Boolean> = _workerProxyFallback.asStateFlow()

    private val _multiDecryptApiBase = MutableStateFlow(DEFAULT_MULTI_DECRYPT_API)
    val multiDecryptApiBase: StateFlow<String> = _multiDecryptApiBase.asStateFlow()

    private val _showboxToken = MutableStateFlow("")
    val showboxToken: StateFlow<String> = _showboxToken.asStateFlow()

    private val _wyzieSubsKey = MutableStateFlow("")
    val wyzieSubsKey: StateFlow<String> = _wyzieSubsKey.asStateFlow()

    private fun loadExternalEntriesFromPrefs(p: SharedPreferences) {
        val raw = p.getString(KEY_EXTERNAL_ENTRIES, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<ExternalRepoPluginEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                val kindName = o.optString("pluginKind")
                val kind = ExtensionKind.entries.firstOrNull { it.name == kindName }
                list += ExternalRepoPluginEntry(
                    name = name,
                    internalName = o.optString("internalName", name),
                    version = o.optInt("version", 1),
                    description = o.optString("description"),
                    downloadUrl = o.optString("downloadUrl"),
                    iconUrl = o.optString("iconUrl"),
                    repoName = o.optString("repoName"),
                    mappedBuiltinId = o.optString("mappedBuiltinId").takeIf { it.isNotBlank() },
                    pluginKind = kind,
                    scriptUrl = o.optString("scriptUrl").takeIf { it.isNotBlank() },
                    versionText = o.optString("versionText", "1"),
                    lang = o.optString("lang"),
                    repoUrl = o.optString("repoUrl"),
                    tvTypes = (0 until (o.optJSONArray("tvTypes")?.length() ?: 0)).mapNotNull { idx ->
                        o.optJSONArray("tvTypes")?.optString(idx)?.takeIf { it.isNotBlank() }
                    }
                )
            }
            if (list.isNotEmpty()) _externalEntries.value = list
        }
    }

    private fun persistExternalEntries() {
        val p = prefs ?: return
        val arr = JSONArray()
        _externalEntries.value.forEach { e ->
            arr.put(JSONObject().apply {
                put("name", e.name)
                put("internalName", e.internalName)
                put("version", e.version)
                put("description", e.description)
                put("downloadUrl", e.downloadUrl)
                put("iconUrl", e.iconUrl)
                put("repoName", e.repoName)
                put("mappedBuiltinId", e.mappedBuiltinId.orEmpty())
                put("pluginKind", e.pluginKind?.name.orEmpty())
                put("scriptUrl", e.scriptUrl.orEmpty())
                put("versionText", e.versionText)
                put("lang", e.lang)
                put("repoUrl", e.repoUrl)
                if (e.tvTypes.isNotEmpty()) put("tvTypes", JSONArray(e.tvTypes))
            })
        }
        p.edit().putString(KEY_EXTERNAL_ENTRIES, arr.toString()).apply()
    }

    /** Normalize GitHub blob URLs to raw.githubusercontent.com */
    fun normalizeRemoteUrl(url: String): String {
        val trimmed = url.trim()
        // github.com/<user>/<repo>/blob/<branch>/<path> -> raw.githubusercontent.com/<user>/<repo>/<branch>/<path>
        val ghBlobRegex = Regex("""https?://github\.com/([^/]+)/([^/]+)/blob/(.+)""", RegexOption.IGNORE_CASE)
        ghBlobRegex.matchEntire(trimmed)?.let { m ->
            return "https://raw.githubusercontent.com/${m.groupValues[1]}/${m.groupValues[2]}/${m.groupValues[3]}"
        }
        return trimmed
    }

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val appCtx = context.applicationContext
            pluginScriptsDir = java.io.File(appCtx.filesDir, "zenkai_plugins").apply { mkdirs() }
            CloudStreamCs3Runtime.init(appCtx)
            val p = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = p
            _directDecryptFirst.value = p.getBoolean(KEY_DIRECT_DECRYPT_FIRST, true)
            _unverifiedCdnFallback.value = p.getBoolean(KEY_UNVERIFIED_CDN_FALLBACK, true)
            val dohPref = p.getBoolean(KEY_DOH_ENABLED, true)
            _dohEnabled.value = dohPref
            ZenkaiPlayerEngine.isDohEnabled = dohPref
            val proxyPref = p.getBoolean(KEY_WORKER_PROXY_FALLBACK, true)
            _workerProxyFallback.value = proxyPref
            com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.workerProxyFallbackEnabled = proxyPref
            _multiDecryptApiBase.value = p.getString(KEY_MULTI_DECRYPT_API, DEFAULT_MULTI_DECRYPT_API)
                ?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http") } ?: DEFAULT_MULTI_DECRYPT_API
            _showboxToken.value = p.getString(KEY_SHOWBOX_TOKEN, "").orEmpty().trim()
            _wyzieSubsKey.value = p.getString(KEY_WYZIE_SUBS_KEY, "").orEmpty().trim()
            loadReposFromPrefs(p)
            val needsCs3Preload = loadInstalledExtensionsFromPrefs(p, appCtx)
            loadExternalEntriesFromPrefs(p)
            rebuildPluginStates()
            if (needsCs3Preload) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    preloadEnabledCs3Plugins(appCtx)
                }
            }
        }
    }

    private fun loadInstalledExtensionsFromPrefs(p: SharedPreferences, appCtx: Context): Boolean {
        val raw = p.getString(KEY_INSTALLED_EXTENSIONS, null) ?: return false
        val list = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = o.optString("id").trim()
                val name = o.optString("name").trim()
                val kindName = o.optString("kind").trim()
                val kind = ExtensionKind.entries.firstOrNull { it.name == kindName } ?: return@mapNotNull null
                if (id.isBlank() || name.isBlank()) return@mapNotNull null
                fun strList(k: String): List<String> {
                    val ja = o.optJSONArray(k) ?: return emptyList()
                    return (0 until ja.length()).mapNotNull { ja.optString(it).takeIf { s -> s.isNotBlank() } }
                }
                val serverKey = kind.serverPrefix + id
                val diskScript = runCatching {
                    val dir = pluginScriptsDir ?: return@runCatching ""
                    val f = java.io.File(dir, "$serverKey.js")
                    if (f.exists() && f.isFile) f.readText(Charsets.UTF_8) else ""
                }.getOrDefault("")
                val scriptCode = diskScript.ifBlank { o.optString("scriptCode") }
                InstalledExtensionPlugin(
                    id = id,
                    name = name,
                    kind = kind,
                    version = o.optString("version", "1.0.0"),
                    manifestUrl = o.optString("manifestUrl"),
                    sourceUrl = o.optString("sourceUrl"),
                    scriptCode = scriptCode,
                    pluginFilePath = o.optString("pluginFilePath"),
                    entryClassName = o.optString("entryClassName"),
                    iconUrl = o.optString("iconUrl"),
                    author = o.optString("author"),
                    description = o.optString("description"),
                    types = strList("types").ifEmpty { listOf("movie", "series") },
                    idPrefixes = strList("idPrefixes"),
                    enabled = o.optBoolean("enabled", true),
                    repoUrl = o.optString("repoUrl"),
                    remoteVersion = o.optString("remoteVersion").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
        _installedExtensions.value = list
        return list.any { it.kind == ExtensionKind.CS3_PLUGIN && it.enabled && it.pluginFilePath.isNotBlank() }
    }

    private fun preloadEnabledCs3Plugins(appCtx: Context) {
        val current = _installedExtensions.value
        var typesChanged = false
        val updated = current.map { ext ->
            if (ext.kind == ExtensionKind.CS3_PLUGIN && ext.enabled && ext.pluginFilePath.isNotBlank()) {
                val resolvedTypes = runCatching {
                    CloudStreamCs3Runtime.loadPlugin(appCtx, ext).getOrNull()
                }.getOrNull()
                if (!resolvedTypes.isNullOrEmpty() && resolvedTypes != ext.types) {
                    typesChanged = true
                    ext.copy(types = resolvedTypes)
                } else ext
            } else ext
        }
        if (typesChanged) {
            _installedExtensions.value = updated
            persistInstalledExtensions()
        }
    }

    private fun persistInstalledExtensions() {
        val p = prefs ?: return
        val dir = pluginScriptsDir?.apply { mkdirs() }
        val arr = JSONArray()
        _installedExtensions.value.forEach { ext ->
            val savedOnDisk = if (dir != null && ext.scriptCode.isNotBlank()) {
                runCatching {
                    java.io.File(dir, "${ext.serverId}.js").writeText(ext.scriptCode, Charsets.UTF_8)
                    true
                }.getOrDefault(false)
            } else false
            arr.put(JSONObject().apply {
                put("id", ext.id)
                put("name", ext.name)
                put("kind", ext.kind.name)
                put("version", ext.version)
                put("manifestUrl", ext.manifestUrl)
                put("sourceUrl", ext.sourceUrl)
                if (!savedOnDisk && ext.scriptCode.isNotBlank()) {
                    put("scriptCode", ext.scriptCode)
                }
                if (ext.pluginFilePath.isNotBlank()) put("pluginFilePath", ext.pluginFilePath)
                if (ext.entryClassName.isNotBlank()) put("entryClassName", ext.entryClassName)
                put("iconUrl", ext.iconUrl)
                put("author", ext.author)
                put("description", ext.description)
                put("types", JSONArray(ext.types))
                put("idPrefixes", JSONArray(ext.idPrefixes))
                put("enabled", ext.enabled)
                put("repoUrl", ext.repoUrl)
                put("remoteVersion", ext.remoteVersion.orEmpty())
            })
        }
        p.edit().putString(KEY_INSTALLED_EXTENSIONS, arr.toString()).apply()
    }

    fun getInstalledMovieProviders(mediaType: String? = null): List<InstalledExtensionPlugin> =
        _installedExtensions.value.filter {
            it.enabled &&
                (it.kind == ExtensionKind.STREMIO_ADDON ||
                    it.kind == ExtensionKind.JS_MOVIE_PROVIDER ||
                    it.kind == ExtensionKind.CS3_PLUGIN) &&
                it.supportsMediaType(mediaType)
        }

    fun getInstalledNovelPlugins(): List<InstalledExtensionPlugin> =
        _installedExtensions.value.filter {
            it.enabled && it.kind == ExtensionKind.JS_NOVEL_PLUGIN
        }

    fun findInstalledByServerId(serverId: String): InstalledExtensionPlugin? {
        val norm = serverId.trim().lowercase()
        return _installedExtensions.value.firstOrNull {
            it.enabled && it.serverId.equals(norm, ignoreCase = true)
        }
    }

    fun upsertInstalledExtension(
        context: Context?,
        plugin: InstalledExtensionPlugin,
        preserveEnabled: Boolean = true
    ) {
        if (context != null) init(context)
        val normalized = plugin.copy(
            id = plugin.id.lowercase().replace(Regex("""[^a-z0-9_]+"""), "_").trim('_')
                .ifBlank { "ext_${System.currentTimeMillis()}" }
        )
        val current = _installedExtensions.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == normalized.id && it.kind == normalized.kind }
        if (existingIdx >= 0) {
            val effEnabled = if (preserveEnabled) current[existingIdx].enabled else normalized.enabled
            current[existingIdx] = normalized.copy(enabled = effEnabled)
        } else {
            current += normalized
        }
        _installedExtensions.value = current
        persistInstalledExtensions()
    }

    fun setInstalledExtensionEnabled(context: Context?, pluginId: String, enabled: Boolean) {
        if (context != null) init(context)
        val hasServerMatch = _installedExtensions.value.any { it.serverId.equals(pluginId, ignoreCase = true) }
        _installedExtensions.value = _installedExtensions.value.map { ext ->
            val hit = if (hasServerMatch) ext.serverId.equals(pluginId, ignoreCase = true) else ext.id.equals(pluginId, ignoreCase = true)
            if (hit) {
                if (ext.kind == ExtensionKind.CS3_PLUGIN && context != null) {
                    if (enabled) CloudStreamCs3Runtime.loadPlugin(context, ext)
                    else CloudStreamCs3Runtime.unloadPlugin(ext.serverId)
                }
                ext.copy(enabled = enabled)
            } else ext
        }
        persistInstalledExtensions()
    }

    fun uninstallExtension(context: Context?, pluginId: String) {
        if (context != null) init(context)
        val hasServerMatch = _installedExtensions.value.any { it.serverId.equals(pluginId, ignoreCase = true) }
        val remaining = mutableListOf<InstalledExtensionPlugin>()
        _installedExtensions.value.forEach { ext ->
            val hit = if (hasServerMatch) ext.serverId.equals(pluginId, ignoreCase = true) else ext.id.equals(pluginId, ignoreCase = true)
            if (hit) {
                if (ext.kind == ExtensionKind.CS3_PLUGIN) {
                    CloudStreamCs3Runtime.unloadPlugin(ext.serverId)
                    runCatching {
                        if (ext.pluginFilePath.isNotBlank()) java.io.File(ext.pluginFilePath).delete()
                    }
                }
                runCatching {
                    val dir = pluginScriptsDir ?: return@runCatching
                    java.io.File(dir, "${ext.serverId}.js").delete()
                }
            } else {
                remaining += ext
            }
        }
        _installedExtensions.value = remaining
        persistInstalledExtensions()
    }

    fun clearInstalledExtensionsForTest() {
        _installedExtensions.value = emptyList()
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
            custom.firstOrNull { it.url.equals(def.url, true) || it.id == def.id }?.let { saved ->
                def.copy(
                    lastSyncedAtMs = saved.lastSyncedAtMs,
                    discoveredCount = saved.discoveredCount,
                    lastError = saved.lastError
                )
            } ?: def
        } + custom.filter { c -> defaultRepos.none { it.url.equals(c.url, true) || it.id == c.id } })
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

    fun isPluginEnabledForType(pluginId: String, mediaType: String? = null): Boolean {
        val norm = pluginId.lowercase().trim()
        val spec = builtinSpecs.firstOrNull { it.id == norm }
        if (spec != null) {
            if (!isPluginEnabled(norm)) return false
            if (mediaType.isNullOrBlank()) return true
            val normType = when (mediaType.lowercase().trim()) {
                "tv", "series", "show" -> "series"
                "anime", "ova" -> "anime"
                else -> "movie"
            }
            return normType in spec.supportedTypes
        }
        val installed = findInstalledByServerId(norm) ?: return true
        return installed.enabled && installed.supportsMediaType(mediaType)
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

    fun isDohEnabled(): Boolean = _dohEnabled.value

    fun setDohEnabled(context: Context, enabled: Boolean) {
        init(context)
        _dohEnabled.value = enabled
        ZenkaiPlayerEngine.isDohEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_DOH_ENABLED, enabled)?.apply()
    }

    fun isWorkerProxyFallbackEnabled(): Boolean = _workerProxyFallback.value

    fun setWorkerProxyFallback(context: Context, enabled: Boolean) {
        init(context)
        _workerProxyFallback.value = enabled
        com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.workerProxyFallbackEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_WORKER_PROXY_FALLBACK, enabled)?.apply()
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
        val clean = normalizeRemoteUrl(url)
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

    suspend fun installFromUrl(
        context: Context?,
        rawUrl: String,
        customName: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (context != null) init(context)
        val clean = normalizeRemoteUrl(rawUrl)
        if (!clean.startsWith("http", ignoreCase = true) && !clean.startsWith("stremio://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http(s) or stremio:// URL"))
        }

        val httpUrl = clean.replaceFirst(Regex("""^stremio://""", RegexOption.IGNORE_CASE), "https://")
        val noQuery = httpUrl.substringBefore("?").lowercase()

        // 0. CloudStream DEX Plugin (.cs3)
        if (noQuery.endsWith(".cs3")) {
            val ctx = context ?: com.lagradost.cloudstream3.CloudStreamApp.appContext
                ?: return@withContext Result.failure(IllegalStateException("Context unavailable to install .cs3 plugin"))
            val res = installCs3FromUrl(ctx, httpUrl, customName = customName)
            return@withContext res.map { ext ->
                "Installed ${ext.kind.badge}: ${ext.name} (v${ext.version})"
            }
        }

        // 1. Direct JavaScript Plugin (.js)
        if (noQuery.endsWith(".js")) {
            val code = fetchTextUrl(httpUrl)
                ?: return@withContext Result.failure(IllegalStateException("Could not download JS plugin"))
            val ext = buildJsPluginFromCode(code, httpUrl, customName)
            upsertInstalledExtension(context, ext, preserveEnabled = false)
            return@withContext Result.success("Installed ${ext.kind.badge}: ${ext.name} (v${ext.version})")
        }

        // 1b. Extensionless / shortlink URL single-pass probe (never downloads .cs3 twice or HTML pages as .cs3)
        var probedCs3File: java.io.File? = null
        var probeTextBody: String? = null
        var probeIsHtml = false
        val ctxForProbe = context ?: com.lagradost.cloudstream3.CloudStreamApp.appContext
        if (!noQuery.endsWith(".json") && !noQuery.endsWith("/manifest.json")) {
            runCatching {
                val req = Request.Builder()
                    .url(httpUrl)
                    .header("User-Agent", "Mozilla/5.0 ZenkaiPluginInstall/1.0")
                    .build()
                ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val cType = resp.header("Content-Type").orEmpty().lowercase()
                        val cDisp = resp.header("Content-Disposition").orEmpty().lowercase()
                        val maxCs3Bytes = 50L * 1024L * 1024L
                        val declaredLen = resp.body.contentLength()
                        if (cType.contains("text/html")) {
                            probeIsHtml = true
                        } else if (declaredLen <= maxCs3Bytes) {
                            val source = resp.body.source()
                            source.request(16)
                            val availHead = minOf(16L, source.buffer.size)
                            val headBytes = source.buffer.clone().readByteArray(availHead)
                            val isZipMagic = headBytes.size >= 2 &&
                                headBytes[0] == 'P'.code.toByte() && headBytes[1] == 'K'.code.toByte()
                            val looksBinaryZip = isZipMagic || cDisp.contains(".cs3") ||
                                cType.contains("application/zip") || cType.contains("application/x-zip")
                            if (looksBinaryZip && ctxForProbe != null) {
                                val tempDir = CloudStreamCs3Runtime.cs3StorageDir(ctxForProbe)
                                val tmp = java.io.File(tempDir, "probe_${System.currentTimeMillis()}.tmp")
                                val validArchive = runCatching {
                                    source.inputStream().use { input ->
                                        tmp.outputStream().use { out ->
                                            val buf = ByteArray(16 * 1024)
                                            var total = 0L
                                            var read: Int
                                            while (input.read(buf).also { read = it } != -1) {
                                                total += read
                                                if (total > maxCs3Bytes) throw IllegalStateException(".cs3 exceeds 50 MB")
                                                out.write(buf, 0, read)
                                            }
                                        }
                                    }
                                    tmp.length() >= 64L && java.util.zip.ZipFile(tmp).use { z -> z.getEntry("classes.dex") != null }
                                }.getOrDefault(false)
                                if (validArchive) {
                                    probedCs3File = tmp
                                } else {
                                    runCatching { tmp.delete() }
                                }
                            } else {
                                val maxTextBytes = 4L * 1024L * 1024L
                                source.request(maxTextBytes)
                                val avail = minOf(source.buffer.size, maxTextBytes)
                                val text = source.buffer.clone().readString(avail, Charsets.UTF_8)
                                if (text.trimStart().startsWith("<")) {
                                    probeIsHtml = true
                                } else if (text.isNotBlank()) {
                                    probeTextBody = text
                                }
                            }
                        }
                    }
                }
            }
            val downloadedCs3 = probedCs3File
            if (downloadedCs3 != null) {
                val ctx = ctxForProbe ?: run {
                    runCatching { downloadedCs3.delete() }
                    return@withContext Result.failure(IllegalStateException("Context unavailable to install .cs3 plugin"))
                }
                val res = installValidatedCs3File(
                    context = ctx,
                    tempArchiveFile = downloadedCs3,
                    sourceUrl = httpUrl,
                    fallbackName = customName ?: httpUrl.substringAfterLast("/").substringBefore("?"),
                    customName = customName
                )
                return@withContext res.map { ext ->
                    "Installed ${ext.kind.badge}: ${ext.name} (v${ext.version})"
                }
            }
        }

        // 2. Fetch JSON payload (either direct URL or Stremio /manifest.json)
        val directBody = if (probeIsHtml) null else (probeTextBody ?: fetchTextUrl(httpUrl))
        val looksLikeJson = directBody?.trimStart()?.let { it.startsWith("{") || it.startsWith("[") } == true

        // 2a. Check Stremio Addon Manifest directly or at {baseUrl}/manifest.json
        val stremioCandidate = if (looksLikeJson && directBody != null) {
            StremioAddonAdapter.parseManifest(directBody, httpUrl)
        } else {
            null
        } ?: StremioAddonAdapter.fetchManifest(httpUrl)

        if (stremioCandidate != null) {
            val finalAddon = if (!customName.isNullOrBlank()) stremioCandidate.copy(name = customName.trim()) else stremioCandidate
            upsertInstalledExtension(context, finalAddon, preserveEnabled = false)
            return@withContext Result.success("Installed Stremio Addon: ${finalAddon.name} (v${finalAddon.version})")
        }

        // 2b. Single JSON plugin manifest pointing to scriptUrl (e.g., Nuvio single plugin JSON)
        if (looksLikeJson && directBody != null && directBody.trimStart().startsWith("{")) {
            val singleJsUrl = runCatching {
                val obj = JSONObject(directBody)
                obj.optString("scriptUrl").takeIf { it.startsWith("http") }
                    ?: obj.optString("script").takeIf { it.startsWith("http") }
            }.getOrNull()
            if (singleJsUrl != null) {
                val code = fetchTextUrl(singleJsUrl)
                    ?: return@withContext Result.failure(IllegalStateException("Could not download JS script"))
                val ext = buildJsPluginFromCode(code, singleJsUrl, customName, manifestObjRaw = directBody, manifestUrl = httpUrl)
                upsertInstalledExtension(context, ext, preserveEnabled = false)
                return@withContext Result.success("Installed ${ext.kind.badge}: ${ext.name} (v${ext.version})")
            }
        }

        // 3. Repository JSON (CSX urls.json / CloudStream plugins.json / MegaRepo / Nuvio / LNReader)
        if (looksLikeJson && context != null) {
            val added = addCustomRepo(context, httpUrl, customName)
            val synced = syncAllRepos(context)
            val entryCount = _repos.value.firstOrNull { it.url.equals(httpUrl, ignoreCase = true) }?.discoveredCount ?: 0
            val msg = if (added) {
                "Added repo & synced ($entryCount entries, $synced rule(s))"
            } else {
                "Synced existing repo ($entryCount entries, $synced rule(s))"
            }
            return@withContext Result.success(msg)
        }

        // 4. Extensionless JavaScript body detection
        if (!directBody.isNullOrBlank() && !looksLikeJson && !directBody.trimStart().startsWith("<")) {
            val looksJs = directBody.contains("module.exports") ||
                directBody.contains("export default") ||
                directBody.contains("function getStreams") ||
                directBody.contains("@name")
            if (looksJs) {
                val ext = buildJsPluginFromCode(directBody, httpUrl, customName)
                upsertInstalledExtension(context, ext, preserveEnabled = false)
                return@withContext Result.success("Installed ${ext.kind.badge}: ${ext.name} (v${ext.version})")
            }
        }

        Result.failure(IllegalStateException("Unrecognized plugin/repo URL"))
    }

    suspend fun installFromLocalUri(
        context: Context,
        uri: android.net.Uri,
        customName: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        init(context)
        val cr = context.contentResolver
        val displayName = runCatching {
            cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty().trim()
        val maxBytes = 50L * 1024L * 1024L
        val tempDir = CloudStreamCs3Runtime.cs3StorageDir(context)
        val tmpFile = java.io.File(tempDir, "local_import_${System.currentTimeMillis()}.tmp")
        runCatching {
            cr.openInputStream(uri)?.use { input ->
                tmpFile.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        total += read
                        if (total > maxBytes) throw IllegalStateException("File exceeds 50 MB size limit")
                        out.write(buf, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Could not open selected file")

            if (tmpFile.length() < 8L) throw IllegalStateException("Selected file is empty")
            val magic = ByteArray(2)
            tmpFile.inputStream().use { it.read(magic) }
            val isZip = magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()

            if (isZip || displayName.endsWith(".cs3", ignoreCase = true)) {
                val finalPlugin = installValidatedCs3File(
                    context = context,
                    tempArchiveFile = tmpFile,
                    sourceUrl = uri.toString(),
                    fallbackName = customName ?: displayName.substringBeforeLast("."),
                    customName = customName
                ).getOrElse { throw it }
                return@runCatching "Installed ${finalPlugin.kind.badge}: ${finalPlugin.name} (v${finalPlugin.version})"
            }

            val text = tmpFile.readText(Charsets.UTF_8)
            tmpFile.delete()
            val trimmed = text.trimStart()
            val looksLikeJson = trimmed.startsWith("{") || trimmed.startsWith("[") ||
                displayName.endsWith(".json", ignoreCase = true)
            if (looksLikeJson) {
                val stremio = StremioAddonAdapter.parseManifest(text, uri.toString())
                if (stremio != null) {
                    val finalAddon = if (!customName.isNullOrBlank()) stremio.copy(name = customName.trim()) else stremio
                    upsertInstalledExtension(context, finalAddon, preserveEnabled = false)
                    return@runCatching "Installed Stremio Addon: ${finalAddon.name} (v${finalAddon.version})"
                }
                val parsed = parseHotSwappableManifestJson(text, displayName.ifBlank { "Local JSON" }, uri.toString())
                var appliedRules = 0
                if (!parsed.multiDecryptApiBase.isNullOrBlank()) {
                    setMultiDecryptApiBase(context, parsed.multiDecryptApiBase)
                    appliedRules++
                }
                val p = prefs
                if (p != null && parsed.ruleOverrides.isNotEmpty()) {
                    parsed.ruleOverrides.forEach { (id, ov) ->
                        writeOverride(p, KEY_REMOTE_PREFIX + id, ov)
                        appliedRules++
                    }
                    ServerExtensionManager.init(context)
                    rebuildPluginStates()
                }
                if (parsed.repoPlugins.isNotEmpty()) {
                    _externalEntries.value = (parsed.repoPlugins + _externalEntries.value)
                        .distinctBy { "${it.repoName}:${it.internalName}:${it.name}" }
                    persistExternalEntries()
                }
                if (parsed.repoPlugins.isNotEmpty() || appliedRules > 0) {
                    return@runCatching "Imported ${parsed.repoPlugins.size} catalog entry(s) & $appliedRules rule(s)"
                }
                throw IllegalStateException("Unrecognized JSON file (expected Stremio manifest, repo catalog, or rule config)")
            }
            val jsExt = buildJsPluginFromCode(text, displayName.ifBlank { "local.js" }, customName)
            upsertInstalledExtension(context, jsExt, preserveEnabled = false)
            "Installed ${jsExt.kind.badge}: ${jsExt.name} (v${jsExt.version})"
        }.onFailure {
            runCatching { tmpFile.delete() }
        }
    }

    private fun installValidatedCs3File(
        context: Context,
        tempArchiveFile: java.io.File,
        sourceUrl: String,
        fallbackName: String,
        customName: String? = null,
        entry: ExternalRepoPluginEntry? = null,
        targetIdOverride: String? = null,
        preserveEnabled: Boolean = false,
        loadIntoRuntime: Boolean = true,
        extraRepoUrl: String = ""
    ): Result<InstalledExtensionPlugin> {
        val meta = CloudStreamCs3Runtime.inspectCs3Archive(
            file = tempArchiveFile,
            fallbackName = customName ?: entry?.name ?: fallbackName,
            sourceUrl = sourceUrl
        ).getOrElse { err ->
            runCatching {
                tempArchiveFile.setWritable(true, true)
                tempArchiveFile.delete()
            }
            return Result.failure(err)
        }

        val dir = CloudStreamCs3Runtime.cs3StorageDir(context)
        val finalId = targetIdOverride?.trim()?.takeIf { it.isNotBlank() } ?: meta.id
        val finalServerId = ExtensionKind.CS3_PLUGIN.serverPrefix + finalId
        val finalFile = java.io.File(dir, "$finalServerId.cs3")
        val backupFile = java.io.File(dir, "$finalServerId.cs3.bak")

        runCatching {
            if (backupFile.exists()) {
                backupFile.setWritable(true, true)
                backupFile.delete()
            }
            if (finalFile.exists() && finalFile.canonicalPath != tempArchiveFile.canonicalPath) {
                finalFile.setWritable(true, true)
                finalFile.renameTo(backupFile)
            }
            tempArchiveFile.setWritable(true, true)
            if (finalFile.canonicalPath != tempArchiveFile.canonicalPath && !tempArchiveFile.renameTo(finalFile)) {
                tempArchiveFile.copyTo(finalFile, overwrite = true)
                tempArchiveFile.delete()
            }
            finalFile.setReadable(true, true)
            finalFile.setReadOnly()
        }.getOrElse { err ->
            if (backupFile.exists() && !finalFile.exists()) {
                runCatching {
                    backupFile.renameTo(finalFile)
                    finalFile.setReadable(true, true)
                    finalFile.setReadOnly()
                }
            }
            runCatching { tempArchiveFile.delete() }
            return Result.failure(err)
        }

        val initialTypes = if (meta.types.isNotEmpty()) {
            meta.types
        } else if (!entry?.tvTypes.isNullOrEmpty()) {
            CloudStreamCs3Runtime.mapTvTypesToZenkaiTypes(entry?.tvTypes.orEmpty())
        } else {
            emptyList()
        }

        val existingEnabled = if (preserveEnabled) {
            _installedExtensions.value.firstOrNull {
                it.id.equals(finalId, ignoreCase = true) && it.kind == ExtensionKind.CS3_PLUGIN
            }?.enabled ?: true
        } else {
            true
        }

        val basePlugin = InstalledExtensionPlugin(
            id = finalId,
            name = customName?.trim()?.takeIf { it.isNotBlank() } ?: entry?.name?.takeIf { it.isNotBlank() } ?: meta.name,
            kind = ExtensionKind.CS3_PLUGIN,
            version = entry?.versionText?.takeIf { it.isNotBlank() } ?: meta.version,
            sourceUrl = sourceUrl,
            pluginFilePath = finalFile.absolutePath,
            entryClassName = meta.entryClassName,
            iconUrl = meta.iconUrl.ifBlank { entry?.iconUrl.orEmpty() },
            author = meta.authors.joinToString(", ").ifBlank { entry?.authors?.joinToString(", ").orEmpty() },
            description = meta.description.ifBlank { entry?.description.orEmpty() },
            types = initialTypes.ifEmpty { listOf("movie", "series") },
            enabled = existingEnabled,
            repoUrl = extraRepoUrl.ifBlank { entry?.repoUrl.orEmpty() }
        )

        val finalTypes = if (loadIntoRuntime && existingEnabled) {
            val loadedTypes = CloudStreamCs3Runtime.loadPlugin(context, basePlugin).getOrElse { err ->
                runCatching {
                    finalFile.setWritable(true, true)
                    finalFile.delete()
                    if (backupFile.exists()) {
                        backupFile.renameTo(finalFile)
                        finalFile.setReadable(true, true)
                        finalFile.setReadOnly()
                    }
                }
                return Result.failure(
                    IllegalStateException("Failed to initialize ${basePlugin.name}: ${err.message ?: err.javaClass.simpleName}")
                )
            }
            loadedTypes.ifEmpty { initialTypes }.ifEmpty { listOf("movie", "series") }
        } else {
            CloudStreamCs3Runtime.unloadPlugin(finalServerId)
            initialTypes.ifEmpty { listOf("movie", "series") }
        }

        runCatching {
            if (backupFile.exists()) {
                backupFile.setWritable(true, true)
                backupFile.delete()
            }
        }
        val finalPlugin = basePlugin.copy(types = finalTypes)
        upsertInstalledExtension(context, finalPlugin, preserveEnabled = preserveEnabled)
        return Result.success(finalPlugin)
    }

    private suspend fun installCs3FromUrl(
        context: Context,
        cs3Url: String,
        customName: String? = null,
        entry: ExternalRepoPluginEntry? = null,
        targetIdOverride: String? = null,
        preserveEnabled: Boolean = false,
        loadIntoRuntime: Boolean = true,
        extraRepoUrl: String = ""
    ): Result<InstalledExtensionPlugin> {
        // Download into an isolated staging name so existing installed .cs3 files are never overwritten prematurely
        val tempServerId = "dl_${System.currentTimeMillis()}"
        val dlFile = CloudStreamCs3Runtime.downloadCs3ToPrivateFile(context, cs3Url, tempServerId)
            .getOrElse { return Result.failure(it) }
        val fallbackName = customName ?: entry?.name.orEmpty().ifBlank { cs3Url.substringAfterLast("/").substringBefore(".cs3") }
        return installValidatedCs3File(
            context = context,
            tempArchiveFile = dlFile,
            sourceUrl = cs3Url,
            fallbackName = fallbackName,
            customName = customName,
            entry = entry,
            targetIdOverride = targetIdOverride,
            preserveEnabled = preserveEnabled,
            loadIntoRuntime = loadIntoRuntime,
            extraRepoUrl = extraRepoUrl
        )
    }

    suspend fun installCatalogEntry(
        context: Context?,
        entry: ExternalRepoPluginEntry
    ): Result<InstalledExtensionPlugin> = withContext(Dispatchers.IO) {
        if (context != null) init(context)
        val targetUrl = (entry.scriptUrl ?: entry.downloadUrl).trim()
        if (!targetUrl.startsWith("http", ignoreCase = true) && !targetUrl.startsWith("stremio://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Plugin entry has no remote URL"))
        }
        val noQuery = targetUrl.substringBefore("?").lowercase()
        if (noQuery.endsWith(".cs3") || entry.pluginKind == ExtensionKind.CS3_PLUGIN) {
            val ctx = context ?: com.lagradost.cloudstream3.CloudStreamApp.appContext
                ?: return@withContext Result.failure(IllegalStateException("Context unavailable to install .cs3 plugin"))
            return@withContext installCs3FromUrl(ctx, targetUrl, entry = entry)
        }
        if (noQuery.endsWith("/manifest.json") || entry.pluginKind == ExtensionKind.STREMIO_ADDON) {
            val addon = StremioAddonAdapter.fetchManifest(targetUrl)
                ?: return@withContext Result.failure(IllegalStateException("Failed to load Stremio manifest"))
            val updated = addon.copy(repoUrl = entry.repoUrl, iconUrl = addon.iconUrl.ifBlank { entry.iconUrl })
            upsertInstalledExtension(context, updated, preserveEnabled = false)
            return@withContext Result.success(updated)
        }
        if (noQuery.endsWith(".js") || entry.pluginKind == ExtensionKind.JS_MOVIE_PROVIDER || entry.pluginKind == ExtensionKind.JS_NOVEL_PLUGIN) {
            val code = fetchTextUrl(targetUrl)
                ?: return@withContext Result.failure(IllegalStateException("Failed to download JS plugin"))
            val basePlugin = buildJsPluginFromCode(code, targetUrl, entry.name)
            val mappedEntryTypes = if (entry.tvTypes.isNotEmpty()) {
                CloudStreamCs3Runtime.mapTvTypesToZenkaiTypes(entry.tvTypes)
            } else {
                emptyList()
            }
            val merged = basePlugin.copy(
                id = entry.internalName.ifBlank { basePlugin.id },
                kind = entry.pluginKind ?: basePlugin.kind,
                version = entry.versionText.ifBlank { basePlugin.version },
                iconUrl = entry.iconUrl.ifBlank { basePlugin.iconUrl },
                author = entry.authors.joinToString(", ").ifBlank { basePlugin.author },
                description = entry.description.ifBlank { basePlugin.description },
                types = (basePlugin.types + mappedEntryTypes).distinct().ifEmpty { listOf("movie", "series") },
                repoUrl = entry.repoUrl
            )
            upsertInstalledExtension(context, merged, preserveEnabled = false)
            return@withContext Result.success(merged)
        }
        Result.failure(IllegalStateException("Entry format is not standalone runnable (.cs3, .js, or Stremio manifest.json required)."))
    }

    suspend fun updateInstalledExtension(
        context: Context?,
        pluginId: String
    ): Result<InstalledExtensionPlugin> = withContext(Dispatchers.IO) {
        if (context != null) init(context)
        val existing = _installedExtensions.value.firstOrNull { it.serverId.equals(pluginId, ignoreCase = true) }
            ?: _installedExtensions.value.firstOrNull { it.id.equals(pluginId, ignoreCase = true) }
            ?: return@withContext Result.failure(IllegalArgumentException("Extension not found"))

        if (existing.kind == ExtensionKind.CS3_PLUGIN) {
            val ctx = context ?: com.lagradost.cloudstream3.CloudStreamApp.appContext
                ?: return@withContext Result.failure(IllegalStateException("Context unavailable to update .cs3 plugin"))
            val cs3Url = existing.sourceUrl
            if (!cs3Url.startsWith("http", ignoreCase = true)) {
                return@withContext Result.failure(IllegalStateException("No update URL saved for ${existing.name}"))
            }
            return@withContext installCs3FromUrl(
                context = ctx,
                cs3Url = cs3Url,
                customName = existing.name,
                targetIdOverride = existing.id,
                preserveEnabled = true,
                loadIntoRuntime = existing.enabled,
                extraRepoUrl = existing.repoUrl
            ).map { updated ->
                val clearedRemote = updated.copy(remoteVersion = null)
                upsertInstalledExtension(ctx, clearedRemote, preserveEnabled = true)
                clearedRemote
            }
        }

        if (existing.kind == ExtensionKind.STREMIO_ADDON) {
            val fresh = StremioAddonAdapter.fetchManifest(existing.manifestUrl.ifBlank { existing.sourceUrl })
                ?: return@withContext Result.failure(IllegalStateException("Failed to fetch remote Stremio manifest"))
            val next = fresh.copy(
                id = existing.id,
                enabled = existing.enabled,
                repoUrl = existing.repoUrl,
                remoteVersion = null
            )
            upsertInstalledExtension(context, next)
            return@withContext Result.success(next)
        }

        val scriptUrl = existing.sourceUrl
        if (!scriptUrl.startsWith("http")) {
            return@withContext Result.failure(IllegalStateException("No update URL saved for ${existing.name}"))
        }
        val code = fetchTextUrl(scriptUrl)
            ?: return@withContext Result.failure(IllegalStateException("Failed to download updated JS script"))
        val parsed = buildJsPluginFromCode(code, scriptUrl, existing.name)
        val next = existing.copy(
            version = parsed.version,
            scriptCode = parsed.scriptCode,
            types = parsed.types,
            description = parsed.description.ifBlank { existing.description },
            remoteVersion = null
        )
        upsertInstalledExtension(context, next)
        Result.success(next)
    }

    suspend fun checkInstalledExtensionUpdates(context: Context?): Int = withContext(Dispatchers.IO) {
        if (context != null) init(context)
        var updates = 0
        val current = _installedExtensions.value.toList()
        val refreshed = current.map { ext ->
            val remoteVer = when (ext.kind) {
                ExtensionKind.STREMIO_ADDON -> StremioAddonAdapter.fetchManifest(ext.manifestUrl.ifBlank { ext.sourceUrl })?.version
                ExtensionKind.CS3_PLUGIN -> ext.remoteVersion
                ExtensionKind.JS_MOVIE_PROVIDER, ExtensionKind.JS_NOVEL_PLUGIN -> {
                    val code = ext.sourceUrl.takeIf { it.startsWith("http") }?.let { fetchTextUrl(it) }
                    if (!code.isNullOrBlank()) ZenkaiJsEngine.inferJsPluginMetadata(code, ext.sourceUrl).version else null
                }
            }
            if (isRemoteExtensionNewer(remoteVer, ext.version)) {
                updates++
                ext.copy(remoteVersion = remoteVer)
            } else ext
        }
        _installedExtensions.value = refreshed
        persistInstalledExtensions()
        updates
    }

    private fun fetchTextUrl(url: String): String? {
        val candidates = linkedSetOf(url.trim()).apply {
            val rawMatch = Regex("""^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
                .find(url.trim())
            if (rawMatch != null) {
                val (owner, repo, branch, path) = rawMatch.destructured
                add("https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path")
            }
            val jsdMatch = Regex("""^https?://cdn\.jsdelivr\.net/gh/([^/]+)/([^/@]+)@([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
                .find(url.trim())
            if (jsdMatch != null) {
                val (owner, repo, branch, path) = jsdMatch.destructured
                add("https://raw.githubusercontent.com/$owner/$repo/$branch/$path")
            }
        }
        for (candidate in candidates) {
            val body = runCatching {
                val req = Request.Builder()
                    .url(candidate)
                    .header("User-Agent", "Mozilla/5.0 ZenkaiPluginSync/1.0")
                    .build()
                ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body.string() else null
                }
            }.getOrNull()
            if (!body.isNullOrBlank()) return body
        }
        return null
    }

    private fun buildJsPluginFromCode(
        code: String,
        sourceUrl: String,
        customName: String? = null,
        manifestObjRaw: String? = null,
        manifestUrl: String = ""
    ): InstalledExtensionPlugin {
        val meta = ZenkaiJsEngine.inferJsPluginMetadata(code, sourceUrl)
        val mObj = manifestObjRaw?.let { runCatching { JSONObject(it) }.getOrNull() }
        val finalName = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: mObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: meta.name
        val finalVer = mObj?.optString("version")?.takeIf { it.isNotBlank() } ?: meta.version
        val finalDesc = mObj?.optString("description")?.takeIf { it.isNotBlank() } ?: meta.description
        val finalId = mObj?.optString("id")?.takeIf { it.isNotBlank() } ?: meta.id
        return InstalledExtensionPlugin(
            id = finalId,
            name = finalName,
            kind = meta.kind,
            version = finalVer,
            manifestUrl = manifestUrl,
            sourceUrl = sourceUrl,
            scriptCode = code,
            description = finalDesc,
            types = meta.supportedTypes.ifEmpty {
                if (meta.kind == ExtensionKind.JS_NOVEL_PLUGIN) listOf("novel") else listOf("movie", "series")
            },
            enabled = true
        )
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
            // --- Recursive sub-fetch helper for MegaRepo JSONs ---
            val ignoredAssetExts = listOf(
                ".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg", ".ico", ".bmp", ".avif",
                ".mp4", ".mkv", ".webm", ".m3u8", ".ts", ".avi", ".mov", ".mp3", ".wav", ".flac",
                ".css", ".js", ".cs3", ".zip", ".rar", ".7z", ".apk", ".ipa", ".exe",
                ".pdf", ".html", ".htm", ".md", ".txt"
            )
            val ignoredSocialHosts = setOf(
                "youtube.com", "www.youtube.com", "youtu.be",
                "discord.gg", "discord.com", "t.me", "twitter.com", "x.com",
                "reddit.com", "www.reddit.com", "patreon.com", "ko-fi.com",
                "buymeacoffee.com", "paypal.me", "imgur.com", "i.imgur.com"
            )
            val repoListKeys = setOf("pluginLists", "repositories", "repos", "lists", "repoUrls", "manifestUrls")

            fun isLikelyNestedRepoUrl(url: String, requireJsonExtension: Boolean = false): Boolean {
                val clean = url.trim().substringBefore("?").substringBefore("#").lowercase()
                if (!clean.startsWith("http://") && !clean.startsWith("https://")) return false
                if (clean.endsWith("/manifest.json")) return false
                if (ignoredAssetExts.any { clean.endsWith(it) }) return false
                val host = runCatching { java.net.URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
                if (host in ignoredSocialHosts) return false
                return !requireJsonExtension || clean.endsWith(".json")
            }

            fun processJsonPayload(
                raw: String,
                repoName: String,
                repoUrl: String,
                visited: MutableSet<String>,
                maxSubFetches: Int = 30,
                depth: Int = 0
            ) {
                if (depth > 3) return
                val trimmed = raw.trimStart()
                fun followUrlIfNeeded(candidateUrl: String, labelHint: String = "", requireJsonExtension: Boolean = false) {
                    val normalized = normalizeRemoteUrl(candidateUrl)
                    val lower = normalized.lowercase()
                    if (!isLikelyNestedRepoUrl(normalized, requireJsonExtension) || visited.contains(lower) || visited.size >= maxSubFetches) return
                    visited.add(lower)
                    val body = fetchTextUrl(normalized) ?: return
                    val subTrimmed = body.trimStart()
                    if (!subTrimmed.startsWith("[") && !subTrimmed.startsWith("{")) return
                    val subLabel = labelHint.ifBlank { normalized.substringAfterLast("/").substringBefore("?").take(30) }
                    val subName = "$repoName > $subLabel"
                    processJsonPayload(body, subName, normalized, visited, maxSubFetches, depth + 1)
                }

                if (trimmed.startsWith("[")) {
                    val arr = runCatching { Json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
                    if (arr != null) {
                        for (el in arr) {
                            if (el is JsonPrimitive && el !is JsonNull) {
                                val u = el.content.trim()
                                if (isLikelyNestedRepoUrl(u, requireJsonExtension = false)) followUrlIfNeeded(u)
                            } else if (el is JsonObject) {
                                // MegaRepo arrays of repo descriptors: { "name": "...", "url": "https://.../repo.json" }
                                val nestedUrl = listOf("url", "repoUrl", "manifestUrl", "listUrl")
                                    .firstNotNullOfOrNull { k -> (el[k] as? JsonPrimitive)?.content?.trim()?.takeIf { it.startsWith("http") } }
                                val hasPluginFile = listOf("scriptUrl", "script", "filename", "internalName", "apiVersion", "tvTypes")
                                    .any { k -> el[k] != null && (el[k] !is JsonPrimitive || (el[k] as JsonPrimitive).content.isNotBlank()) }
                                val subLabel = (el["name"] as? JsonPrimitive)?.content?.trim().orEmpty()
                                if (nestedUrl != null && !hasPluginFile && isLikelyNestedRepoUrl(nestedUrl)) {
                                    followUrlIfNeeded(nestedUrl, subLabel)
                                }
                            }
                        }
                    }
                    collectedEntries += parseCloudStreamPluginsRepoJson(raw, repoName, repoUrl)
                } else if (trimmed.startsWith("{")) {
                    val (rules, multiDec, extList) = parseHotSwappableManifestJson(raw, repoName, repoUrl)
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

                    // --- MegaRepo: recursively follow nested repo URL lists ---
                    val obj = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
                    if (obj != null) {
                        fun collectNestedUrls(node: JsonObject, objDepth: Int) {
                            if (objDepth > 3 || visited.size >= maxSubFetches) return
                            val listKeys = listOf("pluginLists", "repositories", "repos", "lists", "repoUrls", "manifestUrls", "addons", "extensions", "data", "items")
                            for (key in listKeys) {
                                val strictJsonKey = key !in repoListKeys
                                val arr = node[key] as? JsonArray ?: continue
                                for (el in arr) {
                                    if (visited.size >= maxSubFetches) break
                                    when (el) {
                                        is JsonPrimitive -> {
                                            val u = el.content.trim()
                                            if (isLikelyNestedRepoUrl(u, requireJsonExtension = strictJsonKey)) {
                                                followUrlIfNeeded(u, requireJsonExtension = strictJsonKey)
                                            }
                                        }
                                        is JsonObject -> {
                                            // Could be Stremio addon object: { "transportUrl": "...", "manifest": { ... } }
                                            val transportUrl = (el["transportUrl"] as? JsonPrimitive)?.content?.trim()
                                            val manifestObj = el["manifest"] as? JsonObject
                                            val hasPluginFile = listOf("scriptUrl", "script", "filename", "internalName", "apiVersion", "tvTypes")
                                                .any { k -> el[k] != null && (el[k] !is JsonPrimitive || (el[k] as JsonPrimitive).content.isNotBlank()) }
                                            if (transportUrl != null && manifestObj != null) {
                                                val mName = (manifestObj["name"] as? JsonPrimitive)?.content ?: (manifestObj["id"] as? JsonPrimitive)?.content ?: "Stremio Addon"
                                                val mId = (manifestObj["id"] as? JsonPrimitive)?.content ?: mName.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                                val mVer = (manifestObj["version"] as? JsonPrimitive)?.content ?: "1.0.0"
                                                val mDesc = (manifestObj["description"] as? JsonPrimitive)?.content ?: ""
                                                collectedEntries += ExternalRepoPluginEntry(
                                                    name = mName,
                                                    internalName = mId,
                                                    version = 1,
                                                    description = mDesc,
                                                    downloadUrl = transportUrl.removeSuffix("/manifest.json").let { "$it/manifest.json" },
                                                    repoName = repoName,
                                                    pluginKind = ExtensionKind.STREMIO_ADDON,
                                                    scriptUrl = transportUrl.removeSuffix("/manifest.json").let { "$it/manifest.json" },
                                                    versionText = mVer,
                                                    repoUrl = repoUrl
                                                )
                                            } else if (!hasPluginFile) {
                                                // Sub-repo object: { "name": "...", "url": "https://.../plugins.json" }
                                                val objUrl = listOf("url", "repoUrl", "manifestUrl", "listUrl")
                                                    .firstNotNullOfOrNull { k -> (el[k] as? JsonPrimitive)?.content?.trim()?.takeIf { it.startsWith("http") } }
                                                val subNameHint = (el["name"] as? JsonPrimitive)?.content?.trim().orEmpty()
                                                if (objUrl != null && isLikelyNestedRepoUrl(objUrl, requireJsonExtension = strictJsonKey)) {
                                                    followUrlIfNeeded(objUrl, subNameHint, requireJsonExtension = strictJsonKey)
                                                } else if (objUrl != null && objUrl.substringBefore("?").lowercase().endsWith("/manifest.json")) {
                                                    val sName = subNameHint.ifBlank { objUrl.substringAfter("//").substringBefore("/") }
                                                    collectedEntries += ExternalRepoPluginEntry(
                                                        name = sName,
                                                        internalName = sName.lowercase().replace(Regex("[^a-z0-9]+"), "_"),
                                                        version = 1,
                                                        description = "Stremio Addon",
                                                        downloadUrl = objUrl,
                                                        repoName = repoName,
                                                        pluginKind = ExtensionKind.STREMIO_ADDON,
                                                        scriptUrl = objUrl,
                                                        versionText = "1.0.0",
                                                        repoUrl = repoUrl
                                                    )
                                                }
                                                collectNestedUrls(el, objDepth + 1)
                                            }
                                        }
                                        else -> {}
                                    }
                                }
                            }
                        }
                        collectNestedUrls(obj, depth)
                    }
                }
            }

            for (repo in _repos.value) {
                var errMsg: String? = null
                var count = repo.discoveredCount
                val normalizedUrl = normalizeRemoteUrl(repo.url)
                val raw = runCatching {
                    fetchTextUrl(normalizedUrl)
                }.onFailure { errMsg = it.message ?: "Network error" }.getOrNull()
                if (raw.isNullOrBlank() && errMsg == null) {
                    errMsg = "Failed to fetch repo manifest"
                }

                if (!raw.isNullOrBlank()) {
                    val entriesBefore = collectedEntries.size
                    val repoVisited = mutableSetOf<String>()
                    processJsonPayload(raw, repo.name, normalizedUrl, repoVisited, maxSubFetches = 30)
                    count = collectedEntries.size - entriesBefore
                    if (count == 0 && errMsg == null) {
                        // Might still have applied rule overrides without entries
                        count = repo.discoveredCount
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
                persistExternalEntries()
                // Flag updates on installed extensions when remote catalog advertises a newer version
                val byUrlOrId = collectedEntries.associateBy { (it.scriptUrl ?: it.downloadUrl).trim().lowercase() }
                val updatedExt = _installedExtensions.value.map { ext ->
                    val match = byUrlOrId[ext.sourceUrl.trim().lowercase()]
                        ?: collectedEntries.firstOrNull {
                            it.internalName.equals(ext.id, ignoreCase = true) ||
                                it.name.equals(ext.name, ignoreCase = true)
                        }
                    val remoteVer = match?.versionText?.takeIf { isRemoteExtensionNewer(it, ext.version) }
                    if (remoteVer != null) ext.copy(remoteVersion = remoteVer) else ext
                }
                _installedExtensions.value = updatedExt
                persistInstalledExtensions()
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

    internal fun parseHotSwappableManifestJson(
        rawJson: String,
        repoName: String,
        repoUrl: String = ""
    ): ParsedManifestResult {
        val elem = runCatching { Json.parseToJsonElement(rawJson) }.getOrNull()
        val obj = elem as? JsonObject ?: return ParsedManifestResult(emptyMap())
        val out = linkedMapOf<String, PluginRuleOverride>()
        val extraEntries = mutableListOf<ExternalRepoPluginEntry>()

        fun primStr(o: JsonObject, k: String): String? =
            (o[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf { it.isNotBlank() }

        val customDecrypt = primStr(obj, "multiDecryptAPI") ?: primStr(obj, "multiDecryptApi")

        // Format A: Zenkai manifest / Nuvio providers array / CloudStream plugins array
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
            extraEntries += parseCloudStreamPluginsArray(pluginsSection, repoName, repoUrl)
        }
        val providersSection = obj["providers"]
        if (providersSection is JsonArray) {
            extraEntries += parseCloudStreamPluginsArray(providersSection, repoName, repoUrl)
        }
        val scrapersSection = obj["scrapers"]
        if (scrapersSection is JsonArray) {
            extraEntries += parseCloudStreamPluginsArray(scrapersSection, repoName, repoUrl)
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

    internal fun parseCloudStreamPluginsRepoJson(
        rawJson: String,
        repoName: String,
        repoUrl: String = ""
    ): List<ExternalRepoPluginEntry> {
        val arr = runCatching { Json.parseToJsonElement(rawJson) as? JsonArray }.getOrNull() ?: return emptyList()
        return parseCloudStreamPluginsArray(arr, repoName, repoUrl)
    }

    private fun parseCloudStreamPluginsArray(
        arr: JsonArray,
        repoName: String,
        repoUrl: String = ""
    ): List<ExternalRepoPluginEntry> {
        val repoBase = repoUrl.substringBeforeLast("/", "").trimEnd('/')
        val out = mutableListOf<ExternalRepoPluginEntry>()
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            fun str(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim().orEmpty()
            val name = str("name")
            if (name.isBlank()) continue
            val internalName = str("internalName").ifBlank { str("id") }.ifBlank { name }
            val verText = str("version").ifBlank { "1" }
            val ver = (o["version"] as? JsonPrimitive)?.intOrNull ?: verText.substringBefore(".").toIntOrNull() ?: 1
            val status = (o["status"] as? JsonPrimitive)?.intOrNull ?: 1
            val desc = str("description").ifBlank { str("site") }
            val rawUrl = str("scriptUrl").ifBlank { str("filename").let { fn -> if (fn.isNotBlank() && repoBase.isNotBlank() && !fn.startsWith("http")) "$repoBase/${fn.trimStart('/')}" else "" } }
                .ifBlank { str("url") }
            val absUrl = if (rawUrl.isNotBlank() && !rawUrl.startsWith("http") && !rawUrl.startsWith("stremio://") && repoBase.isNotBlank()) {
                "$repoBase/${rawUrl.trimStart('/')}"
            } else rawUrl
            val icon = str("iconUrl").ifBlank { str("logo") }.let { ic ->
                if (ic.isNotBlank() && !ic.startsWith("http") && repoBase.isNotBlank()) "$repoBase/${ic.trimStart('/')}" else ic
            }
            val lang = str("lang")
            val authors = (o["authors"] as? JsonArray)?.mapNotNull {
                (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim()
            }?.takeIf { it.isNotEmpty() } ?: listOfNotNull(str("author").takeIf { it.isNotBlank() })
            val tvTypes = ((o["tvTypes"] as? JsonArray) ?: (o["supportedTypes"] as? JsonArray))?.mapNotNull {
                (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim()?.takeIf { t -> t.isNotBlank() }
            }.orEmpty()

            val kindStr = str("kind").ifBlank { str("pluginType") }.lowercase()
            val cleanLower = absUrl.substringBefore("?").lowercase()
            val detectedKind = when {
                kindStr == "cs3" || cleanLower.endsWith(".cs3") -> ExtensionKind.CS3_PLUGIN
                kindStr == "stremio" || cleanLower.endsWith("/manifest.json") -> ExtensionKind.STREMIO_ADDON
                kindStr.contains("novel") || kindStr.contains("lnreader") || (cleanLower.endsWith(".js") && (lang.isNotBlank() && o.containsKey("site"))) -> ExtensionKind.JS_NOVEL_PLUGIN
                kindStr == "js" || kindStr.contains("movie") || kindStr.contains("video") || cleanLower.endsWith(".js") -> ExtensionKind.JS_MOVIE_PROVIDER
                else -> null
            }

            // Only map exact 1:1 built-in native implementations so users aren't tricked into
            // re-downloading already pre-installed sources; keep distinct plugins like VegaMovies,
            // CineStream, or similarly named third-party scrapers installable independently.
            val cleanId = internalName.lowercase().replace(Regex("[^a-z0-9]"), "")
            val cleanName = name.lowercase().replace(Regex("[^a-z0-9]"), "")
            val keys = setOf(cleanId, cleanName)
            val mapped = when {
                keys.any { it in setOf("uhdmovies", "uhdmoviesprovider") } -> "uhdmovies"
                keys.any { it in setOf("4khdhub", "4khdhubprovider") } -> "4khdhub"
                keys.any { it in setOf("streamplay", "streamplayprovider") } -> "streamplay"
                keys.any { it in setOf("vaplayer", "vaplayerprovider") } -> "vaplayer"
                keys.any { it in setOf("hdhub4u", "hdhub4uprovider") } -> "hdhub4u"
                keys.any { it in setOf("moviesdrive", "moviesdriveprovider") } -> "moviesdrive"
                keys.any { it in setOf("moviesmod", "moviesmodprovider") } -> "moviesmod"
                keys.any { it in setOf("dudefilms", "dudefilmsprovider") } -> "dudefilms"
                keys.any { it in setOf("bollyflix", "bollyflixprovider") } -> "bollyflix"
                keys.any { it in setOf("rogmovies", "rogmoviesprovider") } -> "rogmovies"
                keys.any { it in setOf("showbox", "showboxprovider", "febbox", "febboxprovider") } -> "showbox"
                keys.any { it in setOf("moviebox", "movieboxprovider") } -> "moviebox"
                else -> null
            }
            out += ExternalRepoPluginEntry(
                name = name,
                internalName = internalName,
                version = ver,
                description = desc,
                authors = authors,
                status = status,
                downloadUrl = absUrl,
                iconUrl = icon,
                repoName = repoName,
                mappedBuiltinId = mapped,
                pluginKind = detectedKind,
                scriptUrl = absUrl.takeIf {
                    cleanLower.endsWith(".cs3") || cleanLower.endsWith(".js") || detectedKind == ExtensionKind.STREMIO_ADDON || detectedKind == ExtensionKind.CS3_PLUGIN
                },
                versionText = verText,
                lang = lang,
                repoUrl = repoUrl,
                tvTypes = tvTypes
            )
        }
        return out
    }
}
