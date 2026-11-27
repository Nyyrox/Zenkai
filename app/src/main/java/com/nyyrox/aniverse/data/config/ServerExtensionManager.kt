package com.nyyrox.aniverse.data.config

import android.content.Context
import android.content.SharedPreferences
import com.nyyrox.aniverse.data.DEFAULT_STATIC_PROVIDERS
import com.nyyrox.aniverse.data.extractor.AnikotoResolver
import com.nyyrox.aniverse.data.extractor.DirectStreamResolver
import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class ServerExtensionItem(
    val id: String,
    val name: String,
    val hasUpdate: Boolean = false,
    val isUpdating: Boolean = false
)

/**
 * Tracks extension-style streaming & movie sources, checks upstream domain/config manifests
 * (CloudStream CSX urls.json + Zenkai worker/server configs), and applies updates
 * persistently in-app without needing an APK rebuild.
 */
object ServerExtensionManager {
    private const val PREFS_NAME = "zenkai_server_extensions"
    private const val KEY_SHOW_UPDATES = "show_updates_available"
    private const val KEY_PREFIX_APPLIED = "applied_sig_"
    private const val KEY_PREFIX_OVERRIDE = "override_url_"
    private const val URLS_CONFIG_ENDPOINT =
        "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json"

    private data class ExtensionSpec(
        val id: String,
        val name: String,
        val urlKeys: Map<String, String> = emptyMap(),
        val providerKey: String? = null,
        val defaultWorkerKey: String? = null
    )

    private val specs = listOf(
        ExtensionSpec(
            id = "hdhub4u",
            name = "HDHub4u",
            urlKeys = mapOf(
                "hdhub4u" to "https://new17.hdhub4u.cl",
                "hubcloud" to "https://hubcloud.mov",
                "gdflix" to "https://new10.gdflix.io"
            )
        ),
        ExtensionSpec(
            id = "moviesdrive",
            name = "MoviesDrive",
            urlKeys = mapOf(
                "moviesdrive" to "https://new5.moviesdrive.cyou",
                "hubcloud" to "https://hubcloud.mov",
                "gdflix" to "https://new10.gdflix.io"
            )
        ),
        ExtensionSpec(
            id = "bollyflix",
            name = "BollyFlix",
            urlKeys = mapOf(
                "bollyflix" to "https://new1.bollyflix.tours",
                "gdflix" to "https://new10.gdflix.io"
            )
        ),
        ExtensionSpec(
            id = "rogmovies",
            name = "RogMovies",
            urlKeys = mapOf(
                "rogmovies" to "https://rogmovies.beauty",
                "vegamovies" to "https://1vegamovies.shop",
                "vcloud" to "https://vcloud.fit"
            )
        ),
        ExtensionSpec(
            id = "uhdmovies",
            name = "UHDMovies",
            urlKeys = mapOf(
                "uhdmovies" to "https://uhdmovies.ceo",
                "driveseed" to "https://driveseed.org"
            )
        ),
        ExtensionSpec(
            id = "4khdhub",
            name = "4KHDHub",
            urlKeys = mapOf(
                "4khdhub" to "https://4khdhub.one",
                "hubcloud" to "https://hubcloud.mov",
                "hubdrive" to "https://hubdrive.space"
            )
        ),
        ExtensionSpec(
            id = "streamplay",
            name = "StreamPlay"
        ),
        ExtensionSpec(
            id = "dudefilms",
            name = "DudeFilms",
            urlKeys = mapOf(
                "dudefilms" to "https://dudefilms.tours"
            )
        ),
        ExtensionSpec(
            id = "moviebox",
            name = "MovieBox",
            defaultWorkerKey = "zenkai_stream_proxy"
        ),
        ExtensionSpec(
            id = "flixcloud",
            name = "FlixCloud",
            providerKey = "flixcloud"
        ),
        ExtensionSpec(
            id = "megaplay",
            name = "MegaPlay",
            providerKey = "megaplay"
        ),
        ExtensionSpec(
            id = "vidstream",
            name = "Vidstream",
            providerKey = "vidstream"
        ),
        ExtensionSpec(
            id = "acdn",
            name = "ACDN",
            providerKey = "acdn"
        )
    )

    @Volatile
    private var appPrefs: SharedPreferences? = null

    @Volatile
    private var latestUrlsJson: JSONObject? = null

    private val _items = MutableStateFlow(specs.map { ServerExtensionItem(it.id, it.name) })
    val items: StateFlow<List<ServerExtensionItem>> = _items.asStateFlow()

    private val _showUpdatesOption = MutableStateFlow(true)
    val showUpdatesOption: StateFlow<Boolean> = _showUpdatesOption.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    fun init(context: Context) {
        if (appPrefs == null) {
            synchronized(this) {
                if (appPrefs == null) {
                    val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    appPrefs = p
                    _showUpdatesOption.value = p.getBoolean(KEY_SHOW_UPDATES, true)
                    val editor = p.edit()
                    var changed = false
                    for (spec in specs) {
                        if (!p.contains(KEY_PREFIX_APPLIED + spec.id)) {
                            editor.putString(KEY_PREFIX_APPLIED + spec.id, computeBaselineSignature(spec))
                            changed = true
                        }
                    }
                    if (changed) editor.apply()
                }
            }
        }
    }

    fun setShowUpdatesOption(context: Context, enabled: Boolean) {
        init(context)
        _showUpdatesOption.value = enabled
        appPrefs?.edit()?.putBoolean(KEY_SHOW_UPDATES, enabled)?.apply()
    }

