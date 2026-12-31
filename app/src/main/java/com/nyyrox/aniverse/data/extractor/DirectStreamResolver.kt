package com.nyyrox.aniverse.data.extractor

import com.nyyrox.aniverse.data.mapping.AnimeMappingRepository

import android.net.Uri
import com.nyyrox.aniverse.data.Provider
import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class StreamServerOption(
    val serverId: String,
    val serverName: String,
    val streamUrl: String,
    val isHls: Boolean = true,
    val headers: Map<String, String> = emptyMap()
)

data class DirectStreamResult(
    val serverId: String,
    val serverName: String,
    val streamUrl: String,
    val isHls: Boolean = true,
    val audio: String = "sub", // "sub" or "dub"
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val introSkip: SkipInterval? = null,
    val outroSkip: SkipInterval? = null,
    val isDirect: Boolean = true,
    val availableServers: List<StreamServerOption> = emptyList()
)

data class EpisodeAudioAvailability(
    val hasSub: Boolean = true,
    val hasDub: Boolean = false,
    val hasAcdn: Boolean = false
)

enum class ServerType {
    ACDN,
    FLIXCLOUD,
    FLIXCLOUD_2,
    VIDSTREAM,
    MEGAPLAY
}

data class PriorityStreamResult(
    val serverType: ServerType,
    val provider: Provider,
    val result: DirectStreamResult
)

