package com.nyyrox.aniverse.player

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class CaptionFontDownloadState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED,
}

data class SubtitleFontSpec(
    val name: String,
    val category: String,
    val googleFamilyQuery: String,
    val slug: String,
    val fallbackFamily: FontFamily,
)

/**
 * Downloads and caches Google Fonts TTF files locally so player captions and previews
 * render authentic typefaces rather than falling back to system defaults.
 */
object CaptionFontManager {
    private const val FONT_DIR_NAME = "caption_fonts"
    private const val MIN_VALID_FONT_BYTES = 4096L
    private const val ANDROID_TTF_USER_AGENT =
        "Dalvik/2.1.0 (Linux; U; Android 8.0.0; Pixel 2 Build/OPD1.170816.004)"

    val specs: List<SubtitleFontSpec> = listOf(
        SubtitleFontSpec("Inter", "Sans", "Inter", "inter", FontFamily.SansSerif),
        SubtitleFontSpec("Roboto", "Sans", "Roboto", "roboto", FontFamily.Default),
        SubtitleFontSpec("Outfit", "Sans", "Outfit", "outfit", FontFamily.SansSerif),
        SubtitleFontSpec("Nunito", "Sans", "Nunito", "nunito", FontFamily.SansSerif),
        SubtitleFontSpec("Poppins", "Sans", "Poppins", "poppins", FontFamily.SansSerif),
        SubtitleFontSpec("Montserrat", "Sans", "Montserrat", "montserrat", FontFamily.SansSerif),
        SubtitleFontSpec("Open Sans", "Sans", "Open Sans", "open_sans", FontFamily.SansSerif),
        SubtitleFontSpec("Lato", "Sans", "Lato", "lato", FontFamily.SansSerif),
        SubtitleFontSpec("Merriweather", "Serif", "Merriweather", "merriweather", FontFamily.Serif),
        SubtitleFontSpec("Playfair", "Serif", "Playfair Display", "playfair", FontFamily.Serif),
        SubtitleFontSpec("JetBrains Mono", "Mono", "JetBrains Mono", "jetbrains_mono", FontFamily.Monospace),
        SubtitleFontSpec("Fira Code", "Mono", "Fira Code", "fira_code", FontFamily.Monospace),
        SubtitleFontSpec("Bebas Neue", "Display", "Bebas Neue", "bebas_neue", FontFamily.SansSerif),
        SubtitleFontSpec("Oswald", "Display", "Oswald", "oswald", FontFamily.SansSerif),
        SubtitleFontSpec("Caveat", "Handwriting", "Caveat", "caveat", FontFamily.Cursive),
        SubtitleFontSpec("Pacifico", "Handwriting", "Pacifico", "pacifico", FontFamily.Cursive),
    )

    private val specByKey: Map<String, SubtitleFontSpec> = specs.associateBy { it.name.lowercase(Locale.US) }

