package com.lagradost.cloudstream3.plugins

import android.content.Context
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import java.io.File

data class PluginData(
    val url: String = "",
    val internalName: String = "",
    val isEnabled: Boolean = true,
    val filePath: String = "",
    val status: Int = 1
)

data class SitePlugin(
    val filePath: String = "",
    val status: Int = 1,
    val url: String = "",
    val internalName: String = ""
)

data class PluginWrapper(
    val plugin: SitePlugin,
    val repositoryData: RepositoryData? = null
)

object PluginManager {
    val plugins: MutableMap<String, PluginWrapper> = mutableMapOf()
    val onlinePlugins: MutableList<PluginData> = mutableListOf()

    fun getPluginsOnline(): Array<PluginData> = onlinePlugins.toTypedArray()

    fun unloadPlugin(filePath: String) {
        plugins.remove(filePath)
        PluginRegistrationBridge.unregisterOwner(filePath)
    }

    fun getPluginPath(context: Context, repositoryUrl: String, internalName: String): File {
        val baseDir = File(context.filesDir, "cs3_plugins")
        baseDir.mkdirs()
        val safeName = internalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(baseDir, "$safeName.cs3")
    }

    suspend fun loadSinglePlugin(context: Context, filePath: String): Boolean = false
}

object RepositoryManager {
    fun getRepositories(): Array<RepositoryData> = emptyArray()

    suspend fun getRepoPlugins(repository: RepositoryData): List<PluginData> = emptyList()
}
