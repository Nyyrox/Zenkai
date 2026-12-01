package com.nyyrox.aniverse.data.config

import android.content.Context
import android.util.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.ProviderType
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TorrentLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.PluginRegistrationBridge
import com.lagradost.cloudstream3.plugins.PluginWrapper
import com.lagradost.cloudstream3.plugins.SitePlugin
import com.lagradost.cloudstream3.syncproviders.SyncIdName
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.extractorApis
import com.lagradost.cloudstream3.utils.httpsify
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.MovieStreamResult
import com.nyyrox.aniverse.data.movie.MovieSubtitle
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/**
 * Runtime compatibility host for CloudStream `.cs3` compiled Android DEX plugins.
 *
 * Security (Android 14+ targetSdk 36): `.cs3` bundles live under app-private
 * `filesDir/zenkai_cs3` and are explicitly marked read-only (`setReadOnly()`)
 * prior to instantiating `DexClassLoader`.
 */
object CloudStreamCs3Runtime {

    private const val TAG = "CS3Runtime"

    data class Cs3ArchiveMetadata(
        val id: String,
        val name: String,
        val version: String,
        val entryClassName: String,
        val description: String,
        val authors: List<String>,
        val iconUrl: String,
        val types: List<String>,
        val hasClassesDex: Boolean
    )

    data class ManualSearchMatch(
        val title: String,
        val url: String,
        val year: Int? = null,
        val type: String = "movie",
        val posterUrl: String = ""
    )

    private data class LoadedCs3Bundle(
        val ownerKey: String,
        val filePath: String,
        val entryClassName: String,
        val classLoader: DexClassLoader,
        val pluginInstance: BasePlugin,
        val mainApis: List<MainAPI>,
        val extractorApis: List<ExtractorApi>
    )

