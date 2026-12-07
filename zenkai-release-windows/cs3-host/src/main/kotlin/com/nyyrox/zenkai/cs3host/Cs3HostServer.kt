package com.nyyrox.zenkai.cs3host

import android.content.Context
import com.googlecode.d2j.dex.Dex2jar
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.PluginRegistrationBridge
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.extractorApis
import com.lagradost.cloudstream3.utils.loadExtractor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.PrintStream
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.ZipFile

data class LoadedPluginEntry(
    val pluginId: String,
    val cs3Path: String,
    val jarPath: String,
    val classLoader: URLClassLoader,
    val pluginInstance: BasePlugin,
    val apis: List<MainAPI>,
    val extractors: List<ExtractorApi>
)

object Cs3HostServer {
    private val loaded = ConcurrentHashMap<String, LoadedPluginEntry>()
    private val executor = Executors.newCachedThreadPool()
    private val rpcOutLock = Any()
    private val loadLock = Any()

    @JvmStatic
    fun main(args: Array<String>) {
        val rpcOut = PrintStream(BufferedOutputStream(System.out), true, StandardCharsets.UTF_8.name())
        System.setOut(System.err)

        val workDir = File(System.getenv("ZENKAI_CS3_WORKDIR") ?: System.getProperty("java.io.tmpdir"), "zenkai_cs3_host").apply {
            mkdirs()
        }
        val appCtx = Context(workDir)
        initClient(appCtx)

        val reader = BufferedReader(InputStreamReader(System.`in`, StandardCharsets.UTF_8))
        while (true) {
            val line = reader.readLine() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            executor.submit {
                var reqId: Any? = null
                val response = try {
                    val req = JSONObject(trimmed)
                    reqId = req.opt("id")
                    val action = req.optString("action").trim()
                    val res = when (action) {
                        "ping" -> JSONObject().apply {
                            put("ok", true)
                            put("javaVersion", System.getProperty("java.version") ?: "unknown")
                            put("loadedCount", loaded.size)
                        }
                        "load" -> synchronized(loadLock) { handleLoad(appCtx, workDir, req) }
                        "unload" -> synchronized(loadLock) { handleUnload(req.optString("pluginId")) }
                        "getMainPage" -> handleGetMainPage(req)
                        "search" -> handleSearch(req)
                        "loadDetail" -> handleLoadDetail(req)
                        "loadLinks" -> handleLoadLinks(req)
                        else -> JSONObject().put("ok", false).put("error", "Unknown action: $action")
                    }
                    if (reqId != null) res.put("id", reqId)
                    res
                } catch (t: Throwable) {
                    t.printStackTrace(System.err)
                    JSONObject().apply {
                        if (reqId != null) put("id", reqId)
                        put("ok", false)
                        put("error", formatError(t))
                    }
                }
                synchronized(rpcOutLock) {
                    rpcOut.println(response.toString())
                    rpcOut.flush()
                }
            }
        }
        executor.shutdown()
        runCatching { executor.awaitTermination(35, java.util.concurrent.TimeUnit.SECONDS) }
        executor.shutdownNow()
        kotlin.system.exitProcess(0)
    }

