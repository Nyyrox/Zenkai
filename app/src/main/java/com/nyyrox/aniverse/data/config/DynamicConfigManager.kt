package com.nyyrox.aniverse.data.config

import com.nyyrox.aniverse.data.DEFAULT_STATIC_PROVIDERS
import com.nyyrox.aniverse.data.Provider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DynamicConfigManager {
    private val _activeProviders = MutableStateFlow<List<Provider>>(DEFAULT_STATIC_PROVIDERS)
    val activeProviders: StateFlow<List<Provider>> = _activeProviders.asStateFlow()

    private val _workerConfigs = MutableStateFlow<Map<String, String>>(
        buildMap {
            com.nyyrox.aniverse.BuildConfig.STREAM_PROXY_URL.takeIf { it.isNotBlank() }?.let { put("zenkai_stream_proxy", it) }
            com.nyyrox.aniverse.BuildConfig.MANGA_WORKER_URL.takeIf { it.isNotBlank() }?.let { put("manga_worker_origin", it) }
            com.nyyrox.aniverse.BuildConfig.MANGA_PROXY_URL.takeIf { it.isNotBlank() }?.let { put("manga_proxy_origin", it) }
            com.nyyrox.aniverse.BuildConfig.DEKHO_WORKER_URL.takeIf { it.isNotBlank() }?.let { put("dekho_direct_worker", it) }
            com.nyyrox.aniverse.BuildConfig.MULTI_WORKER_URL.takeIf { it.isNotBlank() }?.let { put("direct_multi_worker", it) }
        }
    )
    val workerConfigs: StateFlow<Map<String, String>> = _workerConfigs.asStateFlow()

    fun updateProviders(servers: List<Provider>) {
        val directServers = servers.filterNot { it.isEmbedOnly }
        if (directServers.isNotEmpty()) {
            val remoteIds = directServers.map { it.id }.toSet()
            _activeProviders.value = directServers + DEFAULT_STATIC_PROVIDERS.filter { it.id !in remoteIds }
        }
    }

    fun updateWorkerConfigs(configs: Map<String, String>) {
        if (configs.isNotEmpty()) {
            _workerConfigs.value = _workerConfigs.value + configs
        }
    }

    fun getWorkerUrl(key: String, fallback: String): String {
        return _workerConfigs.value[key]?.takeIf { it.isNotBlank() } ?: fallback
    }

    val currentProviders: List<Provider> get() = _activeProviders.value
    val currentSubProviders: List<Provider> get() = _activeProviders.value.filter { !it.isDub && !it.isMulti }
    val currentDubProviders: List<Provider> get() = _activeProviders.value.filter { it.isDub }
    val currentMultiProviders: List<Provider> get() = _activeProviders.value.filter { it.isMulti }
}
