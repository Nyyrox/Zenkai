@file:Suppress("unused")

package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CloudstreamPlugin

object PluginRegistrationBridge {
    val activeOwner = ThreadLocal<String?>()
    @Volatile
    private var loadingOwnerFallback: String? = null
    val registeredMainApis = mutableMapOf<String, MutableList<MainAPI>>()
    val registeredExtractorApis = mutableMapOf<String, MutableList<ExtractorApi>>()

    @Synchronized
    fun beginLoad(ownerKey: String) {
        activeOwner.set(ownerKey)
        loadingOwnerFallback = ownerKey
        registeredMainApis.remove(ownerKey)
        registeredExtractorApis.remove(ownerKey)
    }

    @Synchronized
    fun endLoad(ownerKey: String): Pair<List<MainAPI>, List<ExtractorApi>> {
        activeOwner.remove()
        if (loadingOwnerFallback == ownerKey) {
            loadingOwnerFallback = null
        }
        return (registeredMainApis[ownerKey]?.toList() ?: emptyList()) to
            (registeredExtractorApis[ownerKey]?.toList() ?: emptyList())
    }

    @Synchronized
    fun recordMainApi(api: MainAPI) {
        val owner = activeOwner.get() ?: loadingOwnerFallback
        if (!owner.isNullOrBlank()) {
            api.sourcePlugin = owner
            registeredMainApis.getOrPut(owner) { mutableListOf() }.add(api)
        }
        if (APIHolder.allProviders.none { it === api }) {
            APIHolder.allProviders.add(api)
        }
    }

    @Synchronized
    fun recordExtractorApi(api: ExtractorApi) {
        val owner = activeOwner.get() ?: loadingOwnerFallback
        if (!owner.isNullOrBlank()) {
            registeredExtractorApis.getOrPut(owner) { mutableListOf() }.add(api)
        }
        if (extractorApis.none { it === api }) {
            extractorApis.add(api)
        }
    }

    @Synchronized
    fun unregisterOwner(ownerKey: String) {
        val mains = registeredMainApis.remove(ownerKey).orEmpty()
        if (mains.isNotEmpty()) {
            APIHolder.allProviders.removeAll { it in mains || it.sourcePlugin == ownerKey }
        }
        val exts = registeredExtractorApis.remove(ownerKey).orEmpty()
        if (exts.isNotEmpty()) {
            extractorApis.removeAll { it in exts }
        }
    }
}

open class BasePlugin {
    open var filename: String? = null
    open var resources: Resources? = null
    open var openSettings: ((Context) -> Unit)? = null

    open fun load(context: Context) {
        load()
    }

    open fun load() {}

    open fun beforeUnload() {}

    fun registerMainAPI(element: MainAPI) {
        PluginRegistrationBridge.recordMainApi(element)
    }

    fun registerExtractorAPI(element: ExtractorApi) {
        PluginRegistrationBridge.recordExtractorApi(element)
    }

    companion object {
        @JvmField
        val `$stable`: Int = 0
    }
}

open class Plugin : BasePlugin() {
    companion object {
        @JvmField
        val `$stable`: Int = 0
    }
}