    private fun handleLoad(appCtx: Context, workDir: File, req: JSONObject): JSONObject {
        val pluginId = req.getString("pluginId").trim()
        val cs3File = File(req.getString("cs3Path").trim())
        if (!cs3File.exists() || !cs3File.isFile) {
            return JSONObject().put("ok", false).put("error", "CS3 file not found: ${cs3File.absolutePath}")
        }

        var entryClassName = req.optString("entryClassName", "").trim()
        if (entryClassName.isEmpty()) {
            entryClassName = readManifestEntryClass(cs3File)
                ?: return JSONObject().put("ok", false).put("error", "manifest.json missing pluginClassName")
        }

        handleUnload(pluginId)

        val cacheDir = File(workDir, "jars").apply { mkdirs() }
        val sha = sha256Hex(cs3File).take(16)
        val safeId = pluginId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val jarFile = File(cacheDir, "${safeId}_$sha.jar")
        if (!jarFile.exists() || jarFile.length() == 0L) {
            val tmpJar = File(cacheDir, "${safeId}_$sha.tmp.jar")
            if (tmpJar.exists()) tmpJar.delete()
            Dex2jar.from(cs3File).to(tmpJar.toPath())
            if (jarFile.exists()) jarFile.delete()
            if (!tmpJar.renameTo(jarFile)) {
                tmpJar.copyTo(jarFile, overwrite = true)
                tmpJar.delete()
            }
        }

        val parentLoader = BasePlugin::class.java.classLoader
        val loader = URLClassLoader(arrayOf(jarFile.toURI().toURL()), parentLoader)
        val clazz = loader.loadClass(entryClassName)
        val instance = clazz.getDeclaredConstructor().newInstance() as? BasePlugin
            ?: return JSONObject().put("ok", false).put("error", "$entryClassName does not extend BasePlugin")
        instance.filename = cs3File.absolutePath

        PluginRegistrationBridge.beginLoad(pluginId)
        try {
            instance.load(appCtx)
        } finally {
            // endLoad always executes next
        }
        val (apis, extractors) = PluginRegistrationBridge.endLoad(pluginId)
        apis.forEach { api ->
            runCatching { api.init() }
            APIHolder.addPluginMapping(api)
        }

        loaded[pluginId] = LoadedPluginEntry(
            pluginId = pluginId,
            cs3Path = cs3File.absolutePath,
            jarPath = jarFile.absolutePath,
            classLoader = loader,
            pluginInstance = instance,
            apis = apis,
            extractors = extractors
        )

        val apiArr = JSONArray()
        for (api in apis) {
            val pages = JSONArray()
            for (mp in api.mainPage) {
                pages.put(JSONObject().apply {
                    put("name", mp.name)
                    put("data", mp.data)
                    put("horizontalImages", mp.horizontalImages)
                })
            }
            apiArr.put(JSONObject().apply {
                put("name", api.name)
                put("mainUrl", api.mainUrl)
                put("lang", api.lang)
                put("hasMainPage", api.hasMainPage || api.mainPage.any { it.name.isNotBlank() || it.data.isNotBlank() })
                put("supportedTypes", JSONArray(api.supportedTypes.map { it.name }))
                put("mainPage", pages)
            })
        }

        return JSONObject().apply {
            put("ok", true)
            put("pluginId", pluginId)
            put("jarPath", jarFile.absolutePath)
            put("apis", apiArr)
            put("extractorCount", extractors.size)
        }
    }

    private fun handleUnload(pluginId: String): JSONObject {
        val prev = loaded.remove(pluginId)
        if (prev != null) {
            prev.apis.forEach { APIHolder.removePluginMapping(it) }
            runCatching { prev.pluginInstance.beforeUnload() }
            runCatching { prev.classLoader.close() }
        }
        PluginRegistrationBridge.unregisterOwner(pluginId)
        return JSONObject().put("ok", true)
    }

    private fun resolveApi(req: JSONObject): MainAPI {
        val pluginId = req.getString("pluginId").trim()
        val entry = loaded[pluginId] ?: throw IllegalStateException("CS3 plugin not loaded: $pluginId")
        val preferred = req.optString("apiName", "").trim()
        return if (preferred.isNotEmpty()) {
            entry.apis.firstOrNull { it.name.equals(preferred, ignoreCase = true) } ?: entry.apis.first()
        } else {
            entry.apis.firstOrNull() ?: throw IllegalStateException("Plugin $pluginId registered no MainAPI")
        }
    }

    private fun handleGetMainPage(req: JSONObject): JSONObject {
        val api = resolveApi(req)
        val page = req.optInt("page", 1).coerceAtLeast(1)
        val requestData = req.optString("requestData", "").ifBlank { api.mainPage.firstOrNull()?.data.orEmpty() }
        val requestName = req.optString("requestName", "").ifBlank { api.mainPage.firstOrNull()?.name.orEmpty() }
        val horizontal = req.optBoolean("horizontalImages", api.mainPage.firstOrNull()?.horizontalImages ?: false)

        val response = runBlocking {
            val ceilingMs = (api.getMainPageTimeoutMs ?: 14_000L).coerceAtMost(16_000L)
            withTimeoutOrNull(ceilingMs) {
                api.getMainPage(page, MainPageRequest(requestName, requestData, horizontal))
            }
        }

        val sections = JSONArray()
        val itemsFlat = JSONArray()
        if (response != null) {
            for (hl in response.items) {
                val listArr = JSONArray()
                for (sr in hl.list) {
                    val j = serializeSearchResponse(sr)
                    listArr.put(j)
                    itemsFlat.put(j)
                }
                sections.put(JSONObject().apply {
                    put("name", hl.name)
                    put("isHorizontal", hl.isHorizontalImages)
                    put("items", listArr)
                })
            }
        }

        return JSONObject().apply {
            put("ok", true)
            put("hasNext", response?.hasNext ?: false)
            put("sections", sections)
            put("items", itemsFlat)
        }
    }