object DirectStreamResolver {
    private val audioAvailabilityCache = ConcurrentHashMap<String, EpisodeAudioAvailability>()
    private val ANIVEXA_WORKER_BASE: String
        get() = com.nyyrox.aniverse.data.config.DynamicConfigManager.getWorkerUrl(
            "zenkai_stream_proxy",
            "https://zenkai-stream-proxy.ammhfoo.workers.dev"
        )
    private const val ANIVEXA_VERCEL_FALLBACK = "https://aniversee.vercel.app/api/anivexa"

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val client by lazy {
        com.nyyrox.aniverse.player.ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val directStreamCache = ConcurrentHashMap<String, DirectStreamResult>()
    private val availableProvidersCache = ConcurrentHashMap<String, List<Provider>>()

    fun clearDirectStreamCache(providerId: String? = null, anilistId: Int? = null, episode: Int? = null, audio: String? = null) {
        if (providerId != null && anilistId != null && episode != null && audio != null) {
            directStreamCache.remove("$providerId:$anilistId:$episode:$audio")
        } else if (anilistId != null && episode != null) {
            val prefix = ":$anilistId:$episode:"
            directStreamCache.keys.removeIf { it.contains(prefix) }
        } else {
            directStreamCache.clear()
        }
        if (anilistId != null && episode != null) {
            AnikotoResolver.clearStreamCache(anilistId, episode)
            ReAnimeResolver.clearStreamCache(anilistId, episode)
        }
    }

    fun getCachedAudioAvailability(anilistId: Int, episode: Int): EpisodeAudioAvailability? {
        return audioAvailabilityCache["$anilistId:$episode"]
    }

    /**
     * Dynamically fetches only the providers that have active episodes for this anime and audio category.
     * Supports audioMode: "sub", "dub", or "multi".
     */
    suspend fun checkEpisodeAudioAvailability(
        anilistId: Int,
        episode: Int = 1,
        animeTitle: String = ""
    ): EpisodeAudioAvailability = withContext(Dispatchers.IO) {
        val cacheKey = "$anilistId:$episode"
        audioAvailabilityCache[cacheKey]?.let { return@withContext it }

        if (anilistId > 0 && !AnimeMappingRepository.isMapped(anilistId)) {
            AnimeMappingRepository.ensureMapped(anilistId)
        }
        val isAcdnMapped = anilistId > 0 && AnimeMappingRepository.isMapped(anilistId)
        var hasSub = true
        var hasDub = true // Default to true so users aren't locked out of Dub/Sub on network hiccups
        var verifiedResponse = false

        // 1. Direct check: ReAnime Flix API (fastest, directly checks FlixCloud & MegaPlay for dub/sub)
        if (anilistId > 0) {
            try {
                val flixReq = Request.Builder()
                    .url("https://reanime.to/api/flix/$anilistId/$episode")
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Referer", "https://reanime.to/")
                    .addHeader("Accept", "application/json")
                    .build()
                client.newCall(flixReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val root = JSONObject(resp.body.string())
                        val servers = root.optJSONArray("servers")
                        if (servers != null && servers.length() > 0) {
                            verifiedResponse = true
                            var foundDub = isAcdnMapped
                            var foundSub = false
                            for (i in 0 until servers.length()) {
                                val s = servers.optJSONObject(i) ?: continue
                                val dt = s.optString("dataType").lowercase()
                                val id = s.optString("\$id").lowercase()
                                val sName = s.optString("serverName").lowercase()
                                if (dt.contains("dub") || id.contains("dub") || sName.contains("dub")) foundDub = true
                                if (dt.contains("sub") || dt.contains("raw") || id.contains("sub") || sName.contains("sub")) foundSub = true
                            }
                            hasDub = foundDub
                            hasSub = foundSub || !foundDub
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback check: Query worker for episode providers if still not verified and not mapped
        if (!verifiedResponse && !isAcdnMapped && anilistId > 0) {
            try {
                val req = Request.Builder()
                    .url("$ANIVEXA_WORKER_BASE/episodes/$anilistId")
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Accept", "application/json")
                    .build()

                kotlinx.coroutines.withTimeoutOrNull(2500L) {
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = JSONObject(resp.body.string())
                            val provObj = json.optJSONObject("providers")
                            if (provObj != null) {
                                verifiedResponse = true
                                var foundDub = false
                                var foundSub = false
                                val keys = provObj.keys()
                                while (keys.hasNext()) {
                                    val provKey = keys.next()
                                    val data = provObj.optJSONObject(provKey) ?: continue
                                    val dubEps = data.optJSONArray("dub")
                                    if (dubEps != null && (0 until dubEps.length()).any { idx ->
                                        val epItem = dubEps.optJSONObject(idx)
                                        val num = epItem?.optInt("number", idx + 1) ?: (idx + 1)
                                        num == episode || dubEps.length() >= episode
                                    }) {
                                        foundDub = true
                                    }
                                    val subEps = data.optJSONArray("sub")
                                    if (subEps != null && (0 until subEps.length()).any { idx ->
                                        val epItem = subEps.optJSONObject(idx)
                                        val num = epItem?.optInt("number", idx + 1) ?: (idx + 1)
                                        num == episode || subEps.length() >= episode
                                    }) {
                                        foundSub = true
                                    }
                                }
                                hasDub = foundDub
                                hasSub = foundSub || !foundDub
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        val result = EpisodeAudioAvailability(
            hasSub = hasSub,
            hasDub = hasDub || isAcdnMapped,
            hasAcdn = isAcdnMapped
        )
        if (verifiedResponse || isAcdnMapped) {
            audioAvailabilityCache[cacheKey] = result
        }
        result
    }

    /**
     * Dynamically fetches only the providers that have active episodes for this anime and audio category.
     * Supports audioMode: "sub", "dub", or "multi".
     */
    suspend fun getAvailableDirectProviders(
        anilistId: Int,
        audioMode: String, // "sub" or "dub"
        episode: Int = 1
    ): List<Provider> = withContext(Dispatchers.IO) {
        val targetAudio = if (audioMode.equals("dub", ignoreCase = true)) "dub" else "sub"
        val cacheKey = "$anilistId:$targetAudio:$episode"
        availableProvidersCache[cacheKey]?.let { return@withContext it }

        val dynamicList = mutableListOf<Provider>()
        val isMapped = anilistId > 0 && AnimeMappingRepository.isMapped(anilistId)

        try {
            val req = Request.Builder()
                .url("$ANIVEXA_WORKER_BASE/episodes/$anilistId")
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Accept", "application/json")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body.string()
                    val json = JSONObject(body)
                    val provObj = json.optJSONObject("providers")
                    if (provObj != null) {
                        val keys = provObj.keys()
                        while (keys.hasNext()) {
                            val provKey = keys.next()
                            val data = provObj.optJSONObject(provKey) ?: continue

                            val eps = data.optJSONArray(targetAudio)
                            val hasEpisode = if (eps != null) {
                                (0 until eps.length()).any { idx ->
                                    val epItem = eps.optJSONObject(idx)
                                    val num = epItem?.optInt("number", idx + 1) ?: (idx + 1)
                                    num == episode || eps.length() >= episode
                                }
                            } else false

                            if (hasEpisode) {
                                val prov = createProviderForDirectKey(provKey, targetAudio, anilistId)
                                if (prov != null) {
                                    dynamicList.add(prov)
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {}

        val defaultList = getDefaultDirectProviders(targetAudio, anilistId)
        val combined = if (dynamicList.isNotEmpty()) {
            val dynamicIds = dynamicList.map { it.id }.toSet()
            dynamicList + defaultList.filter { it.id !in dynamicIds }
        } else {
            defaultList
        }

        val filtered = if (!isMapped) {
            combined.filter { !it.id.contains("animesalt") && !it.id.contains("acdn") }
        } else {
            combined
        }

        val result = filtered.distinctBy { it.id }.sortedBy { prov ->
            val id = prov.id.lowercase()
            when {
                id.contains("flixcloud-2") || id.contains("flixcloud2") -> 1
                id.contains("flixcloud") || id.startsWith("hd-1") -> 0
                id.contains("megaplay") || id.startsWith("hd-2") -> 2
                id.contains("vidstream") || id.startsWith("hd-3") -> 3
                id.contains("animesalt") || id.contains("acdn") -> 4
                else -> 5
            }
        }

        availableProvidersCache[cacheKey] = result
        result
    }

    suspend fun getAvailableDirectProviders(
        anilistId: Int,
        isDub: Boolean,
        episode: Int = 1
    ): List<Provider> = getAvailableDirectProviders(anilistId, if (isDub) "dub" else "sub", episode)

    fun createProviderForDirectKey(key: String, audio: String, anilistId: Int = 0): Provider? {
        val normalized = key.lowercase()
        return when {
            normalized == "flixcloud-2" || normalized == "flixcloud2" ->
                Provider("flixcloud-2-$audio", "FlixCloud 2", "https://reanime.to", "HD", isDirectStream = true)
            normalized == "flixcloud" || normalized == "reanime" || normalized == "hd1" || normalized == "hd-1" ->
                Provider("flixcloud-$audio", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true)
            normalized == "megaplay" || normalized == "anikoto" || normalized == "hd2" || normalized == "hd-2" ->
                Provider("megaplay-direct-$audio", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true)
            normalized == "vidstream" || normalized == "hd3" || normalized == "hd-3" ->
                Provider("vidstream-direct-$audio", "Vidstream", "https://anikoto.to", "HD", isDirectStream = true)
            normalized.contains("animesalt") || normalized.contains("acdn") || normalized.contains("salt") ->
                if (anilistId > 0 && AnimeMappingRepository.isMapped(anilistId)) {
                    Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
                } else null
            else -> null
        }
    }

    fun getDefaultDirectProviders(audioMode: String, anilistId: Int = 0): List<Provider> {
        val audio = if (audioMode.equals("dub", ignoreCase = true)) "dub" else "sub"
        val list = mutableListOf<Provider>()
        if (anilistId > 0 && AnimeMappingRepository.isMapped(anilistId)) {
            list.add(Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true))
        }
        list.add(Provider("flixcloud-$audio", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true))
        list.add(Provider("flixcloud-2-$audio", "FlixCloud 2", "https://reanime.to", "HD", isDirectStream = true))
        list.add(Provider("vidstream-direct-$audio", "Vidstream", "https://anikoto.to", "HD", isDirectStream = true))
        list.add(Provider("megaplay-direct-$audio", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true))
        return list
    }

    fun getDefaultDirectProviders(isDub: Boolean): List<Provider> = getDefaultDirectProviders(if (isDub) "dub" else "sub")

    /**
     * Resolves a direct playable stream for the given AniList ID, episode, provider ID, and audio category.
     * Routes directly through client-side FlixCloud, MegaPlay (non-tcdn to bypass ISP blocks), Vidstream, and AnimeSalt (ACDN).
     */
    suspend fun resolveDirectStream(
        anilistId: Int,
        episode: Int,
        providerId: String,
        isDub: Boolean,
        animeTitle: String = ""
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        val audio = if (isDub) "dub" else "sub"
        val cacheKey = "$providerId:$anilistId:$episode:$audio"
        val cached = directStreamCache[cacheKey]
        if (cached != null) {
            if (!cached.streamUrl.contains("slopnet")) {
                return@withContext cached
            } else {
                directStreamCache.remove(cacheKey)
            }
        }

        val normId = providerId.lowercase()
        val isAnimeSalt = normId.contains("animesalt") || normId.contains("acdn") || normId.contains("salt")
        if (isAnimeSalt && (anilistId <= 0 || !AnimeMappingRepository.isMapped(anilistId))) {
            // Unmapped in anime-mapping.json -> ACDN stream unavailable
            return@withContext null
        }

        // For ACDN / AnimeSalt, always extract on the client device so ravok.buzz MD5 token matches the device's IP!
        if (isAnimeSalt) {
            val localAcdn = resolveAnimeSaltDirect(anilistId, episode, animeTitle)
            if (localAcdn != null && localAcdn.streamUrl.isNotBlank()) {
                directStreamCache[cacheKey] = localAcdn
                return@withContext localAcdn
            }
        }

        val isVidstream = normId.contains("vidstream") || normId.contains("hd-3") || normId.contains("hd3")
        val isMegaPlay = normId.contains("megaplay") || (normId.contains("anikoto") && !normId.contains("vidstream")) || normId.contains("hd-2") || normId.contains("hd2")
        val isFlixCloud2 = normId.contains("flixcloud-2") || normId.contains("flixcloud2") || normId.contains("flixcloud 2")
        val isFlixCloud1 = !isFlixCloud2 && (normId.contains("flixcloud") || normId.contains("reanime") || normId.contains("hd-1") || normId.contains("hd1"))
        val isFlixCloud = isFlixCloud1 || isFlixCloud2
        val preferredFlixName = if (isFlixCloud2) "FlixCloud 2" else "FlixCloud 1"
        val flixServerId = if (isFlixCloud2) "flixcloud-2-$audio" else "flixcloud-$audio"

        // For FlixCloud, resolve on the client device first (matches CSX & avoids worker IP mismatch)
        if (isFlixCloud) {
            val localFlix = ReAnimeResolver.resolveStream(anilistId, episode, audio, animeTitle, preferredServer = preferredFlixName)
            if (localFlix != null && localFlix.streamUrl.isNotBlank()) {
                val tagged = localFlix.copy(serverId = flixServerId, serverName = preferredFlixName, audio = audio)
                directStreamCache[cacheKey] = tagged
                return@withContext tagged
            }
        }

        // Fast-path: query the official web backend to resolve HLS quickly with local APK proxying
        try {
            val backendResult = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                ZenkaiBackendResolver.fetchStream(anilistId, episode, providerId, isDub, animeTitle)
            }
            if (backendResult != null && backendResult.streamUrl.isNotBlank()) {
                directStreamCache[cacheKey] = backendResult
                return@withContext backendResult
            }
        } catch (_: Exception) {}

        val result = when {
            isAnimeSalt -> {
                resolveAnimeSaltDirect(anilistId, episode, animeTitle)
            }
            isVidstream -> {
                // Vidstream: Anikoto / MegaPlay vidstream server
                AnikotoResolver.resolveStream(anilistId, episode, audio, animeTitle, server = "vidstream")
                    ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, audio, server = "vidstream")
            }
            isMegaPlay -> {
                // MegaPlay: uses bcdn/default to bypass regional ISP blocks on TikTokCDN
                AnikotoResolver.resolveStream(anilistId, episode, audio, animeTitle, server = "bcdn")
                    ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, audio, server = "bcdn")
                    ?: AnikotoResolver.resolveStream(anilistId, episode, audio, animeTitle, server = "vidstream")
            }
            isFlixCloud -> {
                // FlixCloud: client-side retry including sub track if dub wasn't labeled explicitly
                ReAnimeResolver.resolveStream(anilistId, episode, audio, animeTitle, preferredServer = preferredFlixName)
                    ?: if (isDub) ReAnimeResolver.resolveStream(anilistId, episode, "sub", animeTitle, preferredServer = preferredFlixName) else null
            }
            else -> {
                // Default fallback
                AnikotoResolver.resolveStream(anilistId, episode, audio, animeTitle, server = "bcdn")
                    ?: AnikotoResolver.resolveStream(anilistId, episode, audio, animeTitle, server = "vidstream")
            }
        }

        val targetServerName = when {
            isAnimeSalt -> "ACDN"
            isFlixCloud -> preferredFlixName
            isMegaPlay -> "MegaPlay"
            isVidstream -> "Vidstream"
            else -> result?.serverName ?: "Direct HD"
        }
        val targetServerId = when {
            isAnimeSalt -> "animesalt-direct-dub"
            isFlixCloud -> flixServerId
            isMegaPlay -> "megaplay-direct-$audio"
            isVidstream -> "vidstream-direct-$audio"
            else -> result?.serverId ?: providerId
        }

        val taggedResult = result?.copy(
            serverId = targetServerId,
            serverName = targetServerName,
            audio = audio
        )

        if (taggedResult != null) {
            directStreamCache[cacheKey] = taggedResult
        }
        taggedResult
    }

    /**
     * Priority order stream resolver:
     * 1st: ACDN (if anime mapping json has the anime mapped, then try that; else fallback to FlixCloud)
     * 2nd: FlixCloud (if not available on acdn / not in mapping json, switch to FlixCloud)
     * 3rd: VidStream (if not available on FlixCloud, switch to Vidstream)
     * 4th: MegaPlay (then on MegaPlay)
     */
    suspend fun resolvePriorityStream(
        anilistId: Int,
        episode: Int,
        isDub: Boolean = false,
        animeTitle: String = "",
        preferredServer: ServerType? = null
    ): PriorityStreamResult? = withContext(Dispatchers.IO) {
        val targetAudio = if (isDub) "dub" else "sub"
        if (anilistId > 0 && !AnimeMappingRepository.isMapped(anilistId) &&
            (preferredServer == null || preferredServer == ServerType.ACDN)
        ) {
            runCatching { AnimeMappingRepository.ensureMapped(anilistId) }
        }
        val isMapped = anilistId > 0 && AnimeMappingRepository.isMapped(anilistId)

        // When a specific server is targeted (e.g. manual server selection or switching audio)
        if (preferredServer != null) {
            // For ACDN, always resolve directly on the device using native Kotlin extractor!
            if (preferredServer == ServerType.ACDN) {
                if (isMapped) {
                    val acdn = resolveAnimeSaltDirect(anilistId, episode, animeTitle)
                    if (acdn != null && acdn.streamUrl.isNotBlank()) {
                        val prov = Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
                        return@withContext PriorityStreamResult(ServerType.ACDN, prov, acdn)
                    }
                }
                return@withContext null
            }

            val serverKey = when (preferredServer) {
                ServerType.ACDN -> "acdn"
                ServerType.FLIXCLOUD -> "flixcloud"
                ServerType.FLIXCLOUD_2 -> "flixcloud-2"
                ServerType.VIDSTREAM -> "vidstream"
                ServerType.MEGAPLAY -> "megaplay"
            }
            if (preferredServer == ServerType.FLIXCLOUD || preferredServer == ServerType.FLIXCLOUD_2) {
                val isFlix2 = preferredServer == ServerType.FLIXCLOUD_2
                val flixLabel = if (isFlix2) "FlixCloud 2" else "FlixCloud 1"
                val flixId = if (isFlix2) "flixcloud-2-$targetAudio" else "flixcloud-$targetAudio"
                val localFlix = ReAnimeResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, preferredServer = flixLabel)
                if (localFlix != null && localFlix.streamUrl.isNotBlank()) {
                    val prov = Provider(flixId, flixLabel, "https://reanime.to", "HD", isDirectStream = true)
                    return@withContext PriorityStreamResult(preferredServer, prov, localFlix)
                }
            }
            try {
                val backendRes = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                    ZenkaiBackendResolver.fetchStream(anilistId, episode, serverKey, isDub, animeTitle)
                }
                if (backendRes != null && backendRes.streamUrl.isNotBlank()) {
                    val prov = Provider(backendRes.serverId, backendRes.serverName, "https://zenkaii.pages.dev", "HD", isDirectStream = true)
                    return@withContext PriorityStreamResult(preferredServer, prov, backendRes)
                }
            } catch (_: Exception) {}

            when (preferredServer) {
                ServerType.ACDN -> {
                    if (isMapped) {
                        val acdn = resolveAnimeSaltDirect(anilistId, episode, animeTitle)
                        if (acdn != null && acdn.streamUrl.isNotBlank()) {
                            val prov = Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
                            return@withContext PriorityStreamResult(ServerType.ACDN, prov, acdn)
                        }
                    }
                }
                ServerType.FLIXCLOUD, ServerType.FLIXCLOUD_2 -> {
                    val isFlix2 = preferredServer == ServerType.FLIXCLOUD_2
                    val flixLabel = if (isFlix2) "FlixCloud 2" else "FlixCloud 1"
                    val flixId = if (isFlix2) "flixcloud-2-$targetAudio" else "flixcloud-$targetAudio"
                    val flix = ReAnimeResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, preferredServer = flixLabel)
                        ?: if (isDub) ReAnimeResolver.resolveStream(anilistId, episode, "sub", animeTitle, preferredServer = flixLabel) else null
                    if (flix != null && flix.streamUrl.isNotBlank()) {
                        val prov = Provider(flixId, flixLabel, "https://reanime.to", "HD", isDirectStream = true)
                        return@withContext PriorityStreamResult(preferredServer, prov, flix)
                    }
                }
                ServerType.VIDSTREAM -> {
                    val vid = AnikotoResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, server = "vidstream")
                        ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, targetAudio, server = "vidstream")
                        ?: if (isDub) {
                            AnikotoResolver.resolveStream(anilistId, episode, "sub", animeTitle, server = "vidstream")
                                ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, "sub", server = "vidstream")
                        } else null
                    if (vid != null && vid.streamUrl.isNotBlank()) {
                        val prov = Provider("vidstream-direct-$targetAudio", "Vidstream", "https://anikoto.to", "HD", isDirectStream = true)
                        return@withContext PriorityStreamResult(ServerType.VIDSTREAM, prov, vid)
                    }
                }
                ServerType.MEGAPLAY -> {
                    val mega = AnikotoResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, server = "bcdn")
                        ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, targetAudio, server = "bcdn")
                        ?: if (isDub) {
                            AnikotoResolver.resolveStream(anilistId, episode, "sub", animeTitle, server = "bcdn")
                                ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, "sub", server = "bcdn")
                        } else null
                    if (mega != null && mega.streamUrl.isNotBlank()) {
                        val prov = Provider("megaplay-direct-$targetAudio", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true)
                        return@withContext PriorityStreamResult(ServerType.MEGAPLAY, prov, mega)
                    }
                }
            }
            // User explicitly requested this server; do NOT fall through to ACDN!
            return@withContext null
        }

        // 1st: ACDN direct on-device (when mapped in anime-mapping.json) — zero proxy / no worker dependency
        if (isMapped) {
            try {
                val acdn = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    resolveAnimeSaltDirect(anilistId, episode, animeTitle)
                }
                if (acdn != null && acdn.streamUrl.isNotBlank()) {
                    val prov = Provider("animesalt-direct-dub", "ACDN", "https://animesalt.cx", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
                    return@withContext PriorityStreamResult(ServerType.ACDN, prov, acdn)
                }
            } catch (_: Exception) {}
        }

        val prefAudioLang = runCatching {
            com.nyyrox.aniverse.util.ZenkaiLocaleManager.currentLanguageCode
        }.getOrDefault("").lowercase()
        val isHindiOrRegional = isDub || prefAudioLang in setOf(
            "hi", "hindi", "ta", "tamil", "te", "telugu", "ml", "malayalam", "kn", "kannada", "bn", "bengali", "mr", "marathi"
        )

        // Hindi & Regional priority: #1 ACDN -> #2 MovieBox -> #3 MegaPlay -> FlixCloud fallback
        if (isHindiOrRegional) {
            try {
                val tmdbTarget = kotlinx.coroutines.withTimeoutOrNull(4_500L) {
                    com.nyyrox.aniverse.data.movie.MovieRepository.resolveAnimeTmdbTarget(anilistId, episode, animeTitle)
                }
                if (tmdbTarget != null && tmdbTarget.tmdbId > 0) {
                    val mbRes = kotlinx.coroutines.withTimeoutOrNull(7_000L) {
                        com.nyyrox.aniverse.data.movie.MovieRepository.fetchMovieStream(
                            id = tmdbTarget.tmdbId,
                            type = tmdbTarget.tmdbType,
                            season = tmdbTarget.season,
                            episode = tmdbTarget.episode,
                            title = animeTitle,
                            imdbId = tmdbTarget.imdbId,
                            serverId = "moviebox"
                        )
                    }
                    val mbStream = mbRes?.streams?.firstOrNull { !it.isDownloadOnly && it.streamUrl.isNotBlank() }
                    if (mbRes != null && mbRes.success && mbStream != null) {
                        val prov = Provider("moviebox-regional", "MovieBox (Regional)", "https://moviebox.ng", "Multi-Audio", isDirectStream = true, isMultiAudio = true)
                        val ds = DirectStreamResult(
                            serverId = "moviebox-regional",
                            serverName = "MovieBox",
                            streamUrl = mbStream.streamUrl,
                            isHls = mbStream.format.equals("hls", true) || mbStream.streamUrl.contains(".m3u8", true),
                            audio = targetAudio,
                            headers = mbStream.headers,
                            subtitles = mbRes.subtitles.map { s ->
                                com.nyyrox.aniverse.data.subtitles.SubtitleTrack(
                                    id = s.id,
                                    label = s.label,
                                    language = s.language,
                                    url = s.url,
                                    source = "MovieBox"
                                )
                            },
                            isDirect = true
                        )
                        return@withContext PriorityStreamResult(ServerType.MEGAPLAY, prov, ds)
                    }
                }
            } catch (_: Exception) {}

            try {
                val mega = AnikotoResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, server = "bcdn")
                    ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, targetAudio, server = "bcdn")
                if (mega != null && mega.streamUrl.isNotBlank()) {
                    val prov = Provider("megaplay-direct-$targetAudio", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true)
                    return@withContext PriorityStreamResult(ServerType.MEGAPLAY, prov, mega)
                }
            } catch (_: Exception) {}
        }