    private val loadedBundles = ConcurrentHashMap<String, LoadedCs3Bundle>()
    private val lastLoadErrors = ConcurrentHashMap<String, String>()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        CloudStreamApp.appContext = appCtx
        com.lagradost.cloudstream3.initClient(appCtx)
    }

    fun cs3StorageDir(context: Context): File {
        return File(context.applicationContext.filesDir, "zenkai_cs3").apply { mkdirs() }
    }

    private fun odexDir(context: Context): File {
        return File(context.applicationContext.codeCacheDir, "zenkai_cs3_odex").apply { mkdirs() }
    }

    fun mapTvTypesToZenkaiTypes(tvTypes: Collection<String>): List<String> {
        val out = linkedSetOf<String>()
        tvTypes.forEach { raw ->
            when (raw.trim().lowercase(Locale.US)) {
                "movie", "movies", "film", "animemovie", "documentary" -> out += "movie"
                "tvseries", "tv", "series", "show", "tvshow", "asiandrama", "cartoon" -> out += "series"
                "anime", "animemovies", "ova", "donghua" -> out += "anime"
                "animemovie" -> {
                    out += "movie"
                    out += "anime"
                }
                "live" -> {
                    out += "movie"
                    out += "series"
                }
            }
        }
        return out.toList().ifEmpty { listOf("movie", "series") }
    }

    private fun mapMainApiTypesToZenkai(apis: List<MainAPI>): List<String> {
        val names = apis.flatMap { it.supportedTypes }.map { it.name }
        return mapTvTypesToZenkaiTypes(names)
    }

    fun inspectCs3Archive(file: File, fallbackName: String = "", sourceUrl: String = ""): Result<Cs3ArchiveMetadata> {
        if (!file.exists() || !file.isFile || file.length() < 64L) {
            return Result.failure(IllegalArgumentException("Downloaded .cs3 file is missing or empty"))
        }
        return runCatching {
            ZipFile(file).use { zip ->
                val hasDex = zip.getEntry("classes.dex") != null
                if (!hasDex) {
                    throw IllegalStateException("Archive is not a valid CloudStream .cs3 plugin (missing classes.dex)")
                }
                val manifestEntry = zip.getEntry("manifest.json")
                    ?: throw IllegalStateException("Archive is missing manifest.json")
                val rawManifest = zip.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val obj = JSONObject(rawManifest)
                val entryClass = obj.optString("pluginClassName").trim()
                if (entryClass.isBlank()) {
                    throw IllegalStateException("manifest.json does not specify pluginClassName")
                }
                val rawName = obj.optString("name").trim()
                    .ifBlank { fallbackName.trim() }
                    .ifBlank { sourceUrl.substringAfterLast("/").substringBefore(".cs3").ifBlank { "CS3 Plugin" } }
                val rawId = obj.optString("internalName").trim()
                    .ifBlank { obj.optString("id").trim() }
                    .ifBlank { rawName }
                    .lowercase(Locale.US)
                    .replace(Regex("""[^a-z0-9_]+"""), "_")
                    .trim('_')
                    .ifBlank { "cs3_${System.currentTimeMillis()}" }
                val verAny = obj.opt("version")
                val version = when (verAny) {
                    is Number -> verAny.toString()
                    is String -> verAny.trim().ifBlank { "1" }
                    else -> "1"
                }
                val desc = obj.optString("description").trim()
                val iconUrl = obj.optString("iconUrl").trim()
                val authorsArr = obj.optJSONArray("authors") ?: JSONArray()
                val authors = (0 until authorsArr.length()).mapNotNull {
                    authorsArr.optString(it).trim().takeIf { a -> a.isNotBlank() }
                }
                val tvArr = obj.optJSONArray("tvTypes") ?: JSONArray()
                val tvRaw = (0 until tvArr.length()).mapNotNull {
                    tvArr.optString(it).trim().takeIf { t -> t.isNotBlank() }
                }
                Cs3ArchiveMetadata(
                    id = rawId,
                    name = rawName,
                    version = version,
                    entryClassName = entryClass,
                    description = desc,
                    authors = authors,
                    iconUrl = iconUrl,
                    types = if (tvRaw.isEmpty()) emptyList() else mapTvTypesToZenkaiTypes(tvRaw),
                    hasClassesDex = true
                )
            }
        }
    }

    private fun buildCandidateDownloadUrls(url: String): List<String> {
        val trimmed = url.trim()
        val out = linkedSetOf<String>()
        if (trimmed.isNotBlank()) out += trimmed
        val rawMatch = Regex("""^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (rawMatch != null) {
            val (owner, repo, branch, path) = rawMatch.destructured
            out += "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
        }
        val jsdMatch = Regex("""^https?://cdn\.jsdelivr\.net/gh/([^/]+)/([^/@]+)@([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (jsdMatch != null) {
            val (owner, repo, branch, path) = jsdMatch.destructured
            out += "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        }
        return out.toList()
    }

    suspend fun downloadCs3ToPrivateFile(
        context: Context,
        url: String,
        serverId: String
    ): Result<File> = withContext(Dispatchers.IO) {
        init(context)
        val dir = cs3StorageDir(context)
        val safeName = serverId.lowercase(Locale.US).replace(Regex("""[^a-z0-9_-]+"""), "_")
        val dest = File(dir, "$safeName.cs3")
        val tmp = File(dir, "$safeName.cs3.tmp")
        runCatching {
            val candidates = buildCandidateDownloadUrls(url)
            var downloadedBytes: ByteArray? = null
            var lastErr: Throwable? = null
            val maxCs3Bytes = 50L * 1024L * 1024L
            for (cand in candidates) {
                try {
                    val req = Request.Builder()
                        .url(cand)
                        .header("User-Agent", "Mozilla/5.0 ZenkaiCS3/1.0")
                        .build()
                    ZenkaiPlayerEngine.sharedOkHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code} downloading .cs3")
                        }
                        val declaredLen = resp.body.contentLength()
                        if (declaredLen > maxCs3Bytes) {
                            throw IllegalStateException(".cs3 exceeds 50 MB size limit")
                        }
                        resp.body.byteStream().use { input ->
                            tmp.outputStream().use { out ->
                                val buf = ByteArray(16 * 1024)
                                var total = 0L
                                var read: Int
                                while (input.read(buf).also { read = it } != -1) {
                                    total += read
                                    if (total > maxCs3Bytes) {
                                        throw IllegalStateException(".cs3 exceeds 50 MB size limit")
                                    }
                                    out.write(buf, 0, read)
                                }
                            }
                        }
                    }
                    val fileSize = tmp.length()
                    if (fileSize < 64L) {
                        throw IllegalStateException("Invalid empty .cs3 ZIP archive from $cand")
                    }
                    val magic = ByteArray(2)
                    tmp.inputStream().use { it.read(magic) }
                    if (magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                        throw IllegalStateException("Invalid .cs3 ZIP archive from $cand")
                    }
                    downloadedBytes = ByteArray(1) // signal success without holding 50MB in RAM
                    break
                } catch (t: Throwable) {
                    runCatching { tmp.delete() }
                    lastErr = t
                }
            }
            if (downloadedBytes == null) throw (lastErr ?: IllegalStateException("Failed downloading .cs3"))
            val hasDex = runCatching {
                ZipFile(tmp).use { zip ->
                    zip.getEntry("classes.dex") != null
                }
            }.getOrDefault(false)
            if (!hasDex) {
                throw IllegalStateException("Downloaded .cs3 archive does not contain classes.dex")
            }
            if (dest.exists()) runCatching { dest.setWritable(true, true); dest.delete() }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            // Required on Android 14+ (targetSdk >= 34): read-only file before DexClassLoader
            dest.setReadable(true, true)
            dest.setReadOnly()
            preparePlayableDexFile(context, serverId, dest)
            dest
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    private fun preparePlayableDexFile(context: Context, serverId: String, cs3File: File): File {
        val dir = cs3StorageDir(context)
        val safeName = serverId.lowercase(Locale.US).replace(Regex("""[^a-z0-9_-]+"""), "_")
        ZipFile(cs3File).use { zip ->
            val dexEntries = zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.startsWith("classes") && it.name.endsWith(".dex") }
                .toList()
            if (dexEntries.size > 1) {
                val jarFile = File(dir, "$safeName.jar")
                if (!jarFile.exists() || jarFile.length() != cs3File.length() || jarFile.lastModified() < cs3File.lastModified()) {
                    if (jarFile.exists()) {
                        jarFile.setWritable(true, true)
                        jarFile.delete()
                    }
                    jarFile.writeBytes(cs3File.readBytes())
                }
                jarFile.setReadable(true, true)
                jarFile.setReadOnly()
                return jarFile
            }

            val classesDex = zip.getEntry("classes.dex")
                ?: throw IllegalStateException("Missing classes.dex inside ${cs3File.name}")
            val dexFile = File(dir, "$safeName.dex")
            val expectedSize = classesDex.size
            if (!dexFile.exists() || dexFile.length() == 0L || (expectedSize > 0 && dexFile.length() != expectedSize) || dexFile.lastModified() < cs3File.lastModified()) {
                if (dexFile.exists()) {
                    dexFile.setWritable(true, true)
                    dexFile.delete()
                }
                zip.getInputStream(classesDex).use { input ->
                    dexFile.outputStream().use { out -> input.copyTo(out) }
                }
            }
            dexFile.setReadable(true, true)
            dexFile.setReadOnly()
            return dexFile
        }
    }

    @Synchronized
    fun loadPlugin(context: Context, plugin: InstalledExtensionPlugin): Result<List<String>> {
        init(context)
        val appCtx = context.applicationContext
        val path = plugin.pluginFilePath.trim()
        if (path.isBlank()) {
            val err = IllegalStateException("Missing .cs3 file path for ${plugin.name}")
            lastLoadErrors[plugin.serverId] = err.message.orEmpty()
            return Result.failure(err)
        }
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            val err = IllegalStateException(".cs3 file not found on disk: ${file.name}")
            lastLoadErrors[plugin.serverId] = err.message.orEmpty()
            return Result.failure(err)
        }

        val entryClass = plugin.entryClassName.trim().ifBlank {
            inspectCs3Archive(file, plugin.name, plugin.sourceUrl).getOrNull()?.entryClassName.orEmpty()
        }
        if (entryClass.isBlank()) {
            val err = IllegalStateException("Could not find pluginClassName inside ${file.name}")
            lastLoadErrors[plugin.serverId] = err.message.orEmpty()
            return Result.failure(err)
        }

        unloadPlugin(plugin.serverId)

        return runCatching {
            // Ensure file and extracted .dex/.jar are strictly read-only for Android 14+ DexClassLoader enforcement
            if (file.canWrite()) {
                file.setReadable(true, true)
                file.setReadOnly()
            }
            val playableFile = preparePlayableDexFile(appCtx, plugin.serverId, file)
            if (playableFile.canWrite()) {
                playableFile.setReadable(true, true)
                playableFile.setReadOnly()
            }
            // Use the app's own classloader as parent so the plugin sees our compat stubs.
            // BasePlugin.class.classLoader is the canonical loader that loaded our Plugin hierarchy.
            val parentLoader = BasePlugin::class.java.classLoader
                ?: appCtx.classLoader
            val loader = DexClassLoader(
                playableFile.absolutePath,
                odexDir(appCtx).absolutePath,
                null,
                parentLoader
            )
            val clazz = try {
                loader.loadClass(entryClass)
            } catch (e: Throwable) {
                // Stale ODEX cache can cause VerifyError / NoClassDefFoundError; wipe and retry once
                Log.w(TAG, "loadClass($entryClass) failed, clearing ODEX cache and retrying: ${e.message}")
                odexDir(appCtx).listFiles()?.forEach { it.delete() }
                val freshLoader = DexClassLoader(
                    playableFile.absolutePath,
                    odexDir(appCtx).absolutePath,
                    null,
                    parentLoader
                )
                freshLoader.loadClass(entryClass)
            }

            // Instantiate the plugin entry-point class
            val rawInstance = try {
                clazz.getDeclaredConstructor().newInstance()
            } catch (e: Throwable) {
                // Log the full class hierarchy for diagnostics
                val chain = generateSequence(clazz as Class<*>?) { it.superclass }
                    .joinToString(" -> ") { "${it.name}@${it.classLoader?.javaClass?.simpleName}" }
                Log.e(TAG, "newInstance() failed for $entryClass; hierarchy: $chain", e)
                throw e
            }

            val instance = rawInstance as? BasePlugin
            if (instance == null) {
                // The cast failed — log detailed classloader diagnostics
                val chain = generateSequence(clazz as Class<*>?) { it.superclass }
                    .joinToString(" -> ") { "${it.name}@${it.classLoader?.javaClass?.simpleName}" }
                val appBasePlugin = BasePlugin::class.java
                Log.e(TAG, "Cast failed for $entryClass; hierarchy: $chain")
                Log.e(TAG, "App BasePlugin loader: ${appBasePlugin.classLoader?.javaClass?.simpleName}, " +
                    "Plugin BasePlugin loader: ${
                        generateSequence(clazz as Class<*>?) { it.superclass }
                            .firstOrNull { it.name == appBasePlugin.name }
                            ?.classLoader?.javaClass?.simpleName ?: "NOT_FOUND"
                    }")

                // Fallback: if the plugin's superclass chain DOES contain our class name but from a
                // different classloader (class identity mismatch), use reflection to invoke load() directly
                val pluginBase = generateSequence(clazz as Class<*>?) { it.superclass }
                    .firstOrNull { it.name == "com.lagradost.cloudstream3.plugins.Plugin" || it.name == "com.lagradost.cloudstream3.plugins.BasePlugin" }
                if (pluginBase != null) {
                    Log.w(TAG, "Attempting reflective plugin load for $entryClass despite classloader mismatch")
                    val wrapper = ReflectivePluginWrapper(rawInstance, clazz)
                    wrapper.filename = file.absolutePath
                    wrapper.resources = createPluginResourcesIfNeeded(appCtx, file)
                    val ownerKey = plugin.serverId
                    PluginRegistrationBridge.beginLoad(ownerKey)
                    try {
                        wrapper.load(appCtx)
                    } finally { /* endLoad below */ }
                    val (mains, exts) = PluginRegistrationBridge.endLoad(ownerKey)
                    finalizeLoadedBundle(plugin, file, entryClass, loader, wrapper, mains, exts)
                    val resolvedTypes = if (mains.isNotEmpty()) mapMainApiTypesToZenkai(mains) else plugin.types
                    lastLoadErrors.remove(ownerKey)
                    Log.i(TAG, "Loaded CS3 plugin ${plugin.name} (reflective): ${mains.size} MainAPI(s), ${exts.size} ExtractorAPI(s)")
                    return@runCatching resolvedTypes
                }

                throw IllegalStateException("$entryClass does not extend com.lagradost.cloudstream3.plugins.BasePlugin")
            }

            instance.filename = file.absolutePath
            instance.resources = createPluginResourcesIfNeeded(appCtx, file)

            val ownerKey = plugin.serverId
            PluginRegistrationBridge.beginLoad(ownerKey)
            try {
                instance.load(appCtx)
            } finally {
                // Keep cleanup paired if exception thrown
            }
            val (mains, exts) = PluginRegistrationBridge.endLoad(ownerKey)
            finalizeLoadedBundle(plugin, file, entryClass, loader, instance, mains, exts)
            val resolvedTypes = if (mains.isNotEmpty()) mapMainApiTypesToZenkai(mains) else plugin.types
            lastLoadErrors.remove(ownerKey)
            Log.i(TAG, "Loaded CS3 plugin ${plugin.name}: ${mains.size} MainAPI(s), ${exts.size} ExtractorAPI(s), types=$resolvedTypes")
            resolvedTypes
        }.onFailure { err ->
            val rootMsg = generateSequence(err) { it.cause }
                .mapNotNull { it.message?.takeIf { m -> m.isNotBlank() } ?: it.javaClass.simpleName }
                .distinct()
                .take(3)
                .joinToString(": ")
            lastLoadErrors[plugin.serverId] = rootMsg.ifBlank { err.javaClass.simpleName }
            Log.e(TAG, "Failed loading CS3 plugin ${plugin.name}: $rootMsg", err)
            runCatching { PluginRegistrationBridge.endLoad(plugin.serverId) }
        }
    }

    /**
     * Reflective wrapper for plugins whose BasePlugin comes from a different classloader.
     * Delegates load()/beforeUnload() via reflection while keeping our compat bridge functional.
     */
    private class ReflectivePluginWrapper(
        private val delegate: Any,
        private val delegateClass: Class<*>
    ) : BasePlugin() {

        override fun load(context: Context) {
            // The plugin's registerMainAPI/registerExtractorAPI calls go through its own
            // BasePlugin which won't reach our PluginRegistrationBridge. So we also hook
            // the global APIHolder and extractorApis lists to capture registrations.
            val mainsBefore = APIHolder.allProviders.toList()
            val extsBefore = com.lagradost.cloudstream3.utils.extractorApis.toList()

            try {
                val loadCtx = delegateClass.getMethod("load", Context::class.java)
                loadCtx.invoke(delegate, context)
            } catch (e: java.lang.reflect.InvocationTargetException) {
                throw e.targetException ?: e
            } catch (e: NoSuchMethodException) {
                // Try no-arg load()
                runCatching {
                    val loadNoArg = delegateClass.getMethod("load")
                    loadNoArg.invoke(delegate)
                }
            }

            // Capture any MainAPIs/ExtractorAPIs that the plugin registered through its own class hierarchy
            val newMains = APIHolder.allProviders.filter { it !in mainsBefore }
            val newExts = com.lagradost.cloudstream3.utils.extractorApis.filter { it !in extsBefore }
            newMains.forEach { PluginRegistrationBridge.recordMainApi(it) }
            newExts.forEach { PluginRegistrationBridge.recordExtractorApi(it) }
        }

        override fun beforeUnload() {
            runCatching {
                delegateClass.getMethod("beforeUnload").invoke(delegate)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createPluginResourcesIfNeeded(context: Context, cs3File: File): android.content.res.Resources? {
        return runCatching {
            val needsRes = ZipFile(cs3File).use { zip ->
                zip.getEntry("resources.arsc") != null || run {
                    val m = zip.getEntry("manifest.json") ?: return@use false
                    val text = zip.getInputStream(m).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    JSONObject(text).optBoolean("requiresResources", false)
                }
            }
            if (!needsRes) return null
            val assets = android.content.res.AssetManager::class.java.getDeclaredConstructor().newInstance()
            val addAssetPath = android.content.res.AssetManager::class.java.getMethod("addAssetPath", String::class.java)
            addAssetPath.invoke(assets, cs3File.absolutePath)
            val baseRes = context.resources
            android.content.res.Resources(assets, baseRes.displayMetrics, baseRes.configuration)
        }.getOrNull()
    }

    private fun finalizeLoadedBundle(
        plugin: InstalledExtensionPlugin,
        file: File,
        entryClass: String,
        classLoader: DexClassLoader,
        instance: BasePlugin,
        mains: List<MainAPI>,
        exts: List<ExtractorApi>
    ) {
        val ownerKey = plugin.serverId
        mains.forEach { api ->
            runCatching { api.init() }
            APIHolder.addPluginMapping(api)
        }
        loadedBundles[ownerKey] = LoadedCs3Bundle(
            ownerKey = ownerKey,
            filePath = file.absolutePath,
            entryClassName = entryClass,
            classLoader = classLoader,
            pluginInstance = instance,
            mainApis = mains,
            extractorApis = exts
        )
        PluginManager.plugins[file.absolutePath] = PluginWrapper(
            plugin = SitePlugin(
                filePath = file.absolutePath,
                status = 1,
                url = plugin.sourceUrl,
                internalName = plugin.name
            ),
            repositoryData = null
        )
        MainActivity.afterPluginsLoadedEvent(true)
    }

    private data class CachedLoadEntry(
        val response: LoadResponse,
        val cachedAtMs: Long
    )

    private val loadResponseCache = ConcurrentHashMap<String, CachedLoadEntry>()
    private const val LOAD_CACHE_TTL_MS = 10L * 60L * 1000L

    @Synchronized
    fun unloadPlugin(serverId: String) {
        val existing = loadedBundles.remove(serverId)
        if (existing != null) {
            existing.mainApis.forEach { APIHolder.removePluginMapping(it) }
            PluginManager.unloadPlugin(existing.filePath)
            runCatching { existing.pluginInstance.beforeUnload() }
        }
        PluginRegistrationBridge.unregisterOwner(serverId)
    }

    fun getRegisteredApis(serverId: String): List<MainAPI> {
        return loadedBundles[serverId]?.mainApis.orEmpty()
    }

    private suspend fun ensureBundleLoaded(plugin: InstalledExtensionPlugin): LoadedCs3Bundle? {
        loadedBundles[plugin.serverId]?.let { return it }
        val ctx = appContext ?: CloudStreamApp.appContext ?: return null

        val existingFile = plugin.pluginFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (existingFile != null && existingFile.exists()) {
            loadPlugin(ctx, plugin)
            loadedBundles[plugin.serverId]?.let { return it }
        }

        if (plugin.sourceUrl.startsWith("http", ignoreCase = true)) {
            val dl = downloadCs3ToPrivateFile(ctx, plugin.sourceUrl, plugin.serverId).getOrNull()
            if (dl != null) {
                val updated = plugin.copy(pluginFilePath = dl.absolutePath)
                loadPlugin(ctx, updated)
                return loadedBundles[plugin.serverId]
            }
        }
        return null
    }

    private fun filterMatchingApis(apis: List<MainAPI>, type: String): List<MainAPI> {
        val reqType = type.lowercase(Locale.US)
        val filtered = apis.filter { api ->
            when (reqType) {
                "anime" -> api.supportedTypes.any {
                    it == TvType.Anime || it == TvType.AnimeMovie || it == TvType.OVA || it == TvType.TvSeries
                }
                "tv", "series" -> api.supportedTypes.any {
                    it == TvType.TvSeries || it == TvType.AsianDrama || it == TvType.Cartoon || it == TvType.Anime || it == TvType.Documentary
                }
                else -> api.supportedTypes.any {
                    it == TvType.Movie || it == TvType.AnimeMovie || it == TvType.Documentary || it == TvType.Others || it == TvType.Live
                }
            }
        }
        return filtered.ifEmpty { apis }
    }

    private suspend fun loadCachedOrFetch(api: MainAPI, url: String): Result<LoadResponse> {
        val key = "${api.javaClass.name}|$url"
        val now = System.currentTimeMillis()
        loadResponseCache[key]?.let { cached ->
            if (now - cached.cachedAtMs <= LOAD_CACHE_TTL_MS) {
                return Result.success(cached.response)
            }
            loadResponseCache.remove(key)
        }
        return try {
            val timeoutMs = api.loadTimeoutMs ?: 16_000L
            val loaded = withTimeoutOrNull(timeoutMs) { api.load(url) }
            if (loaded != null) {
                if (loadResponseCache.size > 64) {
                    val oldestKey = loadResponseCache.entries.minByOrNull { it.value.cachedAtMs }?.key
                    if (oldestKey != null) loadResponseCache.remove(oldestKey)
                }
                loadResponseCache[key] = CachedLoadEntry(loaded, now)
                Result.success(loaded)
            } else {
                Result.failure(IllegalStateException("Provider load() returned null/timed out for $url"))
            }
        } catch (t: Throwable) {
            val detail = generateSequence(t) { it.cause }
                .mapNotNull { it.message?.takeIf { m -> m.isNotBlank() } ?: it.javaClass.simpleName }
                .distinct()
                .take(2)
                .joinToString(": ")
            Result.failure(IllegalStateException(detail.ifBlank { t.javaClass.simpleName }, t))
        }
    }

    suspend fun resolveStreams(
        plugin: InstalledExtensionPlugin,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        year: String? = null,
        imdbId: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null,
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        audio: String? = null,
        animeEpisode: Int? = null
    ): MovieStreamResult? = withContext(Dispatchers.IO) {
        val bundle = ensureBundleLoaded(plugin)
            ?: return@withContext MovieStreamResult(
                success = false,
                server = plugin.name,
                title = title.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                error = lastLoadErrors[plugin.serverId]?.let { "${plugin.name} init failed: $it" }
                    ?: "${plugin.name} (.cs3) could not be initialized on this device."
            )

        val apis = bundle.mainApis
        if (apis.isEmpty()) {
            return@withContext MovieStreamResult(
                success = false,
                server = plugin.name,
                title = title.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                error = "${plugin.name} registered no MainAPI providers."
            )
        }

        val matchingApis = filterMatchingApis(apis, type)
        val collectedStreams = java.util.Collections.synchronizedList(mutableListOf<MovieStream>())
        val collectedSubs = java.util.Collections.synchronizedList(mutableListOf<MovieSubtitle>())
        var lastError: String? = null
        val displayTitle = title?.trim().takeIf { !it.isNullOrBlank() } ?: plugin.name

        for (api in matchingApis) {
            val perApiResult = runCatching {
                resolveSingleApi(
                    api = api,
                    pluginName = plugin.name,
                    extraExtractors = bundle.extractorApis,
                    tmdbId = tmdbId,
                    type = type,
                    season = season,
                    episode = episode,
                    animeEpisode = animeEpisode,
                    title = title,
                    year = year,
                    imdbId = imdbId,
                    anilistId = anilistId,
                    malId = malId,
                    kitsuId = kitsuId,
                    audio = audio,
                    onPartialResult = onPartialResult
                )
            }.getOrElse { err ->
                Log.w(TAG, "CS3 resolveSingleApi failed (${api.name}): ${err.message}", err)
                MovieStreamResult(
                    success = false,
                    server = plugin.name,
                    title = displayTitle,
                    streamUrl = "",
                    quality = "Auto",
                    error = err.message ?: err.javaClass.simpleName
                )
            }

            if (!perApiResult.error.isNullOrBlank()) {
                lastError = perApiResult.error
            }
            if (perApiResult.success && perApiResult.streams.isNotEmpty()) {
                collectedStreams.addAll(perApiResult.streams)
                collectedSubs.addAll(perApiResult.subtitles)
                break
            }
        }

        if (collectedStreams.isNotEmpty()) {
            val finalStreams = dedupStreams(collectedStreams)
            val best = finalStreams.first()
            return@withContext MovieStreamResult(
                success = true,
                server = plugin.name,
                title = displayTitle,
                streamUrl = best.streamUrl,
                downloadUrl = best.downloadUrl,
                quality = best.quality,
                format = best.format,
                streams = finalStreams,
                subtitles = collectedSubs.distinctBy { it.url },
                headers = best.headers
            )
        }

        MovieStreamResult(
            success = false,
            server = plugin.name,
            title = displayTitle,
            streamUrl = "",
            quality = "Auto",
            error = lastError?.takeIf { it.isNotBlank() }
                ?.let { "${plugin.name}: $it" }
                ?: "${plugin.name} (.cs3) found no matching streams for \"$displayTitle\"."
        )
    }

    private suspend fun trySearchVariants(api: MainAPI, q: String): Pair<List<SearchResponse>?, String?> {
        var err: String? = null
        val direct = runCatching { api.search(q) }
            .onFailure { t ->
                val root = generateSequence(t) { it.cause }.lastOrNull()
                err = root?.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                Log.w(TAG, "[${api.name}] search('$q') threw: $err", t)
            }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct to null

        val paged = runCatching { api.search(q, 1)?.items }
            .onFailure { t ->
                val root = generateSequence(t) { it.cause }.lastOrNull()
                if (err == null) err = root?.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                Log.w(TAG, "[${api.name}] search('$q', 1) threw: ${root?.message ?: t.message}", t)
            }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
        if (paged != null) return paged to null

        if (api.hasQuickSearch) {
            val quick = runCatching { api.quickSearch(q) }
                .onFailure { t ->
                    val root = generateSequence(t) { it.cause }.lastOrNull()
                    if (err == null) err = root?.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
            if (quick != null) return quick to null
        }
        return null to err
    }

    private suspend fun resolveSingleApi(
        api: MainAPI,
        pluginName: String,
        extraExtractors: List<ExtractorApi> = emptyList(),
        tmdbId: Int,
        type: String,
        season: Int,
        episode: Int,
        title: String?,
        year: String?,
        imdbId: String?,
        anilistId: Int?,
        malId: Int?,
        kitsuId: Int?,
        audio: String?,
        animeEpisode: Int? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult {
        val reqType = type.lowercase(Locale.US)
        val isSeriesRequest = reqType in listOf("tv", "series", "anime")
        val isMetaProvider = api is com.lagradost.cloudstream3.metaproviders.TmdbProvider ||
            api is com.lagradost.cloudstream3.metaproviders.TraktProvider ||
            api.providerType == ProviderType.MetaProvider

        val syncCandidates = buildList {
            imdbId?.takeIf { it.startsWith("tt", ignoreCase = true) }?.let { add(SyncIdName.Imdb to it) }
            if (tmdbId > 0) add(SyncIdName.Tmdb to tmdbId.toString())
            anilistId?.takeIf { it > 0 }?.let { add(SyncIdName.Anilist to it.toString()) }
            malId?.takeIf { it > 0 }?.let { add(SyncIdName.MyAnimeList to it.toString()) }
            kitsuId?.takeIf { it > 0 }?.let { add(SyncIdName.Kitsu to it.toString()) }
        }.filter { (syncName, _) ->
            api.supportedSyncNames.isEmpty() || syncName in api.supportedSyncNames
        }

        val candidateTargets = linkedSetOf<String>()
        var matchedAnimeSync = false
        if (syncCandidates.isNotEmpty()) {
            val syncHits = coroutineScope {
                syncCandidates.map { (syncName, syncVal) ->
                    async {
                        withTimeoutOrNull(6_000L) {
                            runCatching { api.getLoadUrl(syncName, syncVal) }.getOrNull()
                        }?.takeIf { it.isNotBlank() }?.let { syncName to it }
                    }
                }.awaitAll().filterNotNull()
            }
            val firstSync = syncHits.firstOrNull()
            if (firstSync != null) {
                candidateTargets += firstSync.second
                matchedAnimeSync = firstSync.first == SyncIdName.Anilist ||
                    firstSync.first == SyncIdName.MyAnimeList ||
                    firstSync.first == SyncIdName.Kitsu
                Log.d(TAG, "[${api.name}] Sync URL (${firstSync.first}): ${firstSync.second}")
            }
        }

        if (isMetaProvider && tmdbId > 0) {
            val mediaPath = if (isSeriesRequest) "tv" else "movie"
            candidateTargets += "https://www.themoviedb.org/$mediaPath/$tmdbId"
        }

        var lastSearchError: String? = null
        if (candidateTargets.isEmpty() && !title.isNullOrBlank()) {
            val queries = buildSearchQueries(title, year)
            for (q in queries) {
                val (results, qErr) = withTimeoutOrNull(api.searchTimeoutMs ?: 12_000L) {
                    trySearchVariants(api, q)
                } ?: (null to "search timeout")
                if (!qErr.isNullOrBlank()) lastSearchError = qErr
                if (!results.isNullOrEmpty()) {
                    val ranked = selectRankedSearchResponses(results, title, type, year)
                    for (cand in ranked.take(3)) {
                        if (cand.url.isNotBlank()) {
                            candidateTargets += cand.url
                            Log.d(TAG, "[${api.name}] Matched search '${cand.name}' -> ${cand.url}")
                        }
                    }
                    if (candidateTargets.isNotEmpty()) break
                }
            }
        }

        if (candidateTargets.isEmpty()) {
            return MovieStreamResult(
                success = false,
                server = pluginName,
                title = title.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                error = lastSearchError ?: "no matching title found in search"
            )
        }

        var lastAttemptError: String? = null
        for (targetLoadUrl in candidateTargets.take(3)) {
            val loadRes = loadCachedOrFetch(api, targetLoadUrl)
            val loaded = loadRes.getOrNull()
            val primaryDataUrls = pickEpisodeDataUrls(loaded, reqType, season, episode, audio)
                .ifEmpty {
                    if ((matchedAnimeSync || loaded is AnimeLoadResponse || reqType == "anime") && animeEpisode != null && animeEpisode > 0) {
                        pickEpisodeDataUrls(loaded, reqType, 1, animeEpisode, audio)
                    } else {
                        emptyList()
                    }
                }
            val dataUrls = if (primaryDataUrls.isNotEmpty()) {
                primaryDataUrls
            } else if (loaded != null && (isSeriesRequest || loaded is TvSeriesLoadResponse || loaded is AnimeLoadResponse)) {
                lastAttemptError = "Episode S${season}E${episode} not found in '${loaded.name}'"
                continue
            } else if (loaded == null) {
                lastAttemptError = loadRes.exceptionOrNull()?.message ?: "Failed loading entry page"
                continue
            } else {
                listOf(targetLoadUrl)
            }

            val res = streamAndExtractLinks(
                api = api,
                dataUrls = dataUrls,
                pluginName = pluginName,
                resolvedTitle = loaded?.name ?: title.orEmpty(),
                extraExtractors = extraExtractors,
                onPartialResult = onPartialResult
            )
            if (res.success && res.streams.isNotEmpty()) return res
            if (!res.error.isNullOrBlank()) lastAttemptError = res.error
        }

        return MovieStreamResult(
            success = false,
            server = pluginName,
            title = title.orEmpty(),
            streamUrl = "",
            quality = "Auto",
            error = lastAttemptError ?: "no playable streams resolved"
        )
    }

    /**
     * Streams `loadLinks` links progressively the exact CloudStream way:
     * invokes extractors concurrently as each `ExtractorLink` arrives in `callback`, and fires
     * `onPartialResult` immediately on the very first playable stream without blocking on slow mirrors
     * or HTTP Range probes.
     */
    internal suspend fun streamAndExtractLinks(
        api: MainAPI,
        dataUrls: List<String>,
        pluginName: String,
        resolvedTitle: String,
        extraExtractors: List<ExtractorApi> = emptyList(),
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult {
        val rawStreams = java.util.Collections.synchronizedList(mutableListOf<MovieStream>())
        val emittedSubs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())
        val partialLock = Mutex()
        var lastPartialCount = 0
        var lastPartialEmitMs = 0L
        var loadLinksError: String? = null

        suspend fun emitPartialIfReady(force: Boolean = false) {
            val cb = onPartialResult ?: return
            partialLock.withLock {
                val snapshotStreams = dedupStreams(rawStreams.toList())
                if (snapshotStreams.isEmpty()) return@withLock
                val now = System.currentTimeMillis()
                val isFirstEmission = lastPartialCount == 0
                val countGrown = snapshotStreams.size > lastPartialCount
                if (!isFirstEmission && !force && (!countGrown || now - lastPartialEmitMs < 250L)) {
                    return@withLock
                }
                lastPartialCount = snapshotStreams.size
                lastPartialEmitMs = now
                val convertedSubs = toMovieSubtitles(emittedSubs.toList(), pluginName)
                val top = snapshotStreams.first()
                cb(
                    MovieStreamResult(
                        success = true,
                        server = pluginName,
                        title = resolvedTitle,
                        streamUrl = top.streamUrl,
                        downloadUrl = top.downloadUrl,
                        quality = top.quality,
                        format = top.format,
                        streams = snapshotStreams,
                        subtitles = convertedSubs,
                        headers = top.headers
                    )
                )
            }
        }

        val budgetMs = api.loadLinksTimeoutMs ?: 26_000L
        withTimeoutOrNull(budgetMs) {
            supervisorScope {
                val extractJobs = java.util.Collections.synchronizedList(mutableListOf<Job>())

                val subCallback: (SubtitleFile) -> Unit = { sub ->
                    if (sub.url.startsWith("http", ignoreCase = true)) {
                        emittedSubs.add(sub)
                    }
                }

                val linkCallback: (ExtractorLink) -> Unit = { link ->
                    if (link.type != ExtractorLinkType.TORRENT &&
                        link.type != ExtractorLinkType.MAGNET &&
                        link.url.trim().startsWith("http", ignoreCase = true)
                    ) {
                        val normLink = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(link)
                        if (normLink != null) {
                            if (isDirectPlayableWithoutExtraction(normLink)) {
                                rawStreams.add(toMovieStream(normLink))
                                extractJobs.add(launch { emitPartialIfReady() })
                            } else {
                                extractJobs.add(
                                    launch {
                                        val resolved = extractEmbedOrHoster(normLink, extraExtractors, subCallback)
                                        if (resolved.isNotEmpty()) {
                                            rawStreams.addAll(resolved)
                                            emitPartialIfReady()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                for (dataUrl in dataUrls.distinct().take(4)) {
                    try {
                        api.loadLinks(dataUrl, false, subCallback, linkCallback)
                    } catch (t: Throwable) {
                        val root = generateSequence(t) { it.cause }.lastOrNull()
                        loadLinksError = root?.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                        Log.w(TAG, "[${api.name}] loadLinks threw: $loadLinksError", t)
                    }
                    if (rawStreams.size >= 8) break
                }

                val jobsSnapshot = extractJobs.toList()
                jobsSnapshot.forEach { job -> runCatching { job.join() } }
            }
        }

        val finalStreams = dedupStreams(rawStreams.toList())
        if (finalStreams.isEmpty()) {
            return MovieStreamResult(
                success = false,
                server = pluginName,
                title = resolvedTitle,
                streamUrl = "",
                quality = "Auto",
                error = loadLinksError ?: "no playable streams resolved"
            )
        }

        val convertedSubs = toMovieSubtitles(emittedSubs.toList(), pluginName)
        emitPartialIfReady(force = true)
        val first = finalStreams.first()
        return MovieStreamResult(
            success = true,
            server = pluginName,
            title = resolvedTitle,
            streamUrl = first.streamUrl,
            downloadUrl = first.downloadUrl,
            quality = first.quality,
            format = first.format,
            streams = finalStreams,
            subtitles = convertedSubs,
            headers = first.headers
        )
    }

    internal suspend fun streamAndExtractLinks(
        api: MainAPI,
        dataUrl: String,
        pluginName: String,
        resolvedTitle: String,
        extraExtractors: List<ExtractorApi> = emptyList(),
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = streamAndExtractLinks(
        api = api,
        dataUrls = listOf(dataUrl),
        pluginName = pluginName,
        resolvedTitle = resolvedTitle,
        extraExtractors = extraExtractors,
        onPartialResult = onPartialResult
    )

    private fun toMovieSubtitles(subs: List<SubtitleFile>, pluginName: String): List<MovieSubtitle> {
        return subs.distinctBy { it.url }.mapIndexed { idx, sub ->
            MovieSubtitle(
                id = "cs3_sub_$idx",
                label = sub.lang.ifBlank { "Subtitle ${idx + 1}" },
                language = SubtitleRepository.normalizeLanguage(sub.lang),
                url = sub.url,
                source = pluginName
            )
        }
    }

    private fun hasEmbedPathHint(cleanUrl: String): Boolean {
        return cleanUrl.endsWith(".html") || cleanUrl.endsWith(".htm") ||
            cleanUrl.endsWith(".php") || cleanUrl.contains("/embed") ||
            Regex("""/(?:e|v|watch|player)/""", RegexOption.IGNORE_CASE).containsMatchIn(cleanUrl)
    }

    private fun isDirectPlayableWithoutExtraction(link: ExtractorLink): Boolean {
        val u = link.url.trim()
        val lower = u.lowercase(Locale.US)
        val clean = lower.substringBefore("?")
        if (clean.endsWith(".zip") || clean.endsWith(".rar") || clean.endsWith(".7z") || clean.endsWith(".apk")) {
            return false
        }
        val knownHoster = CloudStreamLinkExtractor.canHandleUrl(lower) ||
            extractorApis.any { com.lagradost.cloudstream3.utils.apiMatchesUrl(it, u) }
        if (knownHoster) return false
        if (hasEmbedPathHint(clean)) return false
        return looksLikeDirectPlayableUrl(link)
    }

    private suspend fun extractEmbedOrHoster(
        cand: ExtractorLink,
        extraExtractors: List<ExtractorApi>,
        subCallback: (SubtitleFile) -> Unit
    ): List<MovieStream> {
        val cleanUrl = CloudStreamLinkExtractor.unwrapRedirectWrapperUrl(httpsify(cand.url.trim()))
        val headersRefer = cand.headers["Referer"] ?: cand.headers["referer"] ?: cand.referer
        val pluginEmitted = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())

        // 1. Try .cs3 plugin-bundled ExtractorAPIs & non-delegated CloudStream extractors first
        withTimeoutOrNull(10_000L) {
            val allApis = (extraExtractors + extractorApis).distinct()
            for (api in allApis) {
                if (api is com.lagradost.cloudstream3.extractors.ZenkaiDelegatedExtractor) continue
                if (com.lagradost.cloudstream3.utils.apiMatchesUrl(api, cleanUrl)) {
                    runCatching {
                        api.getSafeUrl(cleanUrl, headersRefer.ifBlank { null }, subCallback) { l ->
                            val norm = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(l)
                            if (norm != null && norm.url.startsWith("http", ignoreCase = true)) {
                                pluginEmitted += norm
                            }
                        }
                    }
                    if (pluginEmitted.isNotEmpty()) break
                }
            }
        }
        if (pluginEmitted.isNotEmpty()) {
            return pluginEmitted.map { toMovieStream(it) }
        }

        // 2. Fallback to Zenkai's native extractors (HubCloud, GDFlix, FileMoon, StreamWish, VOE, Vidmoly, etc.)
        val candHintTag = cand.name.trim()
            .takeIf { it.isNotBlank() && !it.equals(cand.source, ignoreCase = true) }
        val zenkaiExtracted = withTimeoutOrNull(12_000L) {
            CloudStreamLinkExtractor.extractAny(
                sourceName = cand.source.ifBlank { "CS3" },
                rawUrl = cleanUrl,
                referer = headersRefer
            )
        }.orEmpty().map { ext ->
            val hostTag = ext.label.substringAfter("(", "").substringBeforeLast(")", "").trim()
            val detailParts = buildList {
                add(ext.qualityLabel)
                ext.specTag.takeIf { it.isNotBlank() }?.let { add(it) }
                candHintTag?.takeIf { hint ->
                    !hint.equals(ext.qualityLabel, ignoreCase = true) &&
                        !ext.specTag.contains(hint, ignoreCase = true)
                }?.let { add(it.take(36)) }
                hostTag.takeIf { it.isNotBlank() && !candHintTag.orEmpty().contains(it, ignoreCase = true) }?.let { add(it) }
            }
            val safeExt = if (ext.format.equals("hls", true)) "mp4" else ext.format
            MovieStream(
                quality = detailParts.joinToString(" · "),
                resolutionNum = ext.resolutionNum,
                format = ext.format,
                size = ext.sizeBytes,
                sizeLabel = ext.sizeLabel,
                streamUrl = ext.url,
                downloadUrl = ext.url,
                downloadFileName = "${(candHintTag ?: ext.source).replace(Regex("[^a-zA-Z0-9._-]"), "_")}_${ext.resolutionNum}p.$safeExt",
                headers = ext.headers.filterKeys { !it.equals("range", ignoreCase = true) },
                isSeekable = ext.isSeekable
            )
        }
        if (zenkaiExtracted.isNotEmpty()) {
            return zenkaiExtracted
        }

        // 3. Keep explicit M3U8/DASH or extensionless VIDEO links that do not look like HTML/embed pages
        val lower = cleanUrl.lowercase(Locale.US)
        val cleanNoQ = lower.substringBefore("?")
        if (cleanNoQ.endsWith(".zip") || cleanNoQ.endsWith(".rar") || cleanNoQ.endsWith(".7z") || cleanNoQ.endsWith(".apk")) {
            return emptyList()
        }
        val knownHoster = CloudStreamLinkExtractor.canHandleUrl(lower)
        val isVideoHint = cand.type == ExtractorLinkType.M3U8 ||
            cand.type == ExtractorLinkType.DASH ||
            (cand.type == ExtractorLinkType.VIDEO && !knownHoster && !hasEmbedPathHint(cleanNoQ)) ||
            lower.contains(".m3u8") || lower.contains(".mp4") || lower.contains(".mkv")
        if (isVideoHint) {
            val normCand = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(cand) ?: return emptyList()
            return listOf(toMovieStream(normCand))
        }

        val sniffed = withTimeoutOrNull(10_000L) {
            com.lagradost.cloudstream3.network.WebViewResolver(
                interceptUrl = Regex("""(?i)\.(?:m3u8|mp4|mpd)(?:\?|#|$)"""),
                timeout = 10_000L
            ).resolveUsingWebView(cleanUrl, headersRefer.ifBlank { null }, cand.headers).first
        }
        return if (sniffed != null) {
            listOf(
                toMovieStream(
                    ExtractorLink(
                        source = cand.source,
                        name = cand.name,
                        url = sniffed.url.toString(),
                        referer = cand.referer,
                        quality = cand.quality,
                        type = if (sniffed.url.toString().contains(".m3u8", true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO,
                        headers = buildMap {
                            putAll(cand.headers)
                            sniffed.headers.forEach { (k, v) -> put(k, v) }
                        }
                    )
                )
            )
        } else {
            emptyList()
        }
    }

    private fun looksLikeDirectPlayableUrl(link: ExtractorLink): Boolean {
        if (link.type == ExtractorLinkType.M3U8 || link.type == ExtractorLinkType.DASH) return true
        val lower = link.url.trim().lowercase(Locale.US)
        val clean = lower.substringBefore("?")
        if (clean.endsWith(".m3u8") || clean.endsWith(".mpd") || clean.endsWith(".mp4") ||
            clean.endsWith(".mkv") || clean.endsWith(".webm")
        ) return true
        return link.type == ExtractorLinkType.VIDEO ||
            lower.contains(".m3u8") || lower.contains("googleusercontent.com") ||
            lower.contains("r2.dev") || lower.contains("r2.cloudflarestorage.com") ||
            lower.contains("/api/file/") || lower.contains("workers.dev/")
    }

    private fun toMovieStream(link: ExtractorLink): MovieStream {
        val url = link.url.trim()
        val clean = url.substringBefore("?").lowercase(Locale.US)
        val format = when {
            link.type == ExtractorLinkType.M3U8 || clean.endsWith(".m3u8") || url.contains(".m3u8", true) -> "hls"
            link.type == ExtractorLinkType.DASH || clean.endsWith(".mpd") -> "dash"
            clean.endsWith(".mkv") -> "mkv"
            clean.endsWith(".webm") -> "webm"
            else -> "mp4"
        }
        val qNum = resolveQualityNumber(link)
        val qLabel = when {
            qNum >= 2160 -> "4K 2160p"
            qNum >= 1440 -> "1440p"
            qNum >= 1080 -> "1080p"
            qNum >= 720 -> "720p"
            qNum >= 480 -> "480p"
            qNum >= 360 -> "360p"
            else -> "Auto"
        }
        val effHeaders = buildMap {
            link.headers.forEach { (k, v) ->
                if (!k.equals("range", ignoreCase = true)) put(k, v)
            }
            if (link.referer.isNotBlank() && keys.none { it.equals("referer", ignoreCase = true) }) {
                put("Referer", link.referer)
            }
            if (keys.none { it.equals("user-agent", ignoreCase = true) }) {
                put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/134.0.0.0 Safari/537.36")
            }
        }
        val tagPrefix = link.name.trim().takeIf { it.isNotBlank() && !it.equals(link.source, ignoreCase = true) }
        val displayQuality = if (tagPrefix != null && !tagPrefix.contains(qLabel, ignoreCase = true)) {
            "$qLabel · ${tagPrefix.take(28)}"
        } else {
            qLabel
        }
        return MovieStream(
            quality = displayQuality,
            resolutionNum = qNum,
            format = format,
            streamUrl = url,
            downloadUrl = url,
            headers = effHeaders,
            isSeekable = true
        )
    }

    private fun resolveQualityNumber(link: ExtractorLink): Int {
        if (link.quality > Qualities.Unknown.value) return link.quality
        val hay = "${link.name} ${link.url}".uppercase(Locale.US)
        return when {
            "2160" in hay || "4K" in hay || "UHD" in hay -> 2160
            "1440" in hay -> 1440
            "1080" in hay -> 1080
            "720" in hay -> 720
            "480" in hay -> 480
            "360" in hay -> 360
            else -> 0
        }
    }

    private fun dedupStreams(list: List<MovieStream>): List<MovieStream> {
        fun audioRichnessRank(s: MovieStream): Int {
            val hay = "${s.quality} ${s.downloadFileName.orEmpty()}".lowercase(Locale.US)
            var score = 0
            if (hay.contains("multi")) score += 40
            if (hay.contains("dual")) score += 25
            if (s.format.equals("mkv", ignoreCase = true)) score += 10
            if (hay.contains("atmos") || hay.contains("truehd") || hay.contains("5.1")) score += 5
            return score
        }
        return list
            .filter { it.streamUrl.startsWith("http", ignoreCase = true) }
            .distinctBy { it.streamUrl }
            .sortedWith(
                compareByDescending<MovieStream> { it.resolutionNum ?: 0 }
                    .thenByDescending { audioRichnessRank(it) }
                    .thenBy { it.quality.lowercase(Locale.US) }
                    .thenBy { it.streamUrl }
            )
    }

    private fun buildSearchQueries(title: String, year: String?): List<String> {
        val clean = title.trim()
        val bare = clean.replace(Regex("""[:\-–]+"""), " ").replace(Regex("""\s+"""), " ").trim()
        val mainOnly = clean.substringBefore(":").substringBefore(" - ").trim()
        val yearDigits = year?.filter { it.isDigit() }?.takeIf { it.length == 4 }
        return buildList {
            if (clean.isNotBlank()) add(clean)
            if (!yearDigits.isNullOrBlank() && clean.isNotBlank()) add("$clean $yearDigits")
            if (bare.isNotBlank() && !bare.equals(clean, ignoreCase = true)) add(bare)
            if (mainOnly.length >= 3 && !mainOnly.equals(clean, ignoreCase = true)) add(mainOnly)
        }.distinct()
    }

    suspend fun searchMatches(
        plugin: InstalledExtensionPlugin,
        query: String,
        type: String = "movie"
    ): List<ManualSearchMatch> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val bundle = ensureBundleLoaded(plugin) ?: return@withContext emptyList()
        val apis = bundle.mainApis.ifEmpty { return@withContext emptyList() }
        val matchingApis = filterMatchingApis(apis, type)

        val out = mutableListOf<ManualSearchMatch>()
        for (api in matchingApis) {
            val hits = withTimeoutOrNull(api.searchTimeoutMs ?: 12_000L) {
                trySearchVariants(api, cleanQuery).first
            }.orEmpty()
            for (item in hits) {
                val url = item.url.trim()
                if (url.isBlank() || out.any { it.url == url }) continue
                val itemYear = when (item) {
                    is com.lagradost.cloudstream3.MovieSearchResponse -> item.year
                    is com.lagradost.cloudstream3.TvSeriesSearchResponse -> item.year
                    is com.lagradost.cloudstream3.AnimeSearchResponse -> item.year
                    else -> null
                }
                val mappedType = when (item.type) {
                    TvType.Anime, TvType.AnimeMovie, TvType.OVA -> "anime"
                    TvType.TvSeries, TvType.AsianDrama, TvType.Cartoon -> "tv"
                    else -> "movie"
                }
                out += ManualSearchMatch(
                    title = item.name.trim().ifBlank { url },
                    url = url,
                    year = itemYear,
                    type = mappedType,
                    posterUrl = item.posterUrl.orEmpty()
                )
            }
            if (out.size >= 15) break
        }
        out
    }

    suspend fun resolveFromCandidateUrl(
        plugin: InstalledExtensionPlugin,
        candidateUrl: String,
        candidateTitle: String? = null,
        type: String = "movie",
        season: Int = 1,
        episode: Int = 1,
        audio: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = withContext(Dispatchers.IO) {
        val bundle = ensureBundleLoaded(plugin)
            ?: return@withContext MovieStreamResult(
                success = false,
                server = plugin.name,
                title = candidateTitle.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                error = lastLoadErrors[plugin.serverId]?.let { "${plugin.name} init failed: $it" }
                    ?: "${plugin.name} (.cs3) could not be initialized on this device."
            )
        val reqType = type.lowercase(Locale.US)
        val matchingApis = filterMatchingApis(bundle.mainApis, type)

        var lastError: String? = null
        for (api in matchingApis) {
            val loadRes = loadCachedOrFetch(api, candidateUrl)
            val loaded = loadRes.getOrNull()
            if (loadRes.isFailure) {
                lastError = loadRes.exceptionOrNull()?.message
            }
            val isSeriesRequest = reqType in listOf("tv", "series", "anime")
            val dataUrl = pickEpisodeDataUrl(loaded, reqType, season, episode, audio)
                ?: if (isSeriesRequest && (loaded is TvSeriesLoadResponse || loaded is AnimeLoadResponse)) {
                    lastError = "Episode S${season}E${episode} not found in '${loaded.name}'"
                    null
                } else {
                    candidateUrl
                }
            if (dataUrl.isNullOrBlank()) continue
            val res = streamAndExtractLinks(
                api = api,
                dataUrl = dataUrl,
                pluginName = plugin.name,
                resolvedTitle = loaded?.name ?: candidateTitle.orEmpty(),
                extraExtractors = bundle.extractorApis,
                onPartialResult = onPartialResult
            )
            if (res.success && res.streams.isNotEmpty()) {
                return@withContext res
            } else if (!res.error.isNullOrBlank()) {
                lastError = res.error
            }
        }
        MovieStreamResult(
            success = false,
            server = plugin.name,
            title = candidateTitle.orEmpty(),
            streamUrl = "",
            quality = "Auto",
            error = lastError?.let { "${plugin.name}: $it" }
                ?: "${plugin.name} found no playable links for \"$candidateTitle\"."
        )
    }

    private val STOP_WORDS = setOf(
        "the", "a", "an", "of", "in", "on", "at", "to", "for", "and", "or", "by", "is", "it",
        "part", "vol", "volume", "season", "movie", "film", "series", "episode", "full",
        "hd", "4k", "1080p", "720p", "480p", "hindi", "english", "dubbed", "subbed", "dual", "audio"
    )

    private val SPINOFF_WORDS = setOf(
        "making", "behind", "trailer", "teaser", "recap", "review", "explained",
        "parody", "spoof", "aftershow", "documentary", "bonus", "featurette"
    )

    internal fun selectBestSearchResponse(
        results: List<SearchResponse>,
        targetTitle: String,
        targetType: String,
        targetYear: String?
    ): SearchResponse? = selectRankedSearchResponses(results, targetTitle, targetType, targetYear).firstOrNull()

    internal fun selectRankedSearchResponses(
        results: List<SearchResponse>,
        targetTitle: String,
        targetType: String,
        targetYear: String?
    ): List<SearchResponse> {
        if (results.isEmpty()) return emptyList()
        val wantNorm = normalizeTitle(targetTitle)
        if (wantNorm.isBlank()) return results
        val wantTokens = wantNorm.split(" ").filter { it.length > 1 }
        val wantMeaningful = wantTokens.filter { it !in STOP_WORDS }.ifEmpty { wantTokens }.toSet()
        val wantCorePhrase = wantMeaningful.joinToString(" ")
        val yearInt = targetYear?.filter { it.isDigit() }?.take(4)?.toIntOrNull()

        return results.mapNotNull { item ->
            val rawName = item.name.trim()
            val cleanedHeadline = CloudStreamLinkExtractor.extractCoreTitleHeadline(rawName)
            val gotNorm = normalizeTitle(cleanedHeadline).ifBlank { normalizeTitle(rawName) }
            val gotFullNorm = normalizeTitle(rawName)
            if (gotNorm.isBlank()) return@mapNotNull null
            val gotTokens = gotNorm.split(" ").filter { it.length > 1 }
            val gotMeaningful = gotTokens.filter { it !in STOP_WORDS }.ifEmpty { gotTokens }.toSet()
            val gotCorePhrase = gotMeaningful.joinToString(" ")

            val wantHasSpinoff = wantTokens.any { it in SPINOFF_WORDS }
            val gotHasSpinoff = gotFullNorm.split(" ").any { it in SPINOFF_WORDS }
            if (!wantHasSpinoff && gotHasSpinoff) return@mapNotNull null

            val exact = gotNorm == wantNorm || (wantCorePhrase.isNotBlank() && gotCorePhrase == wantCorePhrase)
            val overlapCount = if (wantMeaningful.isNotEmpty() && gotMeaningful.isNotEmpty()) {
                wantMeaningful.intersect(gotMeaningful).size
            } else 0
            val wantCoverage = if (wantMeaningful.isNotEmpty()) overlapCount.toDouble() / wantMeaningful.size else 0.0
            val gotCoverage = if (gotMeaningful.isNotEmpty()) overlapCount.toDouble() / gotMeaningful.size else 0.0
            val boundaryPhrase = if (wantMeaningful.size >= 2) wantCorePhrase else wantNorm
            val boundaryContains = if (boundaryPhrase.length >= 5) {
                val boundaryRegex = Regex("""(?i)\b${Regex.escape(boundaryPhrase)}\b""")
                if (wantMeaningful.size >= 2) {
                    boundaryRegex.containsMatchIn(gotNorm) || boundaryRegex.containsMatchIn(gotFullNorm)
                } else {
                    gotNorm == wantNorm || gotNorm.startsWith("$wantNorm ")
                }
            } else false

            val matchesCore = when {
                exact -> true
                wantMeaningful.size == 1 -> overlapCount == 1 && (gotCoverage >= 0.5 || boundaryContains)
                wantMeaningful.size <= 2 -> overlapCount == wantMeaningful.size && (gotCoverage >= 0.5 || boundaryContains)
                else -> (wantCoverage >= 0.72 && gotCoverage >= 0.42) || boundaryContains
            }
            if (!matchesCore) return@mapNotNull null

            var score = when {
                gotNorm == wantNorm -> 120.0
                exact -> 105.0
                boundaryContains -> 85.0 + gotCoverage * 15.0
                else -> 60.0 + wantCoverage * 25.0 + gotCoverage * 15.0
            }

            val itemType = item.type
            if (targetType == "movie" && (itemType == TvType.Movie || itemType == TvType.AnimeMovie)) score += 20.0
            if ((targetType == "tv" || targetType == "series") && (itemType == TvType.TvSeries || itemType == TvType.AsianDrama || itemType == TvType.Cartoon)) score += 20.0
            if (targetType == "anime" && (itemType == TvType.Anime || itemType == TvType.AnimeMovie || itemType == TvType.OVA)) score += 20.0

            val itemYear = when (item) {
                is com.lagradost.cloudstream3.MovieSearchResponse -> item.year
                is com.lagradost.cloudstream3.TvSeriesSearchResponse -> item.year
                is com.lagradost.cloudstream3.AnimeSearchResponse -> item.year
                else -> null
            } ?: Regex("""\b(19\d{2}|20\d{2})\b""").find(rawName)?.value?.toIntOrNull()

            if (yearInt != null && itemYear != null) {
                val diff = kotlin.math.abs(itemYear - yearInt)
                when {
                    diff == 0 -> score += 20.0
                    diff <= 2 -> score += 10.0
                    targetType == "movie" && diff > 10 && !exact -> return@mapNotNull null
                    diff > 5 -> score -= 35.0
                    diff > 2 -> score -= 20.0
                }
            }
            item to score
        }.filter { it.second >= 60.0 }.sortedByDescending { it.second }.map { it.first }
    }

    private fun pickEpisodeDataUrls(
        loaded: LoadResponse?,
        type: String,
        season: Int,
        episode: Int,
        audio: String?
    ): List<String> {
        return when (loaded) {
            is MovieLoadResponse -> listOfNotNull(loaded.dataUrl.takeIf { it.isNotBlank() } ?: loaded.url.takeIf { it.isNotBlank() })
            is TorrentLoadResponse -> listOfNotNull(loaded.dataUrl.takeIf { it.isNotBlank() } ?: loaded.url.takeIf { it.isNotBlank() })
            is LiveStreamLoadResponse -> listOfNotNull(loaded.dataUrl.takeIf { it.isNotBlank() } ?: loaded.url.takeIf { it.isNotBlank() })
            is TvSeriesLoadResponse -> pickMatchingEpisodes(loaded.episodes, season, episode).mapNotNull { it.data.takeIf { d -> d.isNotBlank() } }.distinct()
            is AnimeLoadResponse -> {
                val preferDub = audio.equals("dub", ignoreCase = true)
                val primaryList = if (preferDub) {
                    loaded.episodes[DubStatus.Dubbed].orEmpty().ifEmpty { loaded.episodes[DubStatus.Subbed].orEmpty() }
                } else {
                    loaded.episodes[DubStatus.Subbed].orEmpty().ifEmpty { loaded.episodes[DubStatus.Dubbed].orEmpty() }
                }.ifEmpty { loaded.episodes.values.flatten() }
                pickMatchingEpisodes(primaryList, season, episode).mapNotNull { it.data.takeIf { d -> d.isNotBlank() } }.distinct()
            }
            else -> emptyList()
        }
    }

    private fun pickEpisodeDataUrl(
        loaded: LoadResponse?,
        type: String,
        season: Int,
        episode: Int,
        audio: String?
    ): String? = pickEpisodeDataUrls(loaded, type, season, episode, audio).firstOrNull()

    private fun inferEpisodeSeasonNumbers(ep: Episode): Pair<Int?, Int?> {
        if (ep.episode != null) return ep.season to ep.episode
        val text = listOfNotNull(ep.name, ep.description).joinToString(" ")
        val seMatch = Regex("""(?i)\bS0*(\d+)\s*[-xE.:]*\s*E0*(\d+)\b""").find(text)
        if (seMatch != null) {
            return (seMatch.groupValues[1].toIntOrNull() ?: ep.season) to seMatch.groupValues[2].toIntOrNull()
        }
        val epMatch = Regex("""(?i)\b(?:Episode|Ep|E)\s*[-:.#]*0*(\d+)\b""").find(text)
        return ep.season to epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    internal fun pickMatchingEpisodes(episodes: List<Episode>, season: Int, episode: Int): List<Episode> {
        if (episodes.isEmpty()) return emptyList()
        val withNums = episodes.map { ep -> ep to inferEpisodeSeasonNumbers(ep) }
        val exact = withNums.filter { (ep, se) -> (se.first ?: 1) == season && se.second == episode }.map { it.first }
        if (exact.isNotEmpty()) return exact
        val untaggedSeason = withNums.filter { (ep, se) -> (se.first == null || se.first == 0) && se.second == episode }.map { it.first }
        if (untaggedSeason.isNotEmpty()) return untaggedSeason
        if (season == 1 && withNums.all { (_, se) -> se.second == null && (se.first == null || se.first == 1) }) {
            return listOfNotNull(episodes.getOrNull(episode - 1))
        }
        return emptyList()
    }

    internal fun pickBestEpisode(episodes: List<Episode>, season: Int, episode: Int): Episode? =
        pickMatchingEpisodes(episodes, season, episode).firstOrNull()

    private fun normalizeTitle(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("""\(\d{4}\)"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