    private fun handleSearch(req: JSONObject): JSONObject {
        val pluginId = req.getString("pluginId").trim()
        val entry = loaded[pluginId] ?: throw IllegalStateException("CS3 plugin not loaded: $pluginId")
        val query = req.getString("query").trim()
        val out = JSONArray()
        val seen = HashSet<String>()

        runBlocking {
            coroutineScope {
                val resultsByApi = entry.apis.map { api ->
                    async {
                        val ceilingMs = (api.searchTimeoutMs ?: 12_000L).coerceAtMost(14_000L)
                        withTimeoutOrNull(ceilingMs) {
                            val direct = runCatching { api.search(query) }.getOrNull()
                            if (!direct.isNullOrEmpty()) direct
                            else runCatching { api.search(query, 1)?.items }.getOrNull().orEmpty()
                        }.orEmpty()
                    }
                }.awaitAll()
                for (hits in resultsByApi) {
                    for (sr in hits) {
                        if (seen.add(sr.url)) {
                            out.put(serializeSearchResponse(sr))
                        }
                    }
                }
            }
        }

        return JSONObject().apply {
            put("ok", true)
            put("items", out)
        }
    }

    private fun handleLoadDetail(req: JSONObject): JSONObject {
        val pluginId = req.getString("pluginId").trim()
        val entry = loaded[pluginId] ?: throw IllegalStateException("CS3 plugin not loaded: $pluginId")
        val url = req.getString("url").trim()
        val apiNameHint = req.optString("apiName", "").trim()

        val api = if (apiNameHint.isNotEmpty()) {
            entry.apis.firstOrNull { it.name.equals(apiNameHint, ignoreCase = true) } ?: entry.apis.first()
        } else {
            entry.apis.firstOrNull { url.startsWith(it.mainUrl, ignoreCase = true) } ?: entry.apis.first()
        }

        val resp = runBlocking {
            withTimeoutOrNull(api.loadTimeoutMs ?: 25_000L) { api.load(url) }
        } ?: return JSONObject().put("ok", false).put("error", "load() returned null for $url")

        val episodesArr = JSONArray()
        val dubStatuses = linkedSetOf<String>()
        var directMovieDataUrl: String? = null

        when (resp) {
            is MovieLoadResponse -> {
                directMovieDataUrl = resp.dataUrl
            }
            is TvSeriesLoadResponse -> {
                dubStatuses += "None"
                for (ep in resp.episodes) {
                    episodesArr.put(serializeEpisode(ep, "None"))
                }
            }
            is AnimeLoadResponse -> {
                for ((dub, eps) in resp.episodes) {
                    val dName = dub.name
                    dubStatuses += dName
                    for (ep in eps) {
                        episodesArr.put(serializeEpisode(ep, dName))
                    }
                }
            }
            is LiveStreamLoadResponse -> {
                directMovieDataUrl = resp.dataUrl
            }
            is TorrentLoadResponse -> {
                directMovieDataUrl = resp.torrent ?: resp.magnet
            }
        }

        val recsArr = JSONArray()
        resp.recommendations?.forEach { recsArr.put(serializeSearchResponse(it)) }

        val tmdbHint = resp.syncData[com.lagradost.cloudstream3.syncproviders.SyncIdName.Tmdb.name]
            ?.toIntOrNull()
        val imdbHint = resp.syncData[com.lagradost.cloudstream3.syncproviders.SyncIdName.Imdb.name]

        val detail = JSONObject().apply {
            put("title", resp.name)
            put("url", resp.url)
            put("apiName", resp.apiName)
            put("type", mapTvType(resp.type))
            put("posterUrl", resp.posterUrl ?: "")
            put("backdropUrl", resp.backgroundPosterUrl ?: resp.posterUrl ?: "")
            put("year", resp.year ?: JSONObject.NULL)
            put("plot", resp.plot ?: "")
            put("rating", resp.score?.toDouble(10) ?: JSONObject.NULL)
            put("duration", resp.duration ?: JSONObject.NULL)
            put("tags", JSONArray(resp.tags ?: emptyList<String>()))
            put("dubStatuses", JSONArray(dubStatuses.toList()))
            put("episodes", episodesArr)
            put("recommendations", recsArr)
            put("directMovieDataUrl", directMovieDataUrl ?: JSONObject.NULL)
            put("tmdbIdHint", tmdbHint ?: JSONObject.NULL)
            put("imdbIdHint", imdbHint ?: JSONObject.NULL)
        }

        return JSONObject().put("ok", true).put("detail", detail)
    }

    private fun handleLoadLinks(req: JSONObject): JSONObject {
        val pluginId = req.getString("pluginId").trim()
        val entry = loaded[pluginId] ?: throw IllegalStateException("CS3 plugin not loaded: $pluginId")
        val data = req.getString("data").trim()
        val apiNameHint = req.optString("apiName", "").trim()
        val api = if (apiNameHint.isNotEmpty()) {
            entry.apis.firstOrNull { it.name.equals(apiNameHint, ignoreCase = true) } ?: entry.apis.first()
        } else {
            entry.apis.first()
        }

        val rawLinks = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val rawSubs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())

        val success = runBlocking {
            withTimeoutOrNull(api.loadLinksTimeoutMs ?: 30_000L) {
                api.loadLinks(
                    data = data,
                    isCasting = false,
                    subtitleCallback = { sub -> rawSubs.add(sub) },
                    callback = { link -> rawLinks.add(link) }
                )
            } ?: false
        }

