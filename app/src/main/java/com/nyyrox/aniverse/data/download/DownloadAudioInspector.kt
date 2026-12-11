package com.nyyrox.aniverse.data.download

import android.media.MediaExtractor
import android.media.MediaFormat
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.ui.components.QualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class HlsAudioOption(
    val id: String,
    val name: String,
    val language: String?,
    val groupId: String,
    val uri: String,
    val channels: String? = null,
    val isDefault: Boolean = false
)

data class ContainerAudioInfo(
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codec: String,
    val channels: String
)

data class DownloadStreamInspection(
    val isHls: Boolean,
    val format: String,
    val qualities: List<QualityOption> = emptyList(),
    val hlsAudioTracks: List<HlsAudioOption> = emptyList(),
    val containerAudioTracks: List<ContainerAudioInfo> = emptyList(),
    val multiAudioDetected: Boolean = false
)

data class ParsedHlsAudioSelection(
    val isAllAudio: Boolean = false,
    val name: String? = null,
    val language: String? = null,
    val uri: String? = null
)

object DownloadAudioInspector {

    const val HLS_ALL_AUDIO_TOKEN = "ALL_AUDIO"
    private const val CONTAINER_MULTI_PREFIX = "CONTAINER_MULTI::"
    private const val HLS_AUDIO_PREFIX = "HLS_AUDIO::"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    private val inspectClient = OkHttpClient.Builder()
        .dns(com.nyyrox.aniverse.player.ZenkaiPlayerEngine.dohDns)
        .cookieJar(com.lagradost.nicehttp.SharedPluginCookieJar)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun encodeContainerMultiAudio(trackCount: Int): String =
        "$CONTAINER_MULTI_PREFIX${trackCount.coerceAtLeast(2)}"

    fun encodeHlsAudioSelection(opt: HlsAudioOption, basePrefix: String? = null): String =
        encodeHlsAudioSelection(opt.name, opt.language, opt.uri, basePrefix)

    fun encodeHlsAudioSelection(
        name: String,
        language: String?,
        uri: String,
        basePrefix: String? = null
    ): String {
        val safeName = name.replace("::", " ").trim()
        val safeLang = language.orEmpty().replace("::", " ").trim()
        val payload = "$HLS_AUDIO_PREFIX$safeName::$safeLang::$uri"
        return if (!basePrefix.isNullOrBlank()) "$basePrefix::$payload" else payload
    }

    fun encodeAllAudioSelection(basePrefix: String? = null): String {
        return if (!basePrefix.isNullOrBlank()) "$basePrefix::$HLS_ALL_AUDIO_TOKEN" else HLS_ALL_AUDIO_TOKEN
    }