    fun getUrlOverride(key: String): String? {
        return appPrefs?.getString(KEY_PREFIX_OVERRIDE + key, null)?.takeIf { it.startsWith("http") }
    }

    private fun computeBaselineSignature(spec: ExtensionSpec): String {
        if (spec.urlKeys.isNotEmpty()) {
            return spec.urlKeys.entries.sortedBy { it.key }.joinToString("|") { "${it.key}=${it.value}" }
        }
        if (spec.defaultWorkerKey != null) {
            return "w=${DynamicConfigManager.getWorkerUrl(spec.defaultWorkerKey, "")}"
        }
        val defProv = DEFAULT_STATIC_PROVIDERS.firstOrNull {
            it.id.contains(spec.providerKey.orEmpty(), ignoreCase = true) ||
                it.name.equals(spec.providerKey, ignoreCase = true)
        }
        return "p=${defProv?.pattern.orEmpty()}"
    }

    private fun computeCurrentSignature(spec: ExtensionSpec, urlsJson: JSONObject?): String {
        if (spec.urlKeys.isNotEmpty()) {
            return spec.urlKeys.keys.sorted().joinToString("|") { k ->
                val remoteVal = urlsJson?.optString(k).orEmpty().trim().trimEnd('/')
                val eff = if (remoteVal.startsWith("http")) remoteVal else spec.urlKeys[k].orEmpty()
                "$k=$eff"
            }
        }
        if (spec.defaultWorkerKey != null) {
            return "w=${DynamicConfigManager.getWorkerUrl(spec.defaultWorkerKey, "")}"
        }
        val activeProv = DynamicConfigManager.currentProviders.firstOrNull {
            it.id.contains(spec.providerKey.orEmpty(), ignoreCase = true) ||
                it.name.equals(spec.providerKey, ignoreCase = true)
        } ?: DEFAULT_STATIC_PROVIDERS.firstOrNull {
            it.id.contains(spec.providerKey.orEmpty(), ignoreCase = true) ||
                it.name.equals(spec.providerKey, ignoreCase = true)
        }
        return "p=${activeProv?.pattern.orEmpty()}"
    }

    suspend fun checkForUpdates(
        context: Context,
        onFetchRemoteConfig: (suspend () -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        init(context)
        if (_isChecking.value) return@withContext _items.value.any { it.hasUpdate }
        _isChecking.value = true
        try {
            runCatching { onFetchRemoteConfig?.invoke() }
            val urlsJson = runCatching {
                val req = Request.Builder().url(URLS_CONFIG_ENDPOINT).build()
                ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) JSONObject(resp.body.string()) else null
                }
            }.getOrNull()
            if (urlsJson != null) latestUrlsJson = urlsJson

            val p = appPrefs
            _items.value = specs.map { spec ->
                val remoteSig = computeCurrentSignature(spec, urlsJson ?: latestUrlsJson)
                val appliedSig = p?.getString(KEY_PREFIX_APPLIED + spec.id, null)
                    ?: computeBaselineSignature(spec)
                ServerExtensionItem(
                    id = spec.id,
                    name = spec.name,
                    hasUpdate = remoteSig != appliedSig,
                    isUpdating = false
                )
            }
            _items.value.any { it.hasUpdate }
        } finally {
            _isChecking.value = false
        }
    }

    suspend fun updateServer(
        context: Context,
        id: String,
        onRefreshRemoteConfig: (suspend () -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        init(context)
        val spec = specs.firstOrNull { it.id == id } ?: return@withContext
        _items.value = _items.value.map { if (it.id == id) it.copy(isUpdating = true) else it }
        try {
            if (spec.urlKeys.isNotEmpty() && latestUrlsJson == null) {
                runCatching {
                    val req = Request.Builder().url(URLS_CONFIG_ENDPOINT).build()
                    ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) latestUrlsJson = JSONObject(resp.body.string())
                    }
                }
            }
            val urlsJson = latestUrlsJson
            val editor = appPrefs?.edit()
            if (spec.urlKeys.isNotEmpty() && urlsJson != null && editor != null) {
                spec.urlKeys.keys.forEach { k ->
                    val v = urlsJson.optString(k).trim().trimEnd('/')
                    if (v.startsWith("http")) {
                        editor.putString(KEY_PREFIX_OVERRIDE + k, v)
                    }
                }
                CloudStreamLinkExtractor.invalidateDynamicUrlCache()
            } else {
                runCatching { onRefreshRemoteConfig?.invoke() }
                ReAnimeResolver.clearStreamCache()
                AnikotoResolver.clearStreamCache()
                DirectStreamResolver.clearDirectStreamCache()
            }
            val newSig = computeCurrentSignature(spec, urlsJson)
            editor?.putString(KEY_PREFIX_APPLIED + spec.id, newSig)?.apply()
        } finally {
            _items.value = _items.value.map {
                if (it.id == id) it.copy(hasUpdate = false, isUpdating = false) else it
            }
        }
    }

    suspend fun updateAllAvailable(
        context: Context,
        onRefreshRemoteConfig: (suspend () -> Unit)? = null
    ) {
        init(context)
        val toUpdate = _items.value.filter { it.hasUpdate }.map { it.id }
        for (id in toUpdate) {
            updateServer(context, id, onRefreshRemoteConfig)
        }
    }
}