        // If loadLinks yielded embed URLs alongside direct streams, or data itself is an embed URL,
        // give plugin-registered Extractors a chance cleanly if rawLinks are empty or non-direct.
        if (rawLinks.isEmpty() && (data.startsWith("http://") || data.startsWith("https://"))) {
            runBlocking {
                withTimeoutOrNull(15_000L) {
                    loadExtractor(data, api.mainUrl, { s -> rawSubs.add(s) }, { l -> rawLinks.add(l) })
                }
            }
        }

        val streamsArr = JSONArray()
        val seenUrls = HashSet<String>()
        for (link in rawLinks.sortedByDescending { it.quality }) {
            if (!seenUrls.add(link.url)) continue
            val headers = JSONObject()
            if (link.referer.isNotBlank()) headers.put("Referer", link.referer)
            for ((k, v) in link.headers) headers.put(k, v)
            val qLabel = when {
                link.quality >= 2160 -> "2160p"
                link.quality >= 1440 -> "1440p"
                link.quality >= 1080 -> "1080p"
                link.quality >= 720 -> "720p"
                link.quality >= 480 -> "480p"
                link.quality >= 360 -> "360p"
                else -> if (link.name.isNotBlank()) link.name else "Auto"
            }
            streamsArr.put(JSONObject().apply {
                put("url", link.url)
                put("source", link.source)
                put("name", link.name)
                put("quality", qLabel)
                put("qualityNum", link.quality)
                put("type", if (link.isM3u8) "m3u8" else if (link.isDash) "dash" else "video")
                put("referer", link.referer)
                put("headers", headers)
            })
        }

        val subsArr = JSONArray()
        val seenSubUrls = HashSet<String>()
        for (sub in rawSubs) {
            if (!seenSubUrls.add(sub.url)) continue
            subsArr.put(JSONObject().apply {
                put("lang", sub.lang)
                put("label", sub.lang)
                put("url", sub.url)
            })
        }

        return JSONObject().apply {
            put("ok", true)
            put("success", success || streamsArr.length() > 0)
            put("streams", streamsArr)
            put("subtitles", subsArr)
        }
    }

    private fun serializeSearchResponse(sr: SearchResponse): JSONObject {
        val year = when (sr) {
            is MovieSearchResponse -> sr.year
            is TvSeriesSearchResponse -> sr.year
            is AnimeSearchResponse -> sr.year
            else -> null
        }
        val epCount = when (sr) {
            is TvSeriesSearchResponse -> sr.episodes
            is AnimeSearchResponse -> sr.episodes?.values?.maxOrNull()
            else -> null
        }
        return JSONObject().apply {
            put("title", sr.name)
            put("url", sr.url)
            put("apiName", sr.apiName)
            put("type", mapTvType(sr.type))
            put("posterUrl", sr.posterUrl ?: "")
            put("year", year ?: JSONObject.NULL)
            put("quality", sr.quality?.name ?: "")
            put("score", sr.score?.let { String.format(Locale.US, "%.1f", it.toDouble(10)) } ?: JSONObject.NULL)
            put("episodes", epCount ?: JSONObject.NULL)
        }
    }

    private fun serializeEpisode(ep: Episode, dubStatus: String): JSONObject {
        return JSONObject().apply {
            put("season", ep.season ?: 1)
            put("episode", ep.episode ?: 1)
            put("name", ep.name ?: "Episode ${ep.episode ?: 1}")
            put("overview", ep.description ?: "")
            put("posterUrl", ep.posterUrl ?: "")
            put("runtime", ep.runTime ?: JSONObject.NULL)
            put("data", ep.data)
            put("dubStatus", dubStatus)
        }
    }

    private fun mapTvType(t: TvType?): String = when (t) {
        TvType.TvSeries, TvType.AsianDrama, TvType.Cartoon, TvType.Documentary -> "tv"
        TvType.Anime, TvType.AnimeMovie, TvType.OVA -> "anime"
        TvType.Live -> "live"
        else -> "movie"
    }

    private fun readManifestEntryClass(cs3File: File): String? {
        return ZipFile(cs3File).use { zip ->
            val entry = zip.getEntry("manifest.json") ?: return null
            val raw = zip.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            JSONObject(raw).optString("pluginClassName").trim().takeIf { it.isNotBlank() }
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            var r: Int
            while (input.read(buf).also { r = it } != -1) {
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun formatError(t: Throwable): String {
        val chain = generateSequence(t) { it.cause }
            .mapNotNull { it.message?.takeIf { m -> m.isNotBlank() } ?: it.javaClass.simpleName }
            .distinct()
            .take(3)
            .joinToString(": ")
        return chain.ifBlank { t.javaClass.simpleName }
    }
}
