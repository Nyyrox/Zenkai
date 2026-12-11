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
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.ProviderType
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TorrentLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.fixUrlNull
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.PluginRegistrationBridge
import com.lagradost.cloudstream3.plugins.PluginWrapper
import com.lagradost.cloudstream3.plugins.SitePlugin
import com.lagradost.cloudstream3.syncproviders.SyncIdName
import com.lagradost.cloudstream3.utils.DrmExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.extractorApis
import com.lagradost.cloudstream3.utils.httpsify
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.toJavaUuid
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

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
        val posterUrl: String = "",
        val qualityTag: String = "",
        val episodeSummary: String = "",
        val scoreText: String? = null,
        val isHorizontal: Boolean = false,
        val categoryTags: List<String> = emptyList()
    )

    data class Cs3FilterOption(
        val id: String,
        val name: String,
        val data: String,
        val horizontalImages: Boolean = false
    )

    data class Cs3CatalogSection(
        val name: String,
        val isHorizontal: Boolean = false,
        val items: List<ManualSearchMatch> = emptyList()
    )

    data class Cs3LoadedEpisode(
        val season: Int,
        val episode: Int,
        val name: String,
        val overview: String,
        val posterUrl: String?,
        val runtime: Int?,
        val dataUrl: String,
        val dubStatus: String = "None"
    )

    data class Cs3LoadedDetail(
        val serverId: String,
        val pluginName: String,
        val title: String,
        val url: String,
        val type: String,
        val posterUrl: String,
        val backdropUrl: String,
        val year: Int? = null,
        val plot: String = "",
        val rating: Double? = null,
        val runtimeMinutes: Int? = null,
        val statusText: String? = null,
        val tags: List<String> = emptyList(),
        val dubStatuses: List<String> = emptyList(),
        val episodes: List<Cs3LoadedEpisode> = emptyList(),
        val recommendations: List<ManualSearchMatch> = emptyList(),
        val directMovieDataUrl: String? = null,
        val tmdbIdHint: Int? = null,
        val imdbIdHint: String? = null,
        val mainApiClassName: String? = null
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
    private val webViewSemaphore = Semaphore(2)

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
                "movie", "movies", "film" -> out += "movie"
                "documentary" -> {
                    out += "movie"
                    out += "documentary"
                }
                "tvseries", "tv", "series", "show", "tvshow" -> out += "series"
                "asiandrama" -> {
                    out += "series"
                    out += "asiandrama"
                }
                "cartoon" -> {
                    out += "series"
                    out += "cartoon"
                }
                "anime", "ova", "donghua" -> out += "anime"
                "animemovie", "animemovies" -> {
                    out += "anime"
                    out += "movie"
                    out += "animemovie"
                }
                "live", "livetv", "iptv", "channel" -> out += "live"
                "torrent", "torrents" -> out += "torrent"
                "manga", "manhwa", "manhua" -> out += "manga"
                "novel", "novels", "lightnovel" -> out += "novel"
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
        val rawRefsMatch = Regex(
            """^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/refs/(?:heads|tags)/([^/]+)/(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (rawRefsMatch != null) {
            val (owner, repo, branch, path) = rawRefsMatch.destructured
            out += "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
            out += "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        } else {
            val rawMatch = Regex(
                """^https?://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""",
                RegexOption.IGNORE_CASE
            ).find(trimmed)
            if (rawMatch != null) {
                val (owner, repo, branch, path) = rawMatch.destructured
                out += "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
            }
        }
        val ghRawMatch = Regex(
            """^https?://github\.com/([^/]+)/([^/]+)/(?:raw|blob)/([^/]+)/(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (ghRawMatch != null) {
            val (owner, repo, branch, path) = ghRawMatch.destructured
            out += "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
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
            if (!serverId.startsWith("dl_")) {
                preparePlayableDexFile(context, serverId, dest)
            }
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
            val existingNeedsRefresh = dexFile.exists() && runCatching {
                val existing = dexFile.readBytes()
                val patched = patchIncompatibleDexMethodsIfNeeded(existing)
                patched !== existing || !verifyDexHeaderQuick(existing)
            }.getOrDefault(true)
            if (!dexFile.exists() || dexFile.length() == 0L || (expectedSize > 0 && dexFile.length() != expectedSize) || dexFile.lastModified() < cs3File.lastModified() || existingNeedsRefresh) {
                if (dexFile.exists()) {
                    dexFile.setWritable(true, true)
                    dexFile.delete()
                }
                val rawBytes = zip.getInputStream(classesDex).use { it.readBytes() }
                val patchedBytes = patchIncompatibleDexMethodsIfNeeded(rawBytes)
                dexFile.writeBytes(patchedBytes)
            }
            dexFile.setReadable(true, true)
            dexFile.setReadOnly()
            return dexFile
        }
    }

    private fun verifyDexHeaderQuick(bytes: ByteArray): Boolean {
        if (bytes.size < 0x70) return false
        val expectedAdler = (bytes[8].toInt() and 0xFF) or
            ((bytes[9].toInt() and 0xFF) shl 8) or
            ((bytes[10].toInt() and 0xFF) shl 16) or
            ((bytes[11].toInt() and 0xFF) shl 24)
        val adler = java.util.zip.Adler32()
        adler.update(bytes, 12, bytes.size - 12)
        return adler.value.toInt() == expectedAdler
    }

    /**
     * Some newer CloudStream `.cs3` builds (e.g. Phisher98 `FourKHDHub v48+`) emit calls to
     * `kotlinx.coroutines.BuildersKt.runBlockingK(CoroutineContext, Function2)`, which is not
     * present in standard `kotlinx-coroutines-android`. We rewrite the exact 31-byte descriptor
     * `Lkotlinx/coroutines/BuildersKt;` in-place to `Lkotlinx/coroutines/BuildersK2;` (preserving
     * `string_data` layout and `string_ids` sort order) and recompute DEX SHA-1 and Adler32.
     */
    private fun patchIncompatibleDexMethodsIfNeeded(bytes: ByteArray): ByteArray {
        if (bytes.size < 0x70) return bytes
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() || bytes[2] != 'x'.code.toByte()) {
            return bytes
        }
        fun readIntLe(buf: ByteArray, off: Int): Int {
            return (buf[off].toInt() and 0xFF) or
                ((buf[off + 1].toInt() and 0xFF) shl 8) or
                ((buf[off + 2].toInt() and 0xFF) shl 16) or
                ((buf[off + 3].toInt() and 0xFF) shl 24)
        }
        fun writeIntLe(buf: ByteArray, off: Int, v: Int) {
            buf[off] = (v and 0xFF).toByte()
            buf[off + 1] = ((v ushr 8) and 0xFF).toByte()
            buf[off + 2] = ((v ushr 16) and 0xFF).toByte()
            buf[off + 3] = ((v ushr 24) and 0xFF).toByte()
        }
        fun readDexString(buf: ByteArray, stringIdsOff: Int, idx: Int): Triple<Int, Int, String>? {
            val strDataOff = readIntLe(buf, stringIdsOff + idx * 4)
            if (strDataOff < 0 || strDataOff >= buf.size - 2) return null
            var pos = strDataOff
            var shift = 0
            while (pos < buf.size) {
                val b = buf[pos++].toInt() and 0xFF
                if ((b and 0x80) == 0) break
                shift += 7
            }
            var end = pos
            while (end < buf.size && buf[end] != 0.toByte()) end++
            if (end >= buf.size) return null
            return Triple(strDataOff, pos, String(buf, pos, end - pos, Charsets.UTF_8))
        }

        val strIdsSize = readIntLe(bytes, 0x38)
        val strIdsOff = readIntLe(bytes, 0x3C)
        if (strIdsSize <= 0 || strIdsOff < 0x70 || strIdsOff + strIdsSize * 4 > bytes.size) return bytes

        var hasRunBlockingK = false
        var buildersKtIdx = -1
        var buildersKtTextOff = -1
        for (i in 0 until strIdsSize) {
            val (_, textOff, s) = readDexString(bytes, strIdsOff, i) ?: continue
            if (s == "runBlockingK") hasRunBlockingK = true
            if (s == "Lkotlinx/coroutines/BuildersKt;") {
                buildersKtIdx = i
                buildersKtTextOff = textOff
            }
        }
        if (!hasRunBlockingK || buildersKtIdx < 0 || buildersKtTextOff < 0) return bytes

        val replacement = "Lkotlinx/coroutines/BuildersK2;"
        val prevStr = if (buildersKtIdx > 0) readDexString(bytes, strIdsOff, buildersKtIdx - 1)?.third else null
        val nextStr = if (buildersKtIdx + 1 < strIdsSize) readDexString(bytes, strIdsOff, buildersKtIdx + 1)?.third else null
        if ((prevStr != null && prevStr >= replacement) || (nextStr != null && replacement >= nextStr)) {
            return bytes
        }

        val out = bytes.copyOf()
        val repBytes = replacement.toByteArray(Charsets.UTF_8)
        System.arraycopy(repBytes, 0, out, buildersKtTextOff, repBytes.size)

        val sha1 = java.security.MessageDigest.getInstance("SHA-1")
        sha1.update(out, 32, out.size - 32)
        val digest = sha1.digest()
        System.arraycopy(digest, 0, out, 12, 20)

        val adler = java.util.zip.Adler32()
        adler.update(out, 12, out.size - 12)
        writeIntLe(out, 8, adler.value.toInt())
        Log.i(TAG, "Patched BuildersKt -> BuildersK2 for runBlockingK compat in ${out.size}B CS3 DEX")
        return out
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
                // Stale ODEX/OAT cache can cause VerifyError / NoClassDefFoundError; wipe and retry once
                Log.w(TAG, "loadClass($entryClass) failed, clearing ODEX/OAT cache and retrying: ${e.message}")
                odexDir(appCtx).listFiles()?.forEach { it.deleteRecursively() }
                File(cs3StorageDir(appCtx), "oat").deleteRecursively()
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

    /** Removes all cached .cs3, .dex, .jar, and compiled odex/oat files for a plugin so reinstalls start clean. */
    @Synchronized
    fun purgePluginFiles(context: Context?, serverId: String) {
        unloadPlugin(serverId)
        val appCtx = context?.applicationContext ?: com.lagradost.cloudstream3.CloudStreamApp.appContext ?: return
        val dir = cs3StorageDir(appCtx)
        val safeName = serverId.lowercase(Locale.US).replace(Regex("""[^a-z0-9_-]+"""), "_")
        listOf(
            File(dir, "$safeName.cs3"),
            File(dir, "$safeName.cs3.bak"),
            File(dir, "$safeName.dex"),
            File(dir, "$safeName.jar")
        ).forEach { f ->
            runCatching {
                if (f.exists()) {
                    f.setWritable(true, true)
                    f.delete()
                }
            }
        }
        runCatching {
            odexDir(appCtx).listFiles()?.forEach { f ->
                if (f.name.startsWith(safeName, ignoreCase = true)) {
                    f.setWritable(true, true)
                    f.deleteRecursively()
                }
            }
        }
        runCatching {
            File(dir, "oat").walkTopDown().forEach { f ->
                if (f.isFile && f.name.startsWith(safeName, ignoreCase = true)) {
                    f.setWritable(true, true)
                    f.delete()
                }
            }
        }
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
        val reqType = type.trim().lowercase(Locale.US)
        if (reqType.isBlank() || reqType == "all" || reqType == "multi") return apis
        val filtered = apis.filter { api ->
            when (reqType) {
                "anime" -> api.supportedTypes.any {
                    it == TvType.Anime || it == TvType.AnimeMovie || it == TvType.OVA || it == TvType.TvSeries
                }
                "tv", "series" -> api.supportedTypes.any {
                    it == TvType.TvSeries || it == TvType.AsianDrama || it == TvType.Cartoon || it == TvType.Anime || it == TvType.Documentary
                }
                "live", "livetv", "iptv", "channel" -> api.supportedTypes.any {
                    it == TvType.Live || it == TvType.Movie || it == TvType.Others
                }
                "torrent" -> api.supportedTypes.any {
                    it == TvType.Torrent || it == TvType.Movie || it == TvType.TvSeries
                }
                else -> api.supportedTypes.any {
                    it == TvType.Movie || it == TvType.AnimeMovie || it == TvType.Documentary || it == TvType.Others || it == TvType.Live || it == TvType.Torrent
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
            val timeoutMs = api.loadTimeoutMs ?: 24_000L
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
        var collectedIsLive = type.equals("live", ignoreCase = true)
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
                if (perApiResult.isLive) collectedIsLive = true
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
                headers = best.headers,
                isLive = collectedIsLive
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

    private suspend fun syncApiMainUrlIfNeeded(api: MainAPI, ownerServerId: String? = null) {
        val candidateKeys = listOfNotNull(
            ownerServerId?.lowercase(Locale.US)?.trim(),
            api.name.lowercase(Locale.US).trim(),
            Regex("""[^a-z0-9]""").replace(api.name.lowercase(Locale.US), "")
        ).filter { it.length >= 3 }.distinct()
        var synced: String? = null
        for (k in candidateKeys) {
            val fromMgr = ZenkaiPluginManager.getEffectiveBaseUrl(k)?.takeIf { it.startsWith("http", ignoreCase = true) }
            if (!fromMgr.isNullOrBlank()) {
                synced = fromMgr.trimEnd('/')
                break
            }
        }
        if (synced.isNullOrBlank()) {
            for (k in candidateKeys) {
                val fromUrls = CloudStreamLinkExtractor.getDynamicBaseUrl(k, "").takeIf { it.startsWith("http", ignoreCase = true) }
                if (!fromUrls.isNullOrBlank()) {
                    synced = fromUrls.trimEnd('/')
                    break
                }
            }
        }
        if (!synced.isNullOrBlank() && !api.mainUrl.trimEnd('/').equals(synced, ignoreCase = true)) {
            Log.d(TAG, "[${api.name}] Syncing stale mainUrl ${api.mainUrl} -> $synced")
            api.mainUrl = synced
        }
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
        syncApiMainUrlIfNeeded(api)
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
                val (results, qErr) = withTimeoutOrNull(api.searchTimeoutMs ?: 18_000L) {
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
        for (targetLoadUrl in candidateTargets.take(2)) {
            Log.i(TAG, "[${api.name}] Loading target: $targetLoadUrl")
            val loadRes = loadCachedOrFetch(api, targetLoadUrl)
            val loaded = loadRes.getOrNull()
            Log.i(TAG, "[${api.name}] load() -> ${loaded?.name ?: loadRes.exceptionOrNull()?.message}")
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

            val effLive = reqType == "live" || loaded is LiveStreamLoadResponse || loaded?.type == TvType.Live
            val res = streamAndExtractLinks(
                api = api,
                dataUrls = dataUrls,
                pluginName = pluginName,
                resolvedTitle = loaded?.name ?: title.orEmpty(),
                extraExtractors = extraExtractors,
                isLive = effLive,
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
        isLive: Boolean = false,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult {
        val rawStreams = java.util.Collections.synchronizedList(mutableListOf<MovieStream>())
        val emittedSubs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())
        val externalTorrentLinks = java.util.Collections.synchronizedList(mutableListOf<String>())
        val partialLock = Mutex()
        var lastPartialCount = 0
        var lastPartialEmitMs = 0L
        var loadLinksError: String? = null

        dataUrls.forEach { dUrl ->
            val trimmed = dUrl.trim()
            if (trimmed.startsWith("magnet:", ignoreCase = true) ||
                trimmed.substringBefore("?").endsWith(".torrent", ignoreCase = true)
            ) {
                externalTorrentLinks.add(trimmed)
            }
        }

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
                        headers = top.headers,
                        isLive = isLive
                    )
                )
            }
        }

        val budgetMs = (api.loadLinksTimeoutMs ?: 28_000L).coerceAtMost(30_000L)
        Log.i(TAG, "[${api.name}] streamAndExtractLinks(${dataUrls.size} urls, budget=${budgetMs}ms)")
        val observedPageReferers = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
        withTimeoutOrNull(budgetMs) {
            supervisorScope {
                val extractJobs = java.util.Collections.synchronizedList(mutableListOf<Job>())

                val subCallback: (SubtitleFile) -> Unit = { sub ->
                    if (sub.url.startsWith("http", ignoreCase = true)) {
                        emittedSubs.add(sub)
                    }
                }

                val linkCallback: (ExtractorLink) -> Unit = { link ->
                    val rawRef = link.referer.trim()
                    if (rawRef.startsWith("http://", ignoreCase = true) || rawRef.startsWith("https://", ignoreCase = true)) {
                        runCatching {
                            val u = java.net.URI(rawRef)
                            if (!u.path.isNullOrBlank() && u.path != "/" || !u.query.isNullOrBlank()) {
                                observedPageReferers.add(rawRef)
                            }
                        }
                    }
                    val rawLinkUrl = link.url.trim()
                    if (link.type == ExtractorLinkType.TORRENT ||
                        link.type == ExtractorLinkType.MAGNET ||
                        rawLinkUrl.startsWith("magnet:", ignoreCase = true) ||
                        rawLinkUrl.substringBefore("?").endsWith(".torrent", ignoreCase = true)
                    ) {
                        if (rawLinkUrl.isNotBlank()) externalTorrentLinks.add(rawLinkUrl)
                    } else if (com.lagradost.cloudstream3.utils.isPlayableRemoteStreamUrl(rawLinkUrl)) {
                        val normLink = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(link)
                        if (normLink != null) {
                            if (isDirectPlayableWithoutExtraction(normLink)) {
                                extractJobs.add(
                                    launch {
                                        val cleanPath = normLink.url.substringBefore("?").lowercase(Locale.US)
                                        val hasExplicitExt = cleanPath.endsWith(".mp4") ||
                                            cleanPath.endsWith(".mkv") ||
                                            cleanPath.endsWith(".webm") ||
                                            cleanPath.endsWith(".m3u8") ||
                                            cleanPath.endsWith(".mpd")
                                        val isImmediate = isLive ||
                                            normLink is DrmExtractorLink ||
                                            !normLink.url.startsWith("http", ignoreCase = true) ||
                                            hasExplicitExt
                                        if (isImmediate) {
                                            rawStreams.add(toMovieStream(normLink, api, isLive))
                                            emitPartialIfReady()
                                        } else {
                                            val probeRes = probeDirectStream(
                                                normLink.url,
                                                normLink.referer,
                                                normLink.headers
                                            )
                                            if (!probeRes.definiteDeadOrHtml) {
                                                val upgradedType = when (probeRes.format) {
                                                    "hls" -> ExtractorLinkType.M3U8
                                                    "dash" -> ExtractorLinkType.DASH
                                                    else -> normLink.type
                                                }
                                                val verifiedLink = if (upgradedType == normLink.type) {
                                                    normLink
                                                } else {
                                                    ExtractorLink(
                                                        source = normLink.source,
                                                        name = normLink.name,
                                                        url = normLink.url,
                                                        referer = normLink.referer,
                                                        quality = normLink.quality,
                                                        headers = normLink.headers,
                                                        extractorData = normLink.extractorData,
                                                        type = upgradedType,
                                                        audioTracks = normLink.audioTracks
                                                    )
                                                }
                                                rawStreams.add(toMovieStream(verifiedLink, api, isLive))
                                                emitPartialIfReady()
                                            }
                                        }
                                    }
                                )
                            } else {
                                extractJobs.add(
                                    launch {
                                        val resolved = extractEmbedOrHoster(
                                            cand = normLink,
                                            extraExtractors = extraExtractors,
                                            subCallback = subCallback,
                                            api = api,
                                            isLive = isLive,
                                            skipSlowWebViewIfReady = { rawStreams.size >= 4 }
                                        )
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
                    if (rawStreams.size >= 6) break
                }

                val jobsSnapshot = extractJobs.toList()
                if (rawStreams.isNotEmpty()) {
                    withTimeoutOrNull(10_000L) {
                        jobsSnapshot.forEach { job -> runCatching { job.join() } }
                    }
                } else {
                    jobsSnapshot.forEach { job -> runCatching { job.join() } }
                }

                if (rawStreams.isEmpty() && !isLive) {
                    val pageUrls = LinkedHashSet<String>()
                    fun considerPageUrl(candidate: String?) {
                        val trimmed = candidate?.trim().orEmpty()
                        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                            return
                        }
                        runCatching {
                            val u = java.net.URI(trimmed)
                            if (!u.path.isNullOrBlank() && u.path != "/" || !u.query.isNullOrBlank()) {
                                pageUrls.add(trimmed)
                            }
                        }
                    }
                    for (dUrl in dataUrls) {
                        val t = dUrl.trim()
                        if (t.startsWith("{")) {
                            runCatching {
                                val obj = org.json.JSONObject(t)
                                considerPageUrl(obj.optString("url"))
                            }
                        } else {
                            considerPageUrl(t)
                        }
                    }
                    for (refUrl in observedPageReferers) {
                        considerPageUrl(refUrl)
                    }
                    if (pageUrls.isNotEmpty()) {
                        val fallbackLinks = pageUrls.take(3).map { pageUrl ->
                            async {
                                CloudStreamLinkExtractor.extractDirectStreamsFromPageHtml(
                                    pageUrl = pageUrl,
                                    sourceName = api.name,
                                    referer = pageUrl
                                )
                            }
                        }.awaitAll().flatten()

                        for (ext in fallbackLinks) {
                            val extLink = ExtractorLink(
                                source = ext.source,
                                name = ext.label,
                                url = ext.url,
                                referer = ext.headers["Referer"].orEmpty(),
                                quality = ext.resolutionNum,
                                headers = ext.headers,
                                type = if (ext.format == "hls") ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                            )
                            val norm = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(extLink) ?: extLink
                            rawStreams.add(toMovieStream(norm, api, isLive))
                        }
                    }
                }
            }
        }

        val finalStreams = dedupStreams(rawStreams.toList())
        if (finalStreams.isEmpty()) {
            val torrentUris = externalTorrentLinks.distinct()
            if (torrentUris.isNotEmpty()) {
                return MovieStreamResult(
                    success = false,
                    server = pluginName,
                    title = resolvedTitle,
                    streamUrl = "",
                    quality = "Torrent",
                    format = "torrent",
                    externalTorrentUris = torrentUris,
                    isLive = isLive,
                    error = "$pluginName found ${torrentUris.size} magnet/torrent link(s). Open in an external torrent player/client (e.g. TorrServe, Flud, LibreTorrent) or copy the magnet URI."
                )
            }
            return MovieStreamResult(
                success = false,
                server = pluginName,
                title = resolvedTitle,
                streamUrl = "",
                quality = "Auto",
                isLive = isLive,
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
            headers = first.headers,
            isLive = isLive
        )
    }

    internal suspend fun streamAndExtractLinks(
        api: MainAPI,
        dataUrl: String,
        pluginName: String,
        resolvedTitle: String,
        extraExtractors: List<ExtractorApi> = emptyList(),
        isLive: Boolean = false,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null
    ): MovieStreamResult = streamAndExtractLinks(
        api = api,
        dataUrls = listOf(dataUrl),
        pluginName = pluginName,
        resolvedTitle = resolvedTitle,
        extraExtractors = extraExtractors,
        isLive = isLive,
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
        if (link is DrmExtractorLink) return true
        val u = link.url.trim()
        val lower = u.lowercase(Locale.US)
        if (lower.startsWith("rtsp://") || lower.startsWith("rtmp://") || lower.startsWith("rtmps://") ||
            lower.startsWith("udp://") || lower.startsWith("rtp://") || lower.startsWith("srt://") ||
            lower.startsWith("mms://")
        ) {
            return true
        }
        val clean = lower.substringBefore("?")
        if (clean.endsWith(".zip") || clean.endsWith(".rar") || clean.endsWith(".7z") || clean.endsWith(".apk")) {
            return false
        }
        if (CloudStreamLinkExtractor.isNonVideoLockerUrl(u)) return false
        if ((lower.contains("gofile.") && lower.contains("/download/")) ||
            (lower.contains("pixeldra") && lower.contains("/api/file/"))
        ) {
            return true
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
        subCallback: (SubtitleFile) -> Unit,
        api: MainAPI? = null,
        isLive: Boolean = false,
        skipSlowWebViewIfReady: () -> Boolean = { false }
    ): List<MovieStream> {
        if (cand is DrmExtractorLink) {
            return listOf(toMovieStream(cand, api, isLive))
        }
        val cleanUrl = CloudStreamLinkExtractor.unwrapRedirectWrapperUrl(httpsify(cand.url.trim()))
        val headersRefer = cand.headers["Referer"] ?: cand.headers["referer"] ?: cand.referer
        val cleanLower = cleanUrl.lowercase(Locale.US)
        if (CloudStreamLinkExtractor.isNonVideoLockerUrl(cleanUrl)) {
            return emptyList()
        }
        if ((cleanLower.contains("gofile.") && cleanLower.contains("/download/")) ||
            (cleanLower.contains("pixeldra") && cleanLower.contains("/api/file/"))
        ) {
            val normCand = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(cand) ?: return emptyList()
            return listOf(toMovieStream(normCand, api, isLive))
        }
        val preferNativeHosterMerge = cleanLower.contains("gdflix.") ||
            cleanLower.contains("gdlink.") ||
            cleanLower.contains("gofile.") ||
            cleanLower.contains("goflix.") ||
            cleanLower.contains("hubcloud.")
        val pluginEmitted = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())

        // 1. Try .cs3 plugin-bundled ExtractorAPIs & non-delegated CloudStream extractors first
        val allApis = (extraExtractors + extractorApis.reversed()).distinct()
        var delegatedHint: String? = null
        withTimeoutOrNull(15_000L) {
            for (extApi in allApis) {
                if (!com.lagradost.cloudstream3.utils.apiMatchesUrl(extApi, cleanUrl)) continue
                if (extApi is com.lagradost.cloudstream3.extractors.ZenkaiDelegatedExtractor) {
                    if (delegatedHint == null) delegatedHint = extApi.name
                    continue
                }
                runCatching {
                    extApi.getSafeUrl(cleanUrl, headersRefer.ifBlank { null }, subCallback) { l ->
                        val norm = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(l)
                        if (norm != null &&
                            com.lagradost.cloudstream3.utils.isPlayableRemoteStreamUrl(norm.url) &&
                            !CloudStreamLinkExtractor.isNonVideoLockerUrl(norm.url)
                        ) {
                            pluginEmitted += norm
                        }
                    }
                }
                if (pluginEmitted.isNotEmpty()) break
            }
        }
        val verifiedPluginEmitted = if (pluginEmitted.isNotEmpty() && preferNativeHosterMerge) {
            coroutineScope {
                pluginEmitted.toList().map { link ->
                    async {
                        val uLower = link.url.lowercase(Locale.US)
                        val needsVerify = uLower.contains("/cloud/") || uLower.contains("workers.dev/")
                        if (!needsVerify) link
                        else {
                            val verifiedUrl = CloudStreamLinkExtractor.verifyGdFlixDirectUrl(
                                link.url,
                                headersRefer.ifBlank { cleanUrl }
                            )
                            if (verifiedUrl.isNullOrBlank()) null
                            else if (verifiedUrl == link.url) link
                            else ExtractorLink(
                                source = link.source,
                                name = link.name,
                                url = verifiedUrl,
                                referer = link.referer,
                                quality = link.quality,
                                headers = link.headers,
                                extractorData = link.extractorData,
                                type = link.type,
                                audioTracks = link.audioTracks
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        } else {
            pluginEmitted.toList()
        }
        if (verifiedPluginEmitted.isNotEmpty() && !preferNativeHosterMerge) {
            return verifiedPluginEmitted.map { toMovieStream(it, api, isLive) }
        }

        // 2. Fallback / merge with Zenkai's native extractors (VidStack/P2pstream, Rumble, HydraX/Abyss, NeoCDN, VidSrc, HubCloud, GDFlix, GoFile, FileMoon, StreamWish, VOE, etc.)
        val candHintTag = cand.name.trim()
            .takeIf { it.isNotBlank() && !it.equals(cand.source, ignoreCase = true) }
        val zenkaiExtracted = withTimeoutOrNull(14_000L) {
            CloudStreamLinkExtractor.extractAny(
                sourceName = cand.source.ifBlank { "CS3" },
                rawUrl = cleanUrl,
                referer = headersRefer,
                extractorHint = delegatedHint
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
            val baseStream = MovieStream(
                quality = detailParts.joinToString(" · "),
                resolutionNum = ext.resolutionNum,
                format = ext.format,
                size = ext.sizeBytes,
                sizeLabel = ext.sizeLabel,
                streamUrl = ext.url,
                downloadUrl = ext.url,
                downloadFileName = "${(candHintTag ?: ext.source).replace(Regex("[^a-zA-Z0-9._-]"), "_")}_${ext.resolutionNum}p.$safeExt",
                headers = ext.headers.filterKeys { !it.equals("range", ignoreCase = true) },
                isSeekable = ext.isSeekable && !isLive
            )
            enrichCs3Stream(baseStream, cand, api, isLive)
        }
        val mergedHosterStreams = if (verifiedPluginEmitted.isNotEmpty()) {
            (zenkaiExtracted + verifiedPluginEmitted.map { toMovieStream(it, api, isLive) })
                .distinctBy { it.streamUrl }
        } else {
            zenkaiExtracted
        }
        if (mergedHosterStreams.isNotEmpty()) {
            return mergedHosterStreams
        }

        // 3. Keep explicit M3U8/DASH or verified non-embed VIDEO/Live streams
        val lower = cleanUrl.lowercase(Locale.US)
        val cleanNoQ = lower.substringBefore("?")
        if (cleanNoQ.endsWith(".zip") || cleanNoQ.endsWith(".rar") || cleanNoQ.endsWith(".7z") || cleanNoQ.endsWith(".apk")) {
            return emptyList()
        }
        val knownHoster = CloudStreamLinkExtractor.canHandleUrl(lower)
        val isExplicitPlayable = cand.type == ExtractorLinkType.M3U8 ||
            cand.type == ExtractorLinkType.DASH ||
            lower.contains(".m3u8") || lower.contains(".mpd") ||
            lower.contains(".mp4") || lower.contains(".mkv")
        if (isExplicitPlayable) {
            val cleanNoQuery = cleanUrl.substringBefore("?").lowercase(Locale.US)
            val hasExplicitExt = cleanNoQuery.endsWith(".mp4") ||
                cleanNoQuery.endsWith(".mkv") ||
                cleanNoQuery.endsWith(".webm") ||
                cleanNoQuery.endsWith(".m3u8") ||
                cleanNoQuery.endsWith(".mpd")
            val skipProbe = isLive || hasExplicitExt || !cleanUrl.startsWith("http", ignoreCase = true)
            if (!skipProbe) {
                val probeRes = probeDirectStream(cleanUrl, headersRefer, cand.headers)
                if (probeRes.definiteDeadOrHtml) return emptyList()
                val verifiedType = when (probeRes.format) {
                    "hls" -> ExtractorLinkType.M3U8
                    "dash" -> ExtractorLinkType.DASH
                    else -> cand.type
                }
                val normCand = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(
                    if (verifiedType == cand.type) cand else ExtractorLink(
                        source = cand.source,
                        name = cand.name,
                        url = cleanUrl,
                        referer = cand.referer,
                        quality = cand.quality,
                        headers = cand.headers,
                        extractorData = cand.extractorData,
                        type = verifiedType,
                        audioTracks = cand.audioTracks
                    )
                ) ?: return emptyList()
                return listOf(toMovieStream(normCand, api, isLive))
            }
            val normCand = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(cand) ?: return emptyList()
            return listOf(toMovieStream(normCand, api, isLive))
        }

        // Check extensionless/Live direct media via fast Range probe before slow WebView
        if (!knownHoster && !hasEmbedPathHint(cleanNoQ)) {
            val probedFormat = probeDirectStreamFormat(cleanUrl, headersRefer, cand.headers)
            if (probedFormat != null) {
                val upgradedType = when (probedFormat) {
                    "hls" -> ExtractorLinkType.M3U8
                    "dash" -> ExtractorLinkType.DASH
                    else -> cand.type
                }
                val normCand = com.lagradost.cloudstream3.utils.normalizeEmittedExtractorLink(
                    ExtractorLink(
                        source = cand.source,
                        name = cand.name,
                        url = cleanUrl,
                        referer = cand.referer,
                        quality = cand.quality,
                        headers = cand.headers,
                        extractorData = cand.extractorData,
                        type = upgradedType,
                        audioTracks = cand.audioTracks
                    )
                ) ?: return emptyList()
                return listOf(toMovieStream(normCand, api, isLive))
            }
        }

        if (skipSlowWebViewIfReady()) {
            return emptyList()
        }

        val sniffed = webViewSemaphore.withPermit {
            if (skipSlowWebViewIfReady()) return@withPermit null
            withTimeoutOrNull(9_500L) {
                com.lagradost.cloudstream3.network.WebViewResolver(
                    interceptUrl = Regex("""(?i)(?:\.(?:m3u8|mp4|mkv|mpd|webm)(?:\?|#|$)|googleusercontent\.com/videoplayback|video-downloads\.googleusercontent\.com|/api/file/|\.r2\.dev/|\.r2\.cloudflarestorage\.com/|abysscdn|iamcdn)"""),
                    timeout = 9_500L
                ).withMediaContentTypeDetection().resolveUsingWebView(cleanUrl, headersRefer.ifBlank { null }, cand.headers).first
            }
        }
        if (sniffed != null) {
            val sUrl = sniffed.url.toString()
            val guessedType = when {
                sUrl.contains(".m3u8", true) || (!sUrl.contains(".mp4", true) && !sUrl.contains(".mkv", true) && !sUrl.contains(".webm", true) && !sUrl.contains(".mpd", true)) ->
                    ExtractorLinkType.M3U8
                sUrl.contains(".mpd", true) -> ExtractorLinkType.DASH
                else -> ExtractorLinkType.VIDEO
            }
            return listOf(
                toMovieStream(
                    ExtractorLink(
                        source = cand.source,
                        name = cand.name,
                        url = sUrl,
                        referer = cand.referer.ifBlank { headersRefer },
                        quality = cand.quality,
                        type = guessedType,
                        headers = buildMap {
                            putAll(cand.headers)
                            sniffed.headers.forEach { (k, v) -> put(k, v) }
                        }
                    ),
                    api = api,
                    isLive = isLive
                )
            )
        }
        return emptyList()
    }

    private data class DirectProbeResult(
        val format: String? = null,
        val definiteDeadOrHtml: Boolean = false
    )

    private suspend fun probeDirectStreamFormat(
        url: String,
        referer: String,
        headers: Map<String, String>
    ): String? = probeDirectStream(url, referer, headers).format

    private suspend fun probeDirectStream(
        url: String,
        referer: String,
        headers: Map<String, String>
    ): DirectProbeResult = withTimeoutOrNull(4_500L) {
        withContext(Dispatchers.IO) {
            fun runProbe(sendRange: Boolean, sendCustomHeaders: Boolean): Pair<Int, DirectProbeResult> {
                return runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .apply {
                            if (sendRange) header("Range", "bytes=0-255")
                        }
                        .header("Accept-Encoding", "identity")
                        .apply {
                            if (sendCustomHeaders) {
                                if (referer.isNotBlank() && headers.keys.none { it.equals("Referer", ignoreCase = true) }) {
                                    header("Referer", referer)
                                }
                                headers.forEach { (k, v) ->
                                    if (!k.equals("Range", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true) && v.isNotBlank()) {
                                        header(k, v)
                                    }
                                }
                            }
                            if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) } || !sendCustomHeaders) {
                                header("User-Agent", com.nyyrox.aniverse.player.StreamSniffer.TARGET_UA)
                            }
                        }
                        .build()
                    com.lagradost.cloudstream3.app.baseClient.newCall(req).execute().use { resp ->
                        val code = resp.code
                        val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                        val disp = resp.header("Content-Disposition").orEmpty().lowercase(Locale.US)
                        val headBytes = runCatching { resp.peekBody(192).bytes() }.getOrNull() ?: ByteArray(0)
                        val peek = String(headBytes, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
                        val isHtmlOrJson = ct.contains("text/html") || ct.contains("application/json") ||
                            peek.startsWith("<!DOCTYPE", true) || peek.startsWith("<html", true)
                        if (code == 404 || code == 410 || isHtmlOrJson) {
                            return@use code to DirectProbeResult(null, definiteDeadOrHtml = true)
                        }
                        if (!resp.isSuccessful && code != 206) {
                            return@use code to DirectProbeResult(null, definiteDeadOrHtml = false)
                        }
                        val isEbmlMkv = headBytes.size >= 4 &&
                            headBytes[0] == 0x1A.toByte() &&
                            headBytes[1] == 0x45.toByte() &&
                            headBytes[2] == 0xDF.toByte() &&
                            headBytes[3] == 0xA3.toByte()
                        val isFtypMp4 = headBytes.size >= 8 &&
                            headBytes[4] == 'f'.code.toByte() &&
                            headBytes[5] == 't'.code.toByte() &&
                            headBytes[6] == 'y'.code.toByte() &&
                            headBytes[7] == 'p'.code.toByte()
                        val detected = when {
                            ct.contains("mpegurl") || peek.startsWith("#EXTM3U") -> "hls"
                            ct.contains("dash+xml") || peek.contains("<MPD", ignoreCase = true) -> "dash"
                            ct.contains("matroska") || disp.contains(".mkv") || isEbmlMkv -> "mkv"
                            ct.contains("webm") || disp.contains(".webm") -> "webm"
                            isFtypMp4 || disp.contains(".mp4") -> "mp4"
                            ct.startsWith("video/") || ct.startsWith("audio/") || ct.contains("application/octet-stream") -> "mp4"
                            else -> null
                        }
                        code to DirectProbeResult(detected, definiteDeadOrHtml = false)
                    }
                }.getOrElse { 0 to DirectProbeResult(null, definiteDeadOrHtml = false) }
            }

            val (code1, res1) = runProbe(sendRange = true, sendCustomHeaders = true)
            if (res1.format != null) return@withContext res1
            if (code1 == 405 || code1 == 416) {
                val (_, resNoRange) = runProbe(sendRange = false, sendCustomHeaders = true)
                if (resNoRange.format != null) return@withContext resNoRange
            }
            val hasCustom = referer.isNotBlank() || headers.any { !it.key.equals("User-Agent", ignoreCase = true) }
            if (hasCustom && (code1 == 403 || code1 == 401 || code1 == 405 || code1 == 416)) {
                val (code2, resNoHdr) = runProbe(sendRange = true, sendCustomHeaders = false)
                if (resNoHdr.format != null) return@withContext resNoHdr
                if (code2 == 405 || code2 == 416) {
                    val (_, resNoHdrNoRange) = runProbe(sendRange = false, sendCustomHeaders = false)
                    if (resNoHdrNoRange.format != null || resNoHdrNoRange.definiteDeadOrHtml) {
                        return@withContext resNoHdrNoRange
                    }
                }
                if (resNoHdr.definiteDeadOrHtml) return@withContext resNoHdr
            }
            res1
        }
    } ?: DirectProbeResult(null, definiteDeadOrHtml = false)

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
            lower.contains("/api/file/") || lower.contains("workers.dev/") ||
            (lower.contains("gofile.") && lower.contains("/download/"))
    }

    private fun mergeCs3Cookies(url: String, headers: Map<String, String>): Map<String, String> {
        val out = LinkedHashMap<String, String>(headers.size + 4)
        headers.forEach { (k, v) ->
            if (!k.equals("range", ignoreCase = true) && v.isNotBlank()) out[k] = v
        }
        val hasCookie = out.keys.any { it.equals("cookie", ignoreCase = true) }
        if (!hasCookie) {
            val cookieParts = linkedMapOf<String, String>()
            runCatching {
                val parsed = url.toHttpUrlOrNull()
                if (parsed != null) {
                    com.lagradost.nicehttp.SharedPluginCookieJar.loadForRequest(parsed).forEach { c ->
                        cookieParts[c.name] = c.value
                    }
                }
            }
            runCatching {
                android.webkit.CookieManager.getInstance().getCookie(url)
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { wvCookie ->
                wvCookie.split(";").forEach { kv ->
                    val idx = kv.indexOf('=')
                    if (idx > 0) cookieParts[kv.substring(0, idx).trim()] = kv.substring(idx + 1).trim()
                }
            }
            if (cookieParts.isNotEmpty()) {
                out["Cookie"] = cookieParts.entries.joinToString("; ") { "${it.key}=${it.value}" }
            }
        }
        return out
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun enrichCs3Stream(
        stream: MovieStream,
        sourceLink: ExtractorLink,
        api: MainAPI?,
        isLive: Boolean
    ): MovieStream {
        val mergedHeaders = mergeCs3Cookies(stream.streamUrl, stream.headers).toMutableMap()
        val interceptor = runCatching { api?.getVideoInterceptor(sourceLink) }.getOrNull()
        if (interceptor != null) {
            val key = com.nyyrox.aniverse.player.StreamProxyServer.registerCs3VideoInterceptor(stream.streamUrl, interceptor)
            mergedHeaders["X-Cs3-Int"] = key
        }
        mergedHeaders["X-Cs3-Stream"] = "1"
        val isDash = stream.format.equals("dash", ignoreCase = true)
        val isHls = stream.format.equals("hls", ignoreCase = true)
        val isNonHttp = !stream.streamUrl.startsWith("http", ignoreCase = true)
        val hasDrm = !stream.drmScheme.isNullOrBlank()
        val hasSpecialAuth = mergedHeaders.keys.any {
            it.equals("cookie", ignoreCase = true) || it.equals("referer", ignoreCase = true) || it.equals("origin", ignoreCase = true)
        }
        // Never proxy DASH (.mpd), DRM, or non-HTTP (RTSP/RTMP/UDP) streams because relative segment/DRM resolution requires direct origin playback via OkHttpDataSource.
        // Also avoid wrapping seekable direct HTTPS progressive video files (MKV/MP4/WebM e.g. GoFile/R2/Pixeldrain) through localhost proxy when OkHttpDataSource already sends Cookie/Referer natively.
        val cleanPath = stream.streamUrl.substringBefore("?").lowercase(Locale.US)
        val isDirectProgressiveHttps = stream.streamUrl.startsWith("https://", ignoreCase = true) &&
            !isHls && !isLive && !isDash &&
            (stream.format.equals("mp4", true) || stream.format.equals("mkv", true) ||
                stream.format.equals("webm", true) || cleanPath.endsWith(".mkv") ||
                cleanPath.endsWith(".mp4") || cleanPath.endsWith(".webm") ||
                cleanPath.contains("/download/web/") || cleanPath.contains("/api/file/"))
        val needsProxy = !isDash && !hasDrm && !isNonHttp && (
            interceptor != null || isHls || isLive ||
                (!isDirectProgressiveHttps && hasSpecialAuth) ||
                stream.streamUrl.startsWith("http://", ignoreCase = true)
        )
        return stream.copy(
            headers = mergedHeaders,
            isSeekable = stream.isSeekable && !isLive,
            useProxy = needsProxy
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun toMovieStream(
        link: ExtractorLink,
        api: MainAPI? = null,
        isLive: Boolean = false
    ): MovieStream {
        val url = link.url.trim()
        val clean = url.substringBefore("?").lowercase(Locale.US)
        val initialFmt = when {
            link.type == ExtractorLinkType.M3U8 || clean.endsWith(".m3u8") || url.contains(".m3u8", true) -> "hls"
            link.type == ExtractorLinkType.DASH || clean.endsWith(".mpd") || url.contains(".mpd", true) -> "dash"
            clean.endsWith(".mkv") -> "mkv"
            clean.endsWith(".webm") -> "webm"
            clean.endsWith(".mp4") -> "mp4"
            !url.startsWith("http", ignoreCase = true) -> "mp4"
            else -> null
        }
        val effHeaders = buildMap {
            link.headers.forEach { (k, v) ->
                if (!k.equals("range", ignoreCase = true)) put(k, v)
            }
            if (link.referer.isNotBlank() && keys.none { it.equals("referer", ignoreCase = true) }) {
                put("Referer", link.referer)
            }
            if (keys.none { it.equals("user-agent", ignoreCase = true) }) {
                put("User-Agent", com.lagradost.cloudstream3.USER_AGENT)
            }
        }
        val format = initialFmt ?: run {
            probeDirectStreamFormat(url, effHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value.orEmpty(), effHeaders) ?: "mp4"
        }
        val drm = link as? DrmExtractorLink
        val drmKid = drm?.kid?.trim()?.takeIf { it.isNotBlank() }
        val drmKey = drm?.key?.trim()?.takeIf { it.isNotBlank() }
        val drmLicenseUrl = drm?.licenseUrl?.trim()?.takeIf { it.isNotBlank() }
        val drmScheme = if (drm != null) {
            val jUuid = runCatching { drm.uuid.toJavaUuid() }.getOrNull()
            when {
                !drmKid.isNullOrBlank() && !drmKey.isNullOrBlank() -> "clearkey"
                jUuid == androidx.media3.common.C.WIDEVINE_UUID -> "widevine"
                jUuid == androidx.media3.common.C.PLAYREADY_UUID -> "playready"
                jUuid == com.lagradost.cloudstream3.utils.CLEARKEY_UUID || jUuid == androidx.media3.common.C.CLEARKEY_UUID -> "clearkey"
                !drmLicenseUrl.isNullOrBlank() -> "widevine"
                else -> null
            }
        } else null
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
        val tagPrefix = link.name.trim().takeIf { it.isNotBlank() && !it.equals(link.source, ignoreCase = true) }
        val displayQuality = if (tagPrefix != null && !tagPrefix.contains(qLabel, ignoreCase = true)) {
            "$qLabel · ${tagPrefix.take(28)}"
        } else {
            qLabel
        }
        val base = MovieStream(
            quality = displayQuality,
            resolutionNum = qNum,
            format = format,
            streamUrl = url,
            downloadUrl = url,
            headers = effHeaders,
            isSeekable = !isLive,
            drmScheme = drmScheme,
            drmKeyId = drmKid,
            drmKey = drmKey,
            drmLicenseUrl = drmLicenseUrl,
            drmHeaders = drm?.keyRequestParameters?.toMap().orEmpty()
        )
        return enrichCs3Stream(base, link, api, isLive)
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

    private fun SearchResponse.toManualMatch(api: MainAPI, horizontal: Boolean = false): ManualSearchMatch? {
        val resolvedUrl = api.fixUrlNull(url)?.trim().orEmpty().ifBlank { url.trim() }
        if (resolvedUrl.isBlank()) return null
        val resolvedPoster = api.fixUrlNull(posterUrl)?.trim().orEmpty().ifBlank { posterUrl.orEmpty().trim() }
        val itemYear = when (this) {
            is com.lagradost.cloudstream3.MovieSearchResponse -> year
            is com.lagradost.cloudstream3.TvSeriesSearchResponse -> year
            is com.lagradost.cloudstream3.AnimeSearchResponse -> year
            else -> null
        }
        val mappedType = when (type) {
            TvType.Anime, TvType.AnimeMovie, TvType.OVA -> "anime"
            TvType.TvSeries, TvType.AsianDrama, TvType.Cartoon -> "tv"
            TvType.Live -> "live"
            TvType.Torrent -> "torrent"
            else -> "movie"
        }
        val catTags = when (type) {
            TvType.Anime, TvType.OVA -> listOf("Anime")
            TvType.AnimeMovie -> listOf("Anime", "Movies")
            TvType.TvSeries -> listOf("TV Series")
            TvType.AsianDrama -> listOf("Asian Dramas", "TV Series")
            TvType.Cartoon -> listOf("Cartoons", "TV Series")
            TvType.Documentary -> listOf("Documentaries", "Movies")
            TvType.Live -> listOf("Live TV")
            TvType.Torrent -> listOf("Torrents")
            TvType.Movie -> listOf("Movies")
            else -> listOf("Movies", "TV Series")
        }
        val epBadge = when (this) {
            is com.lagradost.cloudstream3.AnimeSearchResponse -> {
                val subCount = episodes?.get(DubStatus.Subbed)
                val dubCount = episodes?.get(DubStatus.Dubbed)
                listOfNotNull(
                    dubCount?.let { "Dub Ep $it" },
                    subCount?.let { "Sub Ep $it" }
                ).joinToString(" · ")
            }
            is com.lagradost.cloudstream3.TvSeriesSearchResponse -> episodes?.let { "$it Ep" }.orEmpty()
            else -> ""
        }
        val qTag = quality?.name?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }.orEmpty()
            .ifBlank {
                when (type) {
                    TvType.Live -> "LIVE"
                    TvType.Torrent -> "TORRENT"
                    else -> ""
                }
            }
        val sText = score?.toDouble(10)?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.1f", it) }
        return ManualSearchMatch(
            title = name.trim().ifBlank { resolvedUrl },
            url = resolvedUrl,
            year = itemYear,
            type = mappedType,
            posterUrl = resolvedPoster,
            qualityTag = qTag,
            episodeSummary = epBadge,
            scoreText = sText,
            isHorizontal = horizontal,
            categoryTags = catTags
        )
    }

    suspend fun getAvailableFilters(plugin: InstalledExtensionPlugin): List<Cs3FilterOption> = withContext(Dispatchers.IO) {
        val bundle = ensureBundleLoaded(plugin) ?: return@withContext emptyList()
        val out = mutableListOf<Cs3FilterOption>()
        bundle.mainApis.forEach { api ->
            if (api.hasMainPage) {
                api.mainPage.forEachIndexed { idx, mp ->
                    val label = mp.name.trim().ifBlank { if (idx == 0) "Featured" else "Page ${idx + 1}" }
                    if (out.none { it.name.equals(label, ignoreCase = true) && it.data == mp.data }) {
                        out += Cs3FilterOption(
                            id = "${api.name}_$idx",
                            name = label,
                            data = mp.data,
                            horizontalImages = mp.horizontalImages
                        )
                    }
                }
            }
        }
        out
    }

    suspend fun fetchMainPage(
        plugin: InstalledExtensionPlugin,
        filterData: String? = null,
        filterName: String = "",
        horizontalImages: Boolean = false,
        page: Int = 1,
        filterId: String? = null
    ): Pair<List<Cs3CatalogSection>, Boolean> = withContext(Dispatchers.IO) {
        val bundle = ensureBundleLoaded(plugin) ?: return@withContext emptyList<Cs3CatalogSection>() to false
        val apis = bundle.mainApis.ifEmpty { return@withContext emptyList<Cs3CatalogSection>() to false }
        val orderedApis = if (!filterId.isNullOrBlank()) {
            val matching = apis.filter { filterId.startsWith("${it.name}_") }
            (matching + apis).distinct()
        } else {
            apis
        }
        for (api in orderedApis) {
            if (!api.hasMainPage) continue
            syncApiMainUrlIfNeeded(api, plugin.serverId)
            val targetMp = if (!filterData.isNullOrBlank() || filterName.isNotBlank()) {
                MainPageRequest(
                    name = filterName,
                    data = filterData.orEmpty(),
                    horizontalImages = horizontalImages
                )
            } else {
                val firstMp = api.mainPage.firstOrNull()
                MainPageRequest(
                    name = firstMp?.name.orEmpty(),
                    data = firstMp?.data.orEmpty(),
                    horizontalImages = firstMp?.horizontalImages ?: false
                )
            }
            val resp = withTimeoutOrNull(api.getMainPageTimeoutMs ?: 18_000L) {
                runCatching { api.getMainPage(page, targetMp) }.getOrNull()
            }
            if (resp != null && resp.items.isNotEmpty()) {
                val sections = resp.items.mapNotNull { list ->
                    val mapped = list.list.mapNotNull { it.toManualMatch(api, list.isHorizontalImages) }
                    if (mapped.isEmpty()) null
                    else Cs3CatalogSection(
                        name = list.name.trim().ifBlank { targetMp.name.ifBlank { api.name } },
                        isHorizontal = list.isHorizontalImages,
                        items = mapped.distinctBy { it.url }
                    )
                }
                if (sections.isNotEmpty()) {
                    return@withContext sections to resp.hasNext
                }
            }
        }
        emptyList<Cs3CatalogSection>() to false
    }

    suspend fun loadDetails(
        plugin: InstalledExtensionPlugin,
        url: String,
        typeHint: String = "movie"
    ): Cs3LoadedDetail? = withContext(Dispatchers.IO) {
        val bundle = ensureBundleLoaded(plugin) ?: return@withContext null
        val candidateApis = filterMatchingApis(bundle.mainApis, typeHint)
            .let { (it + bundle.mainApis).distinct() }
        for (api in candidateApis) {
            syncApiMainUrlIfNeeded(api, plugin.serverId)
            val loaded = loadCachedOrFetch(api, url).getOrNull() ?: continue
            val resolvedType = when (loaded) {
                is AnimeLoadResponse -> "anime"
                is TvSeriesLoadResponse -> "tv"
                is LiveStreamLoadResponse -> "live"
                is TorrentLoadResponse -> "torrent"
                else -> when (loaded.type) {
                    TvType.Anime, TvType.AnimeMovie, TvType.OVA -> "anime"
                    TvType.TvSeries, TvType.AsianDrama, TvType.Cartoon -> "tv"
                    TvType.Live -> "live"
                    TvType.Torrent -> "torrent"
                    else -> "movie"
                }
            }
            val poster = api.fixUrlNull(loaded.posterUrl)?.trim().orEmpty().ifBlank { loaded.posterUrl.orEmpty() }
            val backdrop = api.fixUrlNull(loaded.backgroundPosterUrl)?.trim().orEmpty()
                .ifBlank { loaded.backgroundPosterUrl.orEmpty() }
                .ifBlank { poster }
            val rating = loaded.score?.toDouble(10)?.takeIf { it > 0.0 }
            val recs = loaded.recommendations.orEmpty().mapNotNull { it.toManualMatch(api) }.distinctBy { it.url }

            val epsOut = mutableListOf<Cs3LoadedEpisode>()
            val dubLabels = linkedSetOf<String>()
            var directDataUrl: String? = null
            var statusStr: String? = if (loaded.comingSoon) "Coming Soon" else null

            when (loaded) {
                is TvSeriesLoadResponse -> {
                    statusStr = loaded.showStatus?.name ?: statusStr
                    loaded.episodes.forEachIndexed { idx, ep ->
                        val nums = inferEpisodeSeasonNumbers(ep)
                        val s = (nums.first ?: 1).coerceAtLeast(1)
                        val e = (nums.second ?: (idx + 1)).coerceAtLeast(1)
                        val epThumb = api.fixUrlNull(ep.posterUrl) ?: ep.posterUrl
                        if (ep.data.isNotBlank()) {
                            epsOut += Cs3LoadedEpisode(
                                season = s,
                                episode = e,
                                name = ep.name?.trim().orEmpty().ifBlank { "Episode $e" },
                                overview = ep.description?.trim().orEmpty(),
                                posterUrl = epThumb,
                                runtime = ep.runTime,
                                dataUrl = ep.data,
                                dubStatus = "None"
                            )
                        }
                    }
                }
                is AnimeLoadResponse -> {
                    statusStr = loaded.showStatus?.name ?: statusStr
                    val order = listOf(DubStatus.Subbed, DubStatus.Dubbed, DubStatus.None)
                    val entries = order.mapNotNull { ds -> loaded.episodes[ds]?.takeIf { it.isNotEmpty() }?.let { ds to it } } +
                        loaded.episodes.entries.filter { it.key !in order && it.value.isNotEmpty() }.map { it.key to it.value }
                    entries.forEach { (ds, list) ->
                        val label = ds.name
                        dubLabels += label
                        list.forEachIndexed { idx, ep ->
                            val nums = inferEpisodeSeasonNumbers(ep)
                            val s = (nums.first ?: 1).coerceAtLeast(1)
                            val e = (nums.second ?: (idx + 1)).coerceAtLeast(1)
                            val epThumb = api.fixUrlNull(ep.posterUrl) ?: ep.posterUrl
                            if (ep.data.isNotBlank()) {
                                epsOut += Cs3LoadedEpisode(
                                    season = s,
                                    episode = e,
                                    name = ep.name?.trim().orEmpty().ifBlank { "Episode $e" },
                                    overview = ep.description?.trim().orEmpty(),
                                    posterUrl = epThumb,
                                    runtime = ep.runTime,
                                    dataUrl = ep.data,
                                    dubStatus = label
                                )
                            }
                        }
                    }
                }
                is MovieLoadResponse -> directDataUrl = loaded.dataUrl.takeIf { it.isNotBlank() } ?: loaded.url
                is TorrentLoadResponse -> {
                    statusStr = statusStr ?: "Torrent"
                    directDataUrl = loaded.dataUrl.takeIf { it.isNotBlank() }
                        ?: loaded.magnet?.takeIf { it.isNotBlank() }
                        ?: loaded.torrent?.takeIf { it.isNotBlank() }
                        ?: loaded.url
                }
                is LiveStreamLoadResponse -> {
                    statusStr = statusStr ?: "Live TV"
                    directDataUrl = loaded.dataUrl.takeIf { it.isNotBlank() } ?: loaded.url
                }
            }

            val tmdbHint = loaded.syncData["tmdbId"]?.filter { it.isDigit() }?.toIntOrNull()
                ?: loaded.syncData["tmdb"]?.filter { it.isDigit() }?.toIntOrNull()
            val imdbHint = loaded.syncData["imdbId"]?.takeIf { it.startsWith("tt", true) }
                ?: loaded.syncData["imdb"]?.takeIf { it.startsWith("tt", true) }

            return@withContext Cs3LoadedDetail(
                serverId = plugin.serverId,
                pluginName = plugin.name,
                title = loaded.name.trim().ifBlank { plugin.name },
                url = loaded.url.ifBlank { url },
                type = resolvedType,
                posterUrl = poster,
                backdropUrl = backdrop,
                year = loaded.year,
                plot = loaded.plot.orEmpty().trim(),
                rating = rating,
                runtimeMinutes = loaded.duration,
                statusText = statusStr,
                tags = loaded.tags.orEmpty().filter { it.isNotBlank() },
                dubStatuses = dubLabels.toList(),
                episodes = epsOut,
                recommendations = recs,
                directMovieDataUrl = directDataUrl,
                tmdbIdHint = tmdbHint,
                imdbIdHint = imdbHint,
                mainApiClassName = api.javaClass.name
            )
        }
        null
    }

    suspend fun searchMatches(
        plugin: InstalledExtensionPlugin,
        query: String,
        type: String = ""
    ): List<ManualSearchMatch> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val bundle = ensureBundleLoaded(plugin) ?: return@withContext emptyList()
        val apis = bundle.mainApis.ifEmpty { return@withContext emptyList() }
        val matchingApis = filterMatchingApis(apis, type)

        val out = mutableListOf<ManualSearchMatch>()
        for (api in matchingApis) {
            syncApiMainUrlIfNeeded(api, plugin.serverId)
            val hits = withTimeoutOrNull(api.searchTimeoutMs ?: 18_000L) {
                trySearchVariants(api, cleanQuery).first
                    ?.takeIf { it.isNotEmpty() }
                    ?: buildSearchQueries(cleanQuery, null).drop(1).firstNotNullOfOrNull { qAlt ->
                        trySearchVariants(api, qAlt).first?.takeIf { it.isNotEmpty() }
                    }
            }.orEmpty()
            for (item in hits) {
                val match = item.toManualMatch(api) ?: continue
                if (out.any { it.url == match.url }) continue
                out += match
            }
            if (out.size >= 24) break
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
        animeEpisode: Int? = null,
        dataUrlOverride: String? = null,
        preferredApiClassName: String? = null,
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
        val baseMatching = filterMatchingApis(bundle.mainApis, type)
            .let { (it + bundle.mainApis).distinct() }
        val matchingApis = if (!preferredApiClassName.isNullOrBlank()) {
            val preferred = baseMatching.filter { it.javaClass.name == preferredApiClassName }
            (preferred + baseMatching).distinct()
        } else {
            baseMatching
        }
        val effLiveDirect = reqType == "live"

        var lastError: String? = null
        if (!dataUrlOverride.isNullOrBlank()) {
            val targetApis = if (!preferredApiClassName.isNullOrBlank()) {
                matchingApis.take(2)
            } else {
                matchingApis
            }
            for (api in targetApis) {
                syncApiMainUrlIfNeeded(api, plugin.serverId)
                val directRes = streamAndExtractLinks(
                    api = api,
                    dataUrls = listOf(dataUrlOverride),
                    pluginName = plugin.name,
                    resolvedTitle = candidateTitle.orEmpty(),
                    extraExtractors = bundle.extractorApis,
                    isLive = effLiveDirect,
                    onPartialResult = onPartialResult
                )
                if (directRes.success && directRes.streams.isNotEmpty()) {
                    return@withContext directRes
                } else if (!directRes.error.isNullOrBlank()) {
                    lastError = directRes.error
                }
            }
        }

        if (candidateUrl.isBlank() || (candidateUrl == dataUrlOverride && !lastError.isNullOrBlank())) {
            return@withContext MovieStreamResult(
                success = false,
                server = plugin.name,
                title = candidateTitle.orEmpty(),
                streamUrl = "",
                quality = "Auto",
                isLive = effLiveDirect,
                error = lastError?.let { "${plugin.name}: $it" }
                    ?: "${plugin.name} found no playable links for \"$candidateTitle\"."
            )
        }

        for (api in matchingApis) {
            syncApiMainUrlIfNeeded(api, plugin.serverId)
            val loadRes = loadCachedOrFetch(api, candidateUrl)
            val loaded = loadRes.getOrNull()
            if (loadRes.isFailure) {
                lastError = loadRes.exceptionOrNull()?.message
            }
            val isSeriesRequest = reqType in listOf("tv", "series", "anime")
            val effLiveLoaded = effLiveDirect || loaded is LiveStreamLoadResponse || loaded?.type == TvType.Live
            val primaryDataUrls = pickEpisodeDataUrls(loaded, reqType, season, episode, audio)
                .ifEmpty {
                    if ((loaded is AnimeLoadResponse || reqType == "anime") && animeEpisode != null && animeEpisode > 0) {
                        pickEpisodeDataUrls(loaded, reqType, 1, animeEpisode, audio)
                    } else emptyList()
                }
            val dataUrls = if (primaryDataUrls.isNotEmpty()) {
                primaryDataUrls
            } else if (isSeriesRequest && (loaded is TvSeriesLoadResponse || loaded is AnimeLoadResponse)) {
                lastError = "Episode S${season}E${episode} not found in '${loaded.name}'"
                emptyList()
            } else {
                listOf(candidateUrl)
            }
            if (dataUrls.isEmpty()) continue
            val res = streamAndExtractLinks(
                api = api,
                dataUrls = dataUrls,
                pluginName = plugin.name,
                resolvedTitle = loaded?.name ?: candidateTitle.orEmpty(),
                extraExtractors = bundle.extractorApis,
                isLive = effLiveLoaded,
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
            isLive = effLiveDirect,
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
        val wantTokens = wantNorm.split(" ").filter { it.length > 1 || (it.length == 1 && it[0].isDigit()) }
        val wantMeaningful = wantTokens.filter { it !in STOP_WORDS }.ifEmpty { wantTokens }.toSet()
        val wantCorePhrase = wantMeaningful.joinToString(" ")
        val wantCollapsed = wantMeaningful.joinToString("")
        val yearInt = targetYear?.filter { it.isDigit() }?.take(4)?.toIntOrNull()

        return results.mapNotNull { item ->
            val rawName = item.name.trim()
            val cleanedHeadline = CloudStreamLinkExtractor.extractCoreTitleHeadline(rawName)
            val gotNorm = normalizeTitle(cleanedHeadline).ifBlank { normalizeTitle(rawName) }
            val gotFullNorm = normalizeTitle(rawName)
            if (gotNorm.isBlank()) return@mapNotNull null
            val gotTokens = gotNorm.split(" ").filter { it.length > 1 || (it.length == 1 && it[0].isDigit()) }
            val gotMeaningful = gotTokens.filter { it !in STOP_WORDS }.ifEmpty { gotTokens }.toSet()
            val gotCorePhrase = gotMeaningful.joinToString(" ")
            val gotCollapsed = gotMeaningful.joinToString("")

            val wantHasSpinoff = wantTokens.any { it in SPINOFF_WORDS }
            val gotHasSpinoff = gotFullNorm.split(" ").any { it in SPINOFF_WORDS }
            if (!wantHasSpinoff && gotHasSpinoff) return@mapNotNull null

            val compoundMatch = wantCollapsed.length >= 6 &&
                (gotCollapsed == wantCollapsed || (gotCollapsed.startsWith(wantCollapsed) && gotMeaningful.size <= wantMeaningful.size + 1))
            val exact = gotNorm == wantNorm ||
                (wantCorePhrase.isNotBlank() && gotCorePhrase == wantCorePhrase) ||
                compoundMatch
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
            is TorrentLoadResponse -> listOfNotNull(
                loaded.dataUrl.takeIf { it.isNotBlank() },
                loaded.magnet?.takeIf { it.isNotBlank() },
                loaded.torrent?.takeIf { it.isNotBlank() },
                loaded.url.takeIf { it.isNotBlank() }
            ).distinct()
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
            .replace(Regex("""\b(?:ii|two)\b"""), "2")
            .replace(Regex("""\b(?:iii|three)\b"""), "3")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