    val loadedFamilies = mutableStateMapOf<String, FontFamily>()
    val downloadStates = mutableStateMapOf<String, CaptionFontDownloadState>()
    val downloadErrors = mutableStateMapOf<String, String?>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val bulkSemaphore = Semaphore(3)
    private val initialized = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val faceBlockRegex = Regex("""@font-face\s*\{([^}]+)\}""", RegexOption.IGNORE_CASE)
    private val weightRegex = Regex("""font-weight\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val ttfUrlRegex = Regex(
        """src\s*:[^;]*url\(\s*['"]?(https://[^'")\s]+\.(?:ttf|otf)(?:\?[^'")\s]*)?)['"]?\s*\)""",
        RegexOption.IGNORE_CASE,
    )

    fun findSpec(name: String): SubtitleFontSpec? = specByKey[name.trim().lowercase(Locale.US)]

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val dir = fontCacheDir(context.applicationContext)
        val cached = mutableMapOf<String, Pair<CaptionFontDownloadState, FontFamily?>>()
        specs.forEach { spec ->
            val regularFile = regularFontFile(dir, spec)
            val boldFile = boldFontFile(dir, spec)
            val family = if (isValidFontFile(regularFile)) buildFontFamily(regularFile, boldFile) else null
            if (family != null) {
                cached[spec.slug] = CaptionFontDownloadState.DOWNLOADED to family
            } else {
                if (regularFile.exists()) regularFile.delete()
                cached[spec.slug] = CaptionFontDownloadState.NOT_DOWNLOADED to null
            }
        }
        publishState {
            cached.forEach { (slug, pair) ->
                val (state, family) = pair
                if (downloadStates[slug] != CaptionFontDownloadState.DOWNLOADING) {
                    downloadStates[slug] = state
                }
                if (family != null) {
                    loadedFamilies[slug] = family
                }
            }
        }
    }

    fun resolveFamily(name: String): FontFamily {
        val spec = findSpec(name) ?: return FontFamily.Default
        return loadedFamilies[spec.slug] ?: spec.fallbackFamily
    }

    fun getState(name: String): CaptionFontDownloadState {
        val spec = findSpec(name) ?: return CaptionFontDownloadState.DOWNLOADED
        return downloadStates[spec.slug] ?: CaptionFontDownloadState.NOT_DOWNLOADED
    }

    fun getError(name: String): String? {
        val spec = findSpec(name) ?: return null
        return downloadErrors[spec.slug]
    }

    fun ensureDownloaded(
        context: Context,
        fontName: String,
        forceRetry: Boolean = false,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        val appContext = context.applicationContext
        init(appContext)
        val spec = findSpec(fontName)
        if (spec == null) {
            onComplete?.invoke(true)
            return
        }
        val curState = downloadStates[spec.slug]
        if (!forceRetry && curState == CaptionFontDownloadState.DOWNLOADED && loadedFamilies[spec.slug] != null) {
            onComplete?.invoke(true)
            return
        }
        scope.launch {
            val ok = downloadFont(appContext, spec, forceRetry)
            if (onComplete != null) {
                withContext(Dispatchers.Main.immediate) { onComplete(ok) }
            }
        }
    }

    fun downloadAllMissing(context: Context) {
        val appContext = context.applicationContext
        init(appContext)
        specs.forEach { spec ->
            val state = downloadStates[spec.slug]
            if (state != CaptionFontDownloadState.DOWNLOADED && state != CaptionFontDownloadState.DOWNLOADING) {
                scope.launch {
                    bulkSemaphore.withPermit {
                        downloadFont(appContext, spec, forceRetry = false)
                    }
                }
            }
        }
    }

    suspend fun downloadFont(context: Context, spec: SubtitleFontSpec, forceRetry: Boolean = false): Boolean {
        val appContext = context.applicationContext
        init(appContext)
        val dir = fontCacheDir(appContext)
        val existingRegular = regularFontFile(dir, spec)
        val existingBold = boldFontFile(dir, spec)
        if (!forceRetry && isValidFontFile(existingRegular)) {
            val existingFamily = buildFontFamily(existingRegular, existingBold)
            if (existingFamily != null) {
                publishState {
                    loadedFamilies[spec.slug] = existingFamily
                    downloadStates[spec.slug] = CaptionFontDownloadState.DOWNLOADED
                    downloadErrors[spec.slug] = null
                }
                return true
            }
        }

        val freshDeferred = CompletableDeferred<Boolean>()
        val existingJob = inFlight.putIfAbsent(spec.slug, freshDeferred)
        if (existingJob != null) {
            return existingJob.await()
        }

        return try {
            publishState {
                downloadStates[spec.slug] = CaptionFontDownloadState.DOWNLOADING
                downloadErrors[spec.slug] = null
            }

            val result = withContext(Dispatchers.IO) {
                performDownload(dir, spec)
            }

            if (result != null) {
                publishState {
                    loadedFamilies[spec.slug] = result
                    downloadStates[spec.slug] = CaptionFontDownloadState.DOWNLOADED
                    downloadErrors[spec.slug] = null
                }
                freshDeferred.complete(true)
                true
            } else {
                publishState {
                    downloadStates[spec.slug] = CaptionFontDownloadState.FAILED
                    downloadErrors[spec.slug] = "Unable to download font"
                }
                freshDeferred.complete(false)
                false
            }
        } catch (t: Throwable) {
            publishState {
                downloadStates[spec.slug] = CaptionFontDownloadState.FAILED
                downloadErrors[spec.slug] = t.message ?: "Download failed"
            }
            freshDeferred.complete(false)
            false
        } finally {
            inFlight.remove(spec.slug, freshDeferred)
        }
    }

    private fun performDownload(dir: File, spec: SubtitleFontSpec): FontFamily? {
        val urls = resolveGoogleFontTtfUrls(spec.googleFamilyQuery)
        val regularUrl = urls[400] ?: urls.values.firstOrNull() ?: return null

        val regularFile = regularFontFile(dir, spec)
        if (!downloadSingleFontFile(regularUrl, regularFile)) {
            return null
        }

        val boldUrl = urls[700]
        val boldFile = boldFontFile(dir, spec)
        if (!boldUrl.isNullOrBlank() && boldUrl != regularUrl) {
            downloadSingleFontFile(boldUrl, boldFile)
        } else if (boldFile.exists()) {
            boldFile.delete()
        }

        return buildFontFamily(regularFile, boldFile)
    }

    private fun resolveGoogleFontTtfUrls(familyQuery: String): Map<Int, String> {
        val encoded = URLEncoder.encode(familyQuery, "UTF-8")
        val endpoints = listOf(
            "https://fonts.googleapis.com/css2?family=${encoded}:wght@400;700&display=swap",
            "https://fonts.googleapis.com/css2?family=${encoded}&display=swap",
            "https://fonts.googleapis.com/css?family=${encoded}:400,700",
        )
        for (url in endpoints) {
            val css = fetchCss(url) ?: continue
            val parsed = parseTtfUrlsFromCss(css)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyMap()
    }

    private fun fetchCss(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ANDROID_TTF_USER_AGENT)
            .header("Accept", "text/css,*/*;q=0.1")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body.string()
            }
        }.getOrNull()
    }

    private fun parseTtfUrlsFromCss(css: String): Map<Int, String> {
        val map = linkedMapOf<Int, String>()
        faceBlockRegex.findAll(css).forEach { blockMatch ->
            val block = blockMatch.groupValues[1]
            val url = ttfUrlRegex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: return@forEach
            val weight = weightRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 400
            map[weight] = url
        }
        return map
    }

    private fun downloadSingleFontFile(url: String, target: File): Boolean {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ANDROID_TTF_USER_AGENT)
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val bytes = resp.body.bytes()
                if (bytes.size < MIN_VALID_FONT_BYTES || !hasValidFontHeader(bytes)) return false
                tmp.writeBytes(bytes)
                // Verify Android native parser accepts the font before caching
                Typeface.createFromFile(tmp)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                true
            }
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    private fun buildFontFamily(regularFile: File, boldFile: File?): FontFamily? {
        if (!isValidFontFile(regularFile)) return null
        return runCatching {
            Typeface.createFromFile(regularFile)
            val fonts = buildList {
                add(Font(file = regularFile, weight = FontWeight.Normal, style = FontStyle.Normal))
                if (boldFile != null && isValidFontFile(boldFile)) {
                    runCatching { Typeface.createFromFile(boldFile) }.onSuccess {
                        add(Font(file = boldFile, weight = FontWeight.Bold, style = FontStyle.Normal))
                    }
                }
            }
            FontFamily(fonts)
        }.getOrNull()
    }

    private fun hasValidFontHeader(header: ByteArray): Boolean {
        if (header.size < 4) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isTtf = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val isOtf = b0 == 'O'.code && b1 == 'T'.code && b2 == 'T'.code && b3 == 'O'.code
        val isTrue = b0 == 't'.code && b1 == 'r'.code && b2 == 'u'.code && b3 == 'e'.code
        val isTtcf = b0 == 't'.code && b1 == 't'.code && b2 == 'c'.code && b3 == 'f'.code
        return isTtf || isOtf || isTrue || isTtcf
    }

    private fun isValidFontFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < MIN_VALID_FONT_BYTES) return false
        return runCatching {
            file.inputStream().use { stream ->
                val header = ByteArray(4)
                stream.read(header) >= 4 && hasValidFontHeader(header)
            }
        }.getOrDefault(false)
    }

    private fun fontCacheDir(context: Context): File =
        File(context.filesDir, FONT_DIR_NAME).apply { mkdirs() }

    private fun regularFontFile(dir: File, spec: SubtitleFontSpec): File =
        File(dir, "${spec.slug}_400.ttf")

    private fun boldFontFile(dir: File, spec: SubtitleFontSpec): File =
        File(dir, "${spec.slug}_700.ttf")

    private fun publishState(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