    /**
     * Picks the single best matching HLS audio track for a requested mode (`SUB`, `DUB`, language, or
     * explicit `HLS_AUDIO::...` selection), or `null` ONLY when caller explicitly asked for All/Multi audio.
     */
    fun selectBestSingleTrackIndex(
        tracks: List<Triple<String, String?, Boolean>>, // (name, language, isDefault)
        preferredAudio: String?
    ): Int? {
        if (tracks.isEmpty()) return null
        val parsed = parseHlsAudioSelection(preferredAudio)
        if (parsed?.isAllAudio == true) return null
        val prefTrim = preferredAudio?.trim().orEmpty()
        if (prefTrim.equals("MULTI", ignoreCase = true) ||
            prefTrim.contains("MULTI-AUDIO", ignoreCase = true) ||
            prefTrim.equals(HLS_ALL_AUDIO_TOKEN, ignoreCase = true) ||
            prefTrim.endsWith("::$HLS_ALL_AUDIO_TOKEN", ignoreCase = true)
        ) {
            return null
        }

        if (parsed != null) {
            parsed.name?.let { wantName ->
                val idx = tracks.indexOfFirst { it.first.equals(wantName, ignoreCase = true) }
                if (idx >= 0) return idx
            }
            parsed.language?.let { wantLang ->
                val idx = tracks.indexOfFirst { it.second.equals(wantLang, ignoreCase = true) }
                if (idx >= 0) return idx
            }
        }

        fun isDubNameOrLang(name: String, lang: String?): Boolean {
            val nl = name.lowercase(Locale.US)
            val ll = lang?.lowercase(Locale.US).orEmpty()
            return nl.contains("dub") || nl.contains("english") || nl.contains("hindi") ||
                nl.contains("spanish") || nl.contains("french") || nl.contains("german") ||
                ll == "en" || ll == "eng" || ll.startsWith("en-") || ll.startsWith("en_") ||
                ll == "hi" || ll == "hin" || ll == "es" || ll == "spa"
        }

        fun isSubOrNativeNameOrLang(name: String, lang: String?): Boolean {
            val nl = name.lowercase(Locale.US)
            val ll = lang?.lowercase(Locale.US).orEmpty()
            return nl.contains("native") || nl.contains("japanese") || nl.contains("japan") ||
                nl.contains("sub") || nl.contains("original") || nl.contains("orig") ||
                nl.contains("raw") || ll == "ja" || ll == "jpn" || ll == "jp" ||
                ll.startsWith("ja-") || ll.startsWith("ja_") ||
                normalizeAudioLangName(lang).equals("Japanese", ignoreCase = true)
        }

        val cleanMode = prefTrim.substringBefore("::").trim()
        val wantsDub = cleanMode.contains("DUB", ignoreCase = true) ||
            cleanMode.contains("English", ignoreCase = true) ||
            cleanMode.equals("en", ignoreCase = true)
        val wantsSub = cleanMode.contains("SUB", ignoreCase = true) ||
            cleanMode.contains("Japanese", ignoreCase = true) ||
            cleanMode.contains("Native", ignoreCase = true) ||
            cleanMode.equals("ja", ignoreCase = true) ||
            cleanMode.equals("jpn", ignoreCase = true)

        if (wantsDub) {
            tracks.indexOfFirst { isDubNameOrLang(it.first, it.second) }.takeIf { it >= 0 }?.let { return it }
            tracks.indexOfFirst { !isSubOrNativeNameOrLang(it.first, it.second) }.takeIf { it >= 0 }?.let { return it }
        } else if (wantsSub) {
            tracks.indexOfFirst { isSubOrNativeNameOrLang(it.first, it.second) }.takeIf { it >= 0 }?.let { return it }
            tracks.indexOfFirst { it.third && !isDubNameOrLang(it.first, it.second) }.takeIf { it >= 0 }?.let { return it }
            tracks.indexOfFirst { !isDubNameOrLang(it.first, it.second) }.takeIf { it >= 0 }?.let { return it }
        } else if (cleanMode.isNotBlank() &&
            !cleanMode.equals("Original", ignoreCase = true) &&
            !cleanMode.equals("Default", ignoreCase = true)
        ) {
            val wantNorm = normalizeAudioLangName(cleanMode)
            tracks.indexOfFirst { (n, l, _) ->
                n.equals(cleanMode, ignoreCase = true) ||
                    n.contains(cleanMode, ignoreCase = true) ||
                    l.equals(cleanMode, ignoreCase = true) ||
                    (wantNorm.isNotBlank() && normalizeAudioLangName(l).equals(wantNorm, ignoreCase = true))
            }.takeIf { it >= 0 }?.let { return it }
        }

        return tracks.indexOfFirst { it.third }.takeIf { it >= 0 } ?: 0
    }

    fun shouldDefaultToAllHlsAudio(
        tracks: List<HlsAudioOption>,
        preferredAudio: String?
    ): Boolean {
        if (tracks.size <= 1) return false
        val pref = preferredAudio?.trim().orEmpty()
        if (pref.isBlank()) return true
        val parsed = parseHlsAudioSelection(pref)
        if (parsed != null) return parsed.isAllAudio
        return pref.equals("Original", ignoreCase = true) ||
            pref.equals("Default", ignoreCase = true) ||
            pref.equals("Auto", ignoreCase = true) ||
            pref.equals("Multi-Audio", ignoreCase = true) ||
            pref.equals("MULTI", ignoreCase = true) ||
            pref.contains("Multi Audio", ignoreCase = true)
    }