        // Fast-path: query available servers from web backend with tight timeout so slow workers never stall cascade
        try {
            val avail = kotlinx.coroutines.withTimeoutOrNull(3_500L) {
                ZenkaiBackendResolver.getAvailableServers(anilistId, episode, animeTitle)
            }.orEmpty()
            if (avail.isNotEmpty()) {
                val candidateServers = mutableListOf<Pair<ServerType, String>>()
                if (avail["flixcloud"]?.let { if (isDub) it.dub else it.sub } == true) {
                    candidateServers.add(ServerType.FLIXCLOUD to "flixcloud")
                }
                if (avail["megaplay"]?.let { if (isDub) it.dub else it.sub } == true) {
                    candidateServers.add(ServerType.MEGAPLAY to "megaplay")
                }
                if (avail["vidstream"]?.let { if (isDub) it.dub else it.sub } == true) {
                    candidateServers.add(ServerType.VIDSTREAM to "vidstream")
                }

                for ((st, srvKey) in candidateServers) {
                    if (st == ServerType.FLIXCLOUD) {
                        val localFlix = ReAnimeResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, preferredServer = "FlixCloud 1")
                        if (localFlix != null && localFlix.streamUrl.isNotBlank()) {
                            val prov = Provider("flixcloud-$targetAudio", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true)
                            return@withContext PriorityStreamResult(ServerType.FLIXCLOUD, prov, localFlix)
                        }
                    }
                    val stream = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                        ZenkaiBackendResolver.fetchStream(anilistId, episode, srvKey, isDub, animeTitle)
                    }
                    if (stream != null && stream.streamUrl.isNotBlank()) {
                        val prov = Provider(stream.serverId, stream.serverName, "https://zenkaii.pages.dev", "HD", isDirectStream = true)
                        return@withContext PriorityStreamResult(st, prov, stream)
                    }
                }
            }
        } catch (_: Exception) {}

        // 2nd: FlixCloud 1 (if not available on acdn / not in mapping json, switch to FlixCloud 1)
        try {
            val flix = ReAnimeResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, preferredServer = "FlixCloud 1")
                ?: if (isDub) ReAnimeResolver.resolveStream(anilistId, episode, "sub", animeTitle, preferredServer = "FlixCloud 1") else null
            if (flix != null && flix.streamUrl.isNotBlank()) {
                val prov = Provider("flixcloud-$targetAudio", "FlixCloud 1", "https://reanime.to", "HD", isDirectStream = true)
                return@withContext PriorityStreamResult(ServerType.FLIXCLOUD, prov, flix)
            }
        } catch (_: Exception) {}

        // 3rd: VidStream (if not available on FlixCloud, switch to Vidstream)
        try {
            val vid = AnikotoResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, server = "vidstream")
                ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, targetAudio, server = "vidstream")
                ?: if (isDub) {
                    AnikotoResolver.resolveStream(anilistId, episode, "sub", animeTitle, server = "vidstream")
                        ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, "sub", server = "vidstream")
                } else null
            if (vid != null && vid.streamUrl.isNotBlank()) {
                val prov = Provider("vidstream-direct-$targetAudio", "Vidstream", "https://anikoto.to", "HD", isDirectStream = true)
                return@withContext PriorityStreamResult(ServerType.VIDSTREAM, prov, vid)
            }
        } catch (_: Exception) {}

        // 4th: MegaPlay (then on MegaPlay)
        try {
            val mega = AnikotoResolver.resolveStream(anilistId, episode, targetAudio, animeTitle, server = "bcdn")
                ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, targetAudio, server = "bcdn")
                ?: if (isDub) {
                    AnikotoResolver.resolveStream(anilistId, episode, "sub", animeTitle, server = "bcdn")
                        ?: AnikotoResolver.resolveDirectMegaPlayWithServer(anilistId, episode, "sub", server = "bcdn")
                } else null
            if (mega != null && mega.streamUrl.isNotBlank()) {
                val prov = Provider("megaplay-direct-$targetAudio", "MegaPlay", "https://anikoto.to", "HD", isDirectStream = true)
                return@withContext PriorityStreamResult(ServerType.MEGAPLAY, prov, mega)
            }
        } catch (_: Exception) {}

        null
    }

    private suspend fun resolveAnimeSaltDirect(
        anilistId: Int,
        episode: Int,
        animeTitle: String
    ): DirectStreamResult? {
        if (anilistId <= 0 || !AnimeMappingRepository.isMapped(anilistId)) {
            return null
        }
        val candidate = com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.resolveCandidate(anilistId, episode, animeTitle)
        return resolveAnimeSaltCandidate(candidate, animeTitle, anilistId, episode)
    }

    suspend fun resolveAnimeSaltCandidate(
        candidate: com.nyyrox.aniverse.data.mapping.EpisodeCandidate,
        animeTitle: String,
        anilistId: Int = 0,
        episode: Int = candidate.finalEp
    ): DirectStreamResult? {
        try {
            val saltId = candidate.saltId.ifBlank {
                com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.normalizeAnimeSaltTitle(animeTitle)
            }
            val season = candidate.season ?: 1
            val finalEp = candidate.finalEp
            val isMovie = candidate.isMovie
            val slug = if (isMovie) saltId else "$saltId-${season}x$finalEp"

            val serverTag = "ACDN"
            val serverId = "animesalt-direct-dub"

            // 1. Extract servers via AnimeSaltResolver across primary and candidate slugs
            val candidateSlugsToTry = buildList {
                add(slug)
                if (!isMovie) {
                    candidate.candidateSlugs.forEach { cs ->
                        add(com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.generateAnimeSaltSlug(cs, season, finalEp))
                        if (season > 1) {
                            add(com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.generateAnimeSaltSlug(cs, 1, finalEp))
                        }
                    }
                } else {
                    addAll(candidate.candidateSlugs)
                }
            }.distinct().take(4)

            val acdnSubs = kotlinx.coroutines.withTimeoutOrNull(4000L) {
                com.nyyrox.aniverse.data.subtitles.SubtitleRepository.fetchAcdnSubtitles(anilistId, episode, animeTitle)
            } ?: emptyList()

            val orderedIframes = linkedMapOf<String, String>()
            for (candSlug in candidateSlugsToTry) {
                val extractedServers = com.nyyrox.aniverse.data.animesalt.AnimeSaltResolver.extractServers(candSlug, isMovie)
                extractedServers.myStreamUrl?.takeIf { it.isNotBlank() }?.let { orderedIframes[it] = "" }
                extractedServers.abyssUrl?.takeIf { it.isNotBlank() }?.let { orderedIframes.putIfAbsent(it, "English") }
                extractedServers.allServers.forEach { srv ->
                    if (srv.url.isNotBlank()) orderedIframes.putIfAbsent(srv.url, "")
                }
                if (orderedIframes.isNotEmpty()) break
            }

            for ((iframeUrl, prefLang) in orderedIframes) {
                val direct = MultiAudioExtractor.resolveIframeToServer(
                    iframeUrl = iframeUrl,
                    referer = "https://animesalt.cx/",
                    tempId = serverId,
                    tempName = serverTag,
                    preferredLanguage = prefLang
                )
                if (direct != null && direct.isDirectStream && direct.streamUrl.isNotBlank()) {
                    return DirectStreamResult(
                        serverId = serverId,
                        serverName = serverTag,
                        streamUrl = direct.streamUrl,
                        isHls = direct.streamUrl.contains(".m3u8", ignoreCase = true),
                        audio = "dub",
                        headers = direct.headers,
                        subtitles = acdnSubs,
                        isDirect = true
                    )
                }
            }

            // Fallback: MultiAudioExtractor
            val extracted = MultiAudioExtractor.extractServers(anilistId, episode, animeTitle)
            val first = extracted.firstOrNull { it.isDirectStream && it.streamUrl.isNotBlank() }
            if (first != null) {
                return DirectStreamResult(
                    serverId = serverId,
                    serverName = serverTag,
                    streamUrl = first.streamUrl,
                    isHls = first.streamUrl.contains(".m3u8", ignoreCase = true),
                    audio = "dub",
                    headers = first.headers,
                    subtitles = acdnSubs,
                    isDirect = true
                )
            }
        } catch (_: Exception) {}
        return null
    }

    suspend fun resolveYumeZoneZoko(
        anilistId: Int,
        episode: Int,
        audio: String = "sub",
        malId: Int? = null
    ): DirectStreamResult? = withContext(Dispatchers.IO) {
        try {
            val effMalId = malId ?: anilistId
            val url = "https://yumezone.qzz.io/api/zoko/source?mal=$effMalId&ani=$anilistId&ep=$episode&lang=$audio"
            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body.string()
                val json = JSONObject(body)
                val rawStream = json.optString("stream_url")
                val proxiedM3u8 = json.optString("proxied_m3u8")
                val streamUrl = if (proxiedM3u8.isNotBlank()) {
                    if (proxiedM3u8.startsWith("http")) proxiedM3u8 else "https://yumezone.qzz.io$proxiedM3u8"
                } else rawStream

                if (streamUrl.isBlank()) return@use null

                val subtitles = mutableListOf<SubtitleTrack>()
                val subsArray = json.optJSONArray("subtitles") ?: json.optJSONArray("tracks")
                if (subsArray != null) {
                    for (i in 0 until subsArray.length()) {
                        val s = subsArray.optJSONObject(i) ?: continue
                        val subUrl = s.optString("url") ?: s.optString("file")
                        val subLang = s.optString("language", s.optString("label", "English"))
                        if (!subUrl.isNullOrBlank()) {
                            subtitles.add(
                                SubtitleTrack(
                                    id = "zoko-sub-$i",
                                    label = subLang,
                                    language = subLang.take(3).lowercase(),
                                    url = subUrl,
                                    isDefault = s.optBoolean("default", i == 0),
                                    source = "Zoko"
                                )
                            )
                        }
                    }
                }

                var introSkip: SkipInterval? = null
                val skipObj = json.optJSONObject("skip")
                val introObj = skipObj?.optJSONObject("intro") ?: json.optJSONObject("intro")
                if (introObj != null) {
                    val start = introObj.optDouble("start", -1.0)
                    val end = introObj.optDouble("end", -1.0)
                    if (start >= 0 && end > start) {
                        introSkip = SkipInterval((start * 1000).toLong(), (end * 1000).toLong(), "Intro (OP)")
                    }
                }
                var outroSkip: SkipInterval? = null
                val outroObj = skipObj?.optJSONObject("outro") ?: json.optJSONObject("outro")
                if (outroObj != null) {
                    val start = outroObj.optDouble("start", -1.0)
                    val end = outroObj.optDouble("end", -1.0)
                    if (start >= 0 && end > start) {
                        outroSkip = SkipInterval((start * 1000).toLong(), (end * 1000).toLong(), "Outro (ED)")
                    }
                }

                DirectStreamResult(
                    serverId = "yumezone-zoko-direct-$audio",
                    serverName = "Zoko HD",
                    streamUrl = streamUrl,
                    isHls = true,
                    audio = audio,
                    headers = mapOf(
                        "User-Agent" to USER_AGENT,
                        "Referer" to "https://zokoanime.video/"
                    ),
                    subtitles = subtitles,
                    introSkip = introSkip,
                    outroSkip = outroSkip,
                    isDirect = true
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun fetchAnivexaProviderStream(
        provider: String,
        anilistId: Int,
        episode: Int,
        audio: String
    ): DirectStreamResult? {
        val endpoints = listOf(
            "$ANIVEXA_WORKER_BASE/watch/$provider/$anilistId/$audio/$provider-$episode",
            "$ANIVEXA_VERCEL_FALLBACK?provider=$provider&id=$anilistId&audio=$audio&ep=$episode"
        )

        for (endpoint in endpoints) {
            try {
                val req = Request.Builder()
                    .url(endpoint)
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body.string()
                    val json = JSONObject(body)

                    var streamUrl = json.optString("stream_url").takeIf { it.isNotBlank() }
                    var referer = json.optJSONObject("headers")?.optString("Referer")
                    
                    if (streamUrl.isNullOrBlank()) {
                        val streamsArray = json.optJSONArray("streams")
                        if (streamsArray != null && streamsArray.length() > 0) {
                            val first = streamsArray.optJSONObject(0)
                            streamUrl = first?.optString("url")
                            if (referer.isNullOrBlank()) {
                                referer = first?.optJSONObject("headers")?.optString("Referer") ?: first?.optString("referer")
                            }
                        }
                    }

                    if (streamUrl.isNullOrBlank()) {
                        val sourcesArray = json.optJSONArray("sources")
                        if (sourcesArray != null && sourcesArray.length() > 0) {
                            val first = sourcesArray.optJSONObject(0)
                            streamUrl = first?.optString("url") ?: first?.optString("file")
                            if (referer.isNullOrBlank()) {
                                referer = first?.optJSONObject("headers")?.optString("Referer") ?: first?.optString("referer")
                            }
                        }
                    }

                    if (!streamUrl.isNullOrBlank()) {
                        if (streamUrl.contains("flixcloud", ignoreCase = true) || streamUrl.contains("megaplay", ignoreCase = true)) {
                            // Skip encrypted flixcloud payload or embed page
                            return@use
                        }
                        val serverName = json.optString("server", provider.replaceFirstChar { it.uppercase() })
                        val subtitles = mutableListOf<SubtitleTrack>()
                        val subsArray = json.optJSONArray("subtitles") ?: json.optJSONArray("tracks")
                        if (subsArray != null) {
                            for (i in 0 until subsArray.length()) {
                                val s = subsArray.optJSONObject(i) ?: continue
                                val subUrl = s.optString("url") ?: s.optString("file")
                                val subLang = s.optString("language", s.optString("label", "English"))
                                if (!subUrl.isNullOrBlank()) {
                                    subtitles.add(
                                        SubtitleTrack(
                                            id = "prov-sub-$i",
                                            label = subLang,
                                            language = subLang.take(3).lowercase(),
                                            url = subUrl,
                                            isDefault = s.optBoolean("default", i == 0),
                                            source = provider.replaceFirstChar { it.uppercase() }
                                        )
                                    )
                                }
                            }
                        }

                        // Intro/Outro Skip timestamps
                        var introSkip: SkipInterval? = null
                        val introObj = json.optJSONObject("intro")
                        if (introObj != null) {
                            val start = introObj.optDouble("start", -1.0)
                            val end = introObj.optDouble("end", -1.0)
                            if (start >= 0 && end > start) {
                                introSkip = SkipInterval((start * 1000).toLong(), (end * 1000).toLong(), "Intro (OP)")
                            }
                        }
                        var outroSkip: SkipInterval? = null
                        val outroObj = json.optJSONObject("outro")
                        if (outroObj != null) {
                            val start = outroObj.optDouble("start", -1.0)
                            val end = outroObj.optDouble("end", -1.0)
                            if (start >= 0 && end > start) {
                                outroSkip = SkipInterval((start * 1000).toLong(), (end * 1000).toLong(), "Outro (ED)")
                            }
                        }

                        // Required headers for stream playback
                        val headers = mutableMapOf<String, String>()
                        headers["User-Agent"] = USER_AGENT
                        
                        val resolvedReferer = when {
                            !referer.isNullOrBlank() -> referer
                            provider == "reanime" -> "https://flixcloud.cc/"
                            provider == "kaa" -> "https://krussdomi.com/"
                            provider == "anibd" -> "https://playeng.animeapps.top/"
                            provider == "anikoto" -> "https://megaplay.buzz/"
                            provider == "anizone" -> "https://anizone.to/"
                            provider == "aniwaves" -> "https://aniwave.to/"
                            else -> {
                                val host = try { Uri.parse(streamUrl).host.orEmpty() } catch (_: Exception) { "" }
                                if (host.isNotBlank()) "https://$host/" else "https://flixcloud.cc/"
                            }
                        }

                        headers["Referer"] = resolvedReferer
                        headers["Origin"] = resolvedReferer.removeSuffix("/")

                        return DirectStreamResult(
                            serverId = "$provider-$audio",
                            serverName = "$serverName (Direct HD)",
                            streamUrl = streamUrl,
                            isHls = streamUrl.contains(".m3u8", ignoreCase = true),
                            audio = audio,
                            headers = headers,
                            subtitles = subtitles,
                            introSkip = introSkip,
                            outroSkip = outroSkip,
                            isDirect = true
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        return null
    }


    /**
     * Builds a proxied HLS master stream URL through the local client-side StreamProxyServer.
     */
    fun buildProxiedStreamUrl(originalUrl: String, referer: String = "https://flixcloud.cc/"): String {
        return try {
            com.nyyrox.aniverse.player.StreamProxyServer.buildProxyUrl(
                originalUrl,
                mapOf(
                    "Referer" to referer,
                    "Origin" to referer.removeSuffix("/"),
                    "User-Agent" to USER_AGENT
                )
            )
        } catch (_: Exception) {
            originalUrl
        }
    }

    data class ScannedQuality(
        val id: String,
        val label: String,
        val resolution: String,
        val approxSize: String
    )

    /**
     * Downloads and inspects the HLS master playlist (or stream) to extract
     * true available resolutions and bandwidths from the server.
     */
    suspend fun scanAvailableQualities(
        streamUrl: String,
        headers: Map<String, String> = emptyMap()
    ): List<ScannedQuality> = withContext(Dispatchers.IO) {
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()

            val reqBuilder = Request.Builder().url(streamUrl)
            headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }
            val resp = client.newCall(reqBuilder.build()).execute()
            if (!resp.isSuccessful) return@withContext emptyList()
            val body = resp.body?.string().orEmpty()
            val lines = body.lines().map { it.trim() }.filter { it.isNotBlank() }

            val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") }
            if (!isMaster) return@withContext emptyList()

            val list = mutableListOf<ScannedQuality>()
            for (i in lines.indices) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    val resMatch = Regex("RESOLUTION=(\\d+)x(\\d+)").find(line)
                    val bwMatch = Regex("BANDWIDTH=(\\d+)").find(line)
                    val nameMatch = Regex("NAME=\"([^\"]+)\"").find(line)

                    val width = resMatch?.groupValues?.get(1)?.toIntOrNull()
                    val height = resMatch?.groupValues?.get(2)?.toIntOrNull()
                    val bw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val name = nameMatch?.groupValues?.get(1)

                    val h = height ?: name?.filter { it.isDigit() }?.toIntOrNull() ?: 720
                    val label = "${h}p"
                    val resStr = if (width != null && height != null) "${width}x${height}" else when (h) {
                        1080 -> "1920x1080"
                        720 -> "1280x720"
                        480 -> "854x480"
                        360 -> "640x360"
                        else -> "${h}p"
                    }
                    val approxMb = if (bw > 0) {
                        val bytes = (bw * 1440L) / 8L // 24 min standard anime episode
                        "~${(bytes / (1024L * 1024L)).coerceAtLeast(20L)} MB"
                    } else when (h) {
                        1080 -> "~350 MB"
                        720 -> "~200 MB"
                        480 -> "~110 MB"
                        360 -> "~65 MB"
                        else -> "~150 MB"
                    }
                    list.add(ScannedQuality(label, label, resStr, approxMb))
                }
            }
            val distinct = list.distinctBy { it.id }.sortedByDescending { it.id.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            if (distinct.isNotEmpty()) {
                distinct + ScannedQuality("Auto", "Auto", "Best Available", "Optimal")
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