    fun selectDefaultSingleHlsTrack(
        tracks: List<HlsAudioOption>,
        preferredAudio: String?
    ): HlsAudioOption? {
        if (tracks.isEmpty()) return null
        val parsed = parseHlsAudioSelection(preferredAudio)
        if (parsed?.uri != null) {
            tracks.firstOrNull { it.uri == parsed.uri }?.let { return it }
        }
        val idx = selectBestSingleTrackIndex(
            tracks.map { Triple(it.name, it.language, it.isDefault) },
            preferredAudio
        ) ?: return null
        return tracks.getOrNull(idx)
    }

    fun parseHlsAudioSelection(raw: String?): ParsedHlsAudioSelection? {
        val s = raw?.trim().orEmpty()
        if (s.isBlank()) return null
        if (s.startsWith(CONTAINER_MULTI_PREFIX, true) || s.contains("MULTI-AUDIO", true)) {
            return ParsedHlsAudioSelection(isAllAudio = true)
        }
        if (s.equals(HLS_ALL_AUDIO_TOKEN, true) ||
            s.equals("MULTI", true) ||
            s.endsWith("::$HLS_ALL_AUDIO_TOKEN", true) ||
            s.endsWith("::MULTI", true)
        ) {
            return ParsedHlsAudioSelection(isAllAudio = true)
        }
        val idx = s.indexOf(HLS_AUDIO_PREFIX)
        if (idx >= 0) {
            val tail = s.substring(idx + HLS_AUDIO_PREFIX.length)
            val parts = tail.split("::", limit = 3)
            val name = parts.getOrNull(0)?.trim()?.takeIf { it.isNotBlank() }
            val lang = parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
            val uri = parts.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }
            return ParsedHlsAudioSelection(isAllAudio = false, name = name, language = lang, uri = uri)
        }
        return null
    }

    fun stripHlsAudioTokenForMovieBox(raw: String?): String? {
        val s = raw?.trim().orEmpty()
        if (s.isBlank()) return null
        if (s.startsWith(CONTAINER_MULTI_PREFIX, true)) return null
        if (parseHlsAudioSelection(s) != null) return null
        if (s.equals("Original", true) || s.equals("Default", true) ||
            s.equals("Multi-Audio", true) || s.equals("SUB", true) ||
            s.equals("DUB", true) || s.equals("MULTI", true)
        ) {
            return null
        }
        return s
    }

    fun formatDownloadAudioDisplay(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isBlank()) return "Original Audio"
        if (s.startsWith(CONTAINER_MULTI_PREFIX, true)) {
            val cnt = s.removePrefix(CONTAINER_MULTI_PREFIX).toIntOrNull()
            return if (cnt != null && cnt > 1) "Multi-Audio ($cnt tracks)" else "Multi-Audio"
        }
        val parsed = parseHlsAudioSelection(s)
        if (parsed != null) {
            if (parsed.isAllAudio) return "All Audio"
            return parsed.name ?: parsed.language?.let { normalizeAudioLangName(it) } ?: "Selected Audio"
        }
        return s
    }

    internal fun normalizeAudioLangName(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return ""
        val isoPre = clean.substringBefore("-").substringBefore("_").lowercase(Locale.US)
        if (isoPre == "und" || isoPre == "unknown") return "Default"
        val norm = SubtitleRepository.normalizeLanguage(clean)
        if (norm.isNotBlank() && !norm.equals("Unknown", true) && !norm.equals("Und", true)) return norm
        return when (isoPre) {
            "en", "eng" -> "English"
            "hi", "hin" -> "Hindi"
            "ja", "jpn" -> "Japanese"
            "ta", "tam" -> "Tamil"
            "te", "tel" -> "Telugu"
            "ml", "mal" -> "Malayalam"
            "kn", "kan" -> "Kannada"
            "bn", "ben" -> "Bengali"
            "pa", "pan" -> "Punjabi"
            "mr", "mar" -> "Marathi"
            "ko", "kor" -> "Korean"
            "zh", "zho", "chi" -> "Chinese"
            "es", "spa" -> "Spanish"
            "fr", "fra", "fre" -> "French"
            "de", "deu", "ger" -> "German"
            "it", "ita" -> "Italian"
            "pt", "por" -> "Portuguese"
            "ru", "rus" -> "Russian"
            "ar", "ara" -> "Arabic"
            "tr", "tur" -> "Turkish"
            "id", "ind" -> "Indonesian"
            "th", "tha" -> "Thai"
            "vi", "vie" -> "Vietnamese"
            "und" -> "Default"
            else -> clean.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }
    }

    private fun resolvePlaylistUri(baseUrl: String, rel: String): String {
        if (rel.startsWith("http://") || rel.startsWith("https://")) return rel
        return runCatching { URI(baseUrl).resolve(rel).toString() }.getOrElse {
            if (rel.startsWith("/")) {
                val schemeEnd = baseUrl.indexOf("://")
                val hostEnd = if (schemeEnd >= 0) baseUrl.indexOf('/', schemeEnd + 3) else -1
                if (hostEnd > 0) baseUrl.substring(0, hostEnd) + rel else "$baseUrl$rel"
            } else {
                baseUrl.substringBeforeLast('/') + "/" + rel
            }
        }
    }

    private fun extractM3u8Attr(line: String, attrName: String): String? {
        val m = Regex("""\b$attrName=("([^"]*)"|[^,\s]*)""", RegexOption.IGNORE_CASE).find(line) ?: return null
        return m.groupValues[2].ifEmpty { m.groupValues[1] }.trim().takeIf { it.isNotBlank() }
    }

    internal fun parseHlsMasterContent(
        playlistUrl: String,
        masterContent: String
    ): Pair<List<QualityOption>, List<HlsAudioOption>> {
        val lines = masterContent.lines().map { it.trim() }.filter { it.isNotBlank() }
        val qualities = mutableListOf<QualityOption>()
        val audios = mutableListOf<HlsAudioOption>()

        for (i in lines.indices) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val resMatch = Regex("""RESOLUTION=(\d+)x(\d+)""").find(line)
                val bwMatch = Regex("""BANDWIDTH=(\d+)""").find(line)
                val nameMatch = Regex("""NAME="([^"]+)"""").find(line)
                val w = resMatch?.groupValues?.get(1)?.toIntOrNull()
                val h = resMatch?.groupValues?.get(2)?.toIntOrNull()
                    ?: nameMatch?.groupValues?.get(1)?.filter { it.isDigit() }?.toIntOrNull()
                    ?: continue
                val bw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val label = when {
                    h >= 2160 -> "4K"
                    else -> "${h}p"
                }
                val resStr = if (w != null) "${w}x${h}" else "${h}p"
                val approx = if (bw > 0L) {
                    val mb = ((bw * 3600L) / 8L) / (1024L * 1024L)
                    "~${mb.coerceAtLeast(30L)} MB"
                } else "~900 MB"
                qualities += QualityOption(label, label, resStr, approx)
            } else if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO", ignoreCase = true)) {
                val rawUri = extractM3u8Attr(line, "URI")
                val groupId = extractM3u8Attr(line, "GROUP-ID").orEmpty()
                val rawName = extractM3u8Attr(line, "NAME").orEmpty()
                val rawLang = extractM3u8Attr(line, "LANGUAGE")
                val channels = extractM3u8Attr(line, "CHANNELS")
                val isDef = extractM3u8Attr(line, "DEFAULT")?.equals("YES", ignoreCase = true) == true
                val resolvedUri = rawUri?.let { resolvePlaylistUri(playlistUrl, it) }.orEmpty()
                if (resolvedUri.isBlank()) continue
                val normLang = normalizeAudioLangName(rawLang ?: rawName)
                val displayName = when {
                    rawName.isNotBlank() -> rawName
                    normLang.isNotBlank() -> normLang
                    else -> "Audio ${audios.size + 1}"
                }
                val chTag = channels?.let {
                    when {
                        it.startsWith("6") -> "5.1"
                        it.startsWith("8") -> "7.1"
                        it.startsWith("2") -> "2.0"
                        else -> "${it}ch"
                    }
                }
                val opt = HlsAudioOption(
                    id = encodeHlsAudioSelection(displayName, rawLang, resolvedUri),
                    name = displayName,
                    language = rawLang ?: normLang.takeIf { it.isNotBlank() },
                    groupId = groupId,
                    uri = resolvedUri,
                    channels = chTag,
                    isDefault = isDef
                )
                if (audios.none { it.uri == opt.uri }) {
                    audios += opt
                }
            }
        }

        val distinctQualities = qualities
            .distinctBy { it.id }
            .sortedByDescending { it.resolution.substringAfter("x").toIntOrNull() ?: if (it.id == "4K") 2160 else 0 }
        val finalQualities = if (distinctQualities.isNotEmpty()) {
            distinctQualities + QualityOption("Auto HD", "Auto HD", "Best Quality", "Optimal")
        } else emptyList()

        // Keep every unique audio track (by normalized name + lang + channels + URI) without collapsing distinct languages/groups
        val distinctAudios = audios.distinctBy {
            "${it.name.lowercase(Locale.US)}|${it.language?.lowercase(Locale.US)}|${it.channels.orEmpty()}|${it.uri}"
        }
        return finalQualities to distinctAudios
    }

    internal fun parseAudioHintsFromSpec(
        qualityLabel: String,
        specTag: String,
        url: String
    ): List<ContainerAudioInfo> {
        val decodedUrl = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url)
        val combined = "$qualityLabel $specTag $decodedUrl"
        val low = combined.lowercase(Locale.US)

        val codec = when {
            low.contains("truehd") && low.contains("atmos") -> "TrueHD Atmos"
            low.contains("truehd") -> "TrueHD"
            (low.contains("dd+") || low.contains("ddp") || low.contains("eac3") || low.contains("e-ac-3")) && low.contains("atmos") -> "DD+ Atmos"
            low.contains("dd+") || low.contains("ddp") || low.contains("eac3") || low.contains("e-ac-3") -> "DD+ (EAC3)"
            low.contains("dts-hd") || low.contains("dts hd") -> "DTS-HD"
            low.contains("dts") -> "DTS"
            low.contains("ac3") || Regex("""\bdd\s*5\.1\b""").containsMatchIn(low) -> "AC3"
            low.contains("flac") -> "FLAC"
            low.contains("opus") -> "Opus"
            low.contains("aac") -> "AAC"
            else -> ""
        }
        val channels = when {
            low.contains("7.1") -> "7.1"
            low.contains("5.1") -> "5.1"
            low.contains("2.0") -> "2.0"
            else -> ""
        }

        val detectedLangs = mutableListOf<String>()
        val langTokens = listOf(
            "hindi" to "Hindi",
            "english" to "English",
            "japanese" to "Japanese",
            "tamil" to "Tamil",
            "telugu" to "Telugu",
            "malayalam" to "Malayalam",
            "kannada" to "Kannada",
            "bengali" to "Bengali",
            "korean" to "Korean",
            "spanish" to "Spanish",
            "french" to "French",
            "german" to "German",
            "russian" to "Russian",
            "punjabi" to "Punjabi",
            "marathi" to "Marathi"
        )
        for ((token, canonical) in langTokens) {
            if (Regex("""\b${Regex.escape(token)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(combined) &&
                canonical !in detectedLangs
            ) {
                detectedLangs += canonical
            }
        }
        val mentionsDual = low.contains("dual audio") || low.contains("dual-audio")
        val mentionsMulti = low.contains("multi audio") || low.contains("multi-audio") || low.contains("multi-sub")

        if (detectedLangs.isEmpty() && !mentionsDual && !mentionsMulti && codec.isBlank() && channels.isBlank()) {
            return emptyList()
        }

        val effectiveLangs = when {
            detectedLangs.size >= 2 -> detectedLangs
            detectedLangs.size == 1 && mentionsDual -> listOf(detectedLangs.first(), "Dual Audio")
            detectedLangs.size == 1 && mentionsMulti -> listOf(detectedLangs.first(), "Multi Audio")
            detectedLangs.size == 1 -> detectedLangs
            mentionsDual -> listOf("Dual Audio Track 1", "Dual Audio Track 2")
            mentionsMulti -> listOf("Multi Audio Track 1", "Multi Audio Track 2")
            else -> listOf("Default Audio")
        }
        val suffix = listOf(codec, channels).filter { it.isNotBlank() }.joinToString(" ")
        return effectiveLangs.mapIndexed { idx, lang ->
            val lbl = if (suffix.isNotBlank()) "$lang ($suffix)" else lang
            ContainerAudioInfo(
                trackIndex = idx + 1,
                label = lbl,
                language = lang,
                codec = codec,
                channels = channels
            )
        }
    }

    private fun mimeToCodecName(mime: String?): String = when (mime?.lowercase(Locale.US)) {
        "audio/eac3", "audio/e-ac3" -> "DD+ (EAC3)"
        "audio/e-ac3-joc" -> "DD+ Atmos"
        "audio/ac3" -> "AC3"
        "audio/truehd" -> "TrueHD"
        "audio/vnd.dts", "audio/dts" -> "DTS"
        "audio/vnd.dts.hd", "audio/dts-hd" -> "DTS-HD"
        "audio/opus" -> "Opus"
        "audio/flac" -> "FLAC"
        "audio/vorbis" -> "Vorbis"
        "audio/mp4a-latm", "audio/aac" -> "AAC"
        "audio/mpeg" -> "MP3"
        else -> mime?.substringAfter("/")?.uppercase(Locale.US).orEmpty()
    }

    fun probeLocalContainerAudioTracks(filePath: String): List<ContainerAudioInfo> {
        val clean = filePath.removePrefix("file://").trim()
        if (clean.isBlank() || !java.io.File(clean).exists()) return emptyList()
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(clean)
            extractAudioTracksFromExtractor(ex)
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { ex.release() }
        }
    }

    private fun extractAudioTracksFromExtractor(ex: MediaExtractor): List<ContainerAudioInfo> {
        val tracks = mutableListOf<ContainerAudioInfo>()
        var audioIdx = 0
        for (i in 0 until ex.trackCount) {
            val fmt = ex.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!mime.startsWith("audio/", ignoreCase = true)) continue
            audioIdx++
            val langRaw = runCatching { fmt.getString(MediaFormat.KEY_LANGUAGE) }.getOrNull()
            val langName = normalizeAudioLangName(langRaw).ifBlank { "Track $audioIdx" }
            val chCount = runCatching { fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(0)
            val chLabel = when {
                chCount >= 8 -> "7.1"
                chCount >= 6 -> "5.1"
                chCount == 2 -> "2.0"
                chCount == 1 -> "1.0"
                chCount > 0 -> "${chCount}ch"
                else -> ""
            }
            val codec = mimeToCodecName(mime)
            val tech = listOf(codec, chLabel).filter { it.isNotBlank() }.joinToString(" ")
            val label = if (tech.isNotBlank()) "$langName ($tech)" else langName
            tracks += ContainerAudioInfo(
                trackIndex = audioIdx,
                label = label,
                language = langName,
                codec = codec,
                channels = chLabel
            )
        }
        return tracks
    }

    suspend fun probeRemoteContainerAudioTracks(
        streamUrl: String,
        headers: Map<String, String> = emptyMap()
    ): List<ContainerAudioInfo> = withContext(Dispatchers.IO) {
        if (!streamUrl.startsWith("http", ignoreCase = true)) return@withContext emptyList()
        withTimeoutOrNull(6500L) {
            val ex = MediaExtractor()
            try {
                val probeHeaders = headers.ifEmpty { mapOf("User-Agent" to UA) }
                ex.setDataSource(streamUrl, probeHeaders)
                extractAudioTracksFromExtractor(ex)
            } catch (_: Throwable) {
                emptyList()
            } finally {
                runCatching { ex.release() }
            }
        }.orEmpty()
    }

    suspend fun inspectDownloadStream(
        streamUrl: String,
        headers: Map<String, String> = emptyMap(),
        formatHint: String = "",
        qualityLabel: String = "",
        specTag: String = ""
    ): DownloadStreamInspection = withContext(Dispatchers.IO) {
        val clean = streamUrl.trim()
        val low = clean.substringBefore("?").lowercase(Locale.US)
        val likelyHls = formatHint.equals("hls", true) ||
            low.endsWith(".m3u8") ||
            clean.contains(".m3u8", true) ||
            clean.contains("/m3u8-proxy", true) ||
            clean.contains("type=m3u8", true)

        if (likelyHls && clean.startsWith("http")) {
            val urlsToTry = buildList {
                add(clean to headers)
                if (clean.startsWith("http://127.0.0.1") || clean.startsWith("http://localhost")) {
                    val qMap = clean.substringAfter("?", "").split("&").associate { kv ->
                        kv.substringBefore("=") to runCatching { URLDecoder.decode(kv.substringAfter("=", ""), "UTF-8") }.getOrDefault("")
                    }
                    val orig = qMap["url"]?.takeIf { it.startsWith("http") }
                    if (!orig.isNullOrBlank()) {
                        val extraHdrs = qMap["headers"]?.takeIf { it.isNotBlank() }?.let { rawH ->
                            runCatching {
                                val obj = org.json.JSONObject(rawH)
                                buildMap { obj.keys().forEach { k -> put(k, obj.optString(k)) } }
                            }.getOrNull()
                        }.orEmpty()
                        add(orig to (headers + extraHdrs))
                    }
                }
            }
            var body: String? = null
            for ((u, hdrs) in urlsToTry) {
                body = withTimeoutOrNull(6500L) {
                    runCatching {
                        val req = Request.Builder()
                            .url(u)
                            .header("User-Agent", hdrs["User-Agent"] ?: UA)
                            .apply {
                                hdrs.forEach { (k, v) ->
                                    if (!k.equals("User-Agent", true) && !k.equals("Range", true) && v.isNotBlank()) header(k, v)
                                }
                            }
                            .build()
                        inspectClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) resp.body.string() else null
                        }
                    }.getOrNull()
                }
                if (!body.isNullOrBlank() && body.trimStart().startsWith("#EXTM3U")) break
            }
            if (!body.isNullOrBlank() && body.trimStart().startsWith("#EXTM3U")) {
                val (hlsQualities, hlsAudios) = parseHlsMasterContent(clean, body)
                val specHints = if (hlsAudios.isEmpty()) parseAudioHintsFromSpec(qualityLabel, specTag, clean) else emptyList()
                return@withContext DownloadStreamInspection(
                    isHls = true,
                    format = "hls",
                    qualities = hlsQualities,
                    hlsAudioTracks = hlsAudios,
                    containerAudioTracks = specHints,
                    multiAudioDetected = hlsAudios.size > 1 || specHints.size > 1
                )
            }
        }

        val resolvedFmt = when {
            low.endsWith(".mkv") || clean.contains(".mkv", true) || formatHint.equals("mkv", true) -> "mkv"
            low.endsWith(".webm") || formatHint.equals("webm", true) -> "webm"
            else -> "mp4"
        }
        val probed = probeRemoteContainerAudioTracks(clean, headers)
        val fallbackHints = parseAudioHintsFromSpec(qualityLabel, specTag, clean)
        val tracks = if (probed.isNotEmpty()) probed else fallbackHints
        DownloadStreamInspection(
            isHls = false,
            format = resolvedFmt,
            qualities = emptyList(),
            hlsAudioTracks = emptyList(),
            containerAudioTracks = tracks,
            multiAudioDetected = tracks.size > 1 ||
                fallbackHints.size > 1 ||
                specTag.contains("multi", ignoreCase = true) ||
                specTag.contains("dual", ignoreCase = true) ||
                qualityLabel.contains("multi", ignoreCase = true) ||
                qualityLabel.contains("dual", ignoreCase = true)
        )
    }
}
