package com.nyyrox.aniverse.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nyyrox.aniverse.BuildConfig
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.ui.screens.ZenkaiRelease
import com.nyyrox.aniverse.ui.screens.isNewerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * GitHub Release APK Extractor & In-App Updater for `Nyyrox/Zenkai`.
 *
 * Extracts the best matching `.apk` asset cleanly from GitHub Releases API
 * (preferring `ZENKAI.apk`, then device ABI match, then any `.apk` asset),
 * falls back to GitHub Release web/expanded_assets HTML if REST API is rate-limited,
 * streams direct APK downloads with progress & ZIP/APK magic-byte verification,
 * and launches Android's Package Installer via FileProvider.
 */
object GithubReleaseExtractor {

    private const val REPO_OWNER = "Nyyrox"
    private const val REPO_NAME = "Zenkai"
    private const val LATEST_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val RELEASES_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=8"
    private const val WEB_RELEASES_LATEST_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val PREFS_NAME = "zk_github_update_cache"
    private const val CHECK_COOLDOWN_MS = 60 * 1000L

    private val BUILTIN_CURRENT_RELEASE_NOTES = """
        ### Tablet & Android TV Adaptive Layout & Full Remote Control
        - Added a collapsible left navigation rail for Tablets and Android TV (`600dp+` & TV mode), native DPI scaling, centered max-width frames, and multi-column adaptive grids across Home, Discover, Browse, Airing, Manga, Novels, Watchlist, Profiles, and Downloads.
        - Wired visible D-pad focus rings and remote click support across cards, tabs, chips, glass player buttons, modals, dialog scrims, and swipe sheets so no control is unreachable on Android TV or keyboard navigation.
        - Added full Android TV remote (`D-pad` / `Enter` / `Back` / `Menu` / media keys) playback controls in CinePlayer and page-turn / continuous-scroll / HUD shortcuts in the Manga & Novel readers.

        ### Community Repos, MegaRepo Sync & Selectable Catalogs
        - Upgraded Plugin Repository syncing with recursive MegaRepo bundle parsing (`pluginLists`, nested repo descriptors, raw GitHub blob URLs, and bundled Stremio addon lists).
        - Made every `REPO CATALOG` entry interactive with live search, filter chips (`All`, `Ready`, `Selected`), selection persistence, and automatic sync into CinePlayer & Movie Server switchers.

        ### Stremio Addons Workflow, Search Fallback & In-App Guide
        - Added automatic Stremio catalog search & title-matching fallback for non-IMDb addons (such as Public Domain Movies and custom-ID addons), plus series episode metadata lookup.
        - Added metadata-only addon detection (clearly flagging catalog-only manifests like Cinemeta) and clear diagnostics when P2P torrent addons return `infoHash` without a direct HTTP stream or API key.
        - Added a built-in **Extensions & Addons Guide** accessible from both the Extensions sheet and Movie Servers sheet explaining Stremio streaming vs metadata-only manifests, community repos, and discovery directories.
    """.trimIndent()

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    data class ApkAssetSelection(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
    )

    fun extractBestApkAsset(assets: JSONArray?): ApkAssetSelection? {
        if (assets == null || assets.length() == 0) return null
        val candidates = mutableListOf<ApkAssetSelection>()
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name", "")
            val url = a.optString("browser_download_url", "")
            val contentType = a.optString("content_type", "")
            val size = a.optLong("size", 0L)
            if (url.isBlank()) continue
            val isApk = name.endsWith(".apk", ignoreCase = true) ||
                url.substringBefore("?").endsWith(".apk", ignoreCase = true) ||
                contentType.contains("android.package-archive", ignoreCase = true)
            if (isApk) {
                candidates.add(ApkAssetSelection(name.ifBlank { "ZENKAI.apk" }, url, size))
            }
        }
        if (candidates.isEmpty()) return null

        // 1. Exact ZENKAI.apk (universal release binary)
        candidates.firstOrNull { it.name.equals("ZENKAI.apk", ignoreCase = true) }?.let { return it }

        // 2. Device ABI match (if per-ABI APKs are ever uploaded)
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        for (abi in abis) {
            candidates.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
        }

        // 3. First APK containing app name, or any .apk asset
        return candidates.firstOrNull { it.name.contains("zenkai", ignoreCase = true) }
            ?: candidates.first()
    }

    fun isBetaVersionTag(tag: String): Boolean {
        val l = tag.lowercase()
        return l.contains("beta") || l.contains("alpha") || l.contains("rc")
    }

    fun matchesVersionTag(tag: String, versionName: String): Boolean {
        val normalizedTag = tag.trim().removePrefix("v").removePrefix("V")
        val normalizedVer = versionName.trim().removePrefix("v").removePrefix("V")
        return normalizedTag.isNotBlank() && normalizedTag.equals(normalizedVer, ignoreCase = true)
    }

    suspend fun fetchReleaseForCurrentBuild(
        versionName: String = BuildConfig.VERSION_NAME
    ): ZenkaiRelease = withContext(Dispatchers.IO) {
        val cleanVer = versionName.trim().removePrefix("v").removePrefix("V")
        val expectedTag = "v$cleanVer"
        val fromRecent = runCatching {
            fetchRecentReleases(limit = 10, fallbackToWeb = false)
                .firstOrNull { matchesVersionTag(it.tag, cleanVer) }
        }.getOrNull()

        val remote = fromRecent?.takeIf { it.body.isNotBlank() }
            ?: runCatching { fetchLatestViaWebHtmlFallback(expectedTag) }
                .getOrNull()
                ?.takeIf { matchesVersionTag(it.tag, cleanVer) && it.body.isNotBlank() }

        if (remote != null) {
            return@withContext remote
        }

        ZenkaiRelease(
            tag = expectedTag,
            name = "Zenkai $expectedTag",
            body = BUILTIN_CURRENT_RELEASE_NOTES,
            date = "",
            downloadUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$expectedTag/ZENKAI.apk",
            htmlUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$expectedTag",
            assetName = "ZENKAI.apk",
            assetSizeBytes = 0L,
            isPrerelease = isBetaVersionTag(cleanVer)
        )
    }

    private fun parseReleaseJson(obj: JSONObject): ZenkaiRelease {
        val tag = obj.optString("tag_name", "")
        val name = obj.optString("name", tag).ifBlank { tag }
        val body = obj.optString("body", "")
        val isPrerelease = obj.optBoolean("prerelease", false) || isBetaVersionTag(tag)
        val publishedAt = obj.optString("published_at", "")
        val date = if (publishedAt.length >= 10) publishedAt.substring(0, 10) else ""
        val htmlUrl = obj.optString("html_url", "").ifBlank {
            if (tag.isNotBlank()) "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$tag" else WEB_RELEASES_LATEST_URL
        }
        val bestAsset = extractBestApkAsset(obj.optJSONArray("assets"))
        val dlUrl = bestAsset?.downloadUrl ?: obj.optJSONArray("assets")
            ?.optJSONObject(0)
            ?.optString("browser_download_url")
            ?.ifBlank { null }
            ?: if (tag.isNotBlank()) "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tag/ZENKAI.apk" else null

        return ZenkaiRelease(
            tag = tag,
            name = name,
            body = body,
            date = date,
            downloadUrl = dlUrl,
            htmlUrl = htmlUrl,
            assetName = bestAsset?.name ?: "ZENKAI.apk",
            assetSizeBytes = bestAsset?.sizeBytes ?: 0L,
            isPrerelease = isPrerelease,
        )
    }

    suspend fun fetchLatestRelease(
        context: Context? = null,
        forceRefresh: Boolean = false,
        includeBeta: Boolean? = null
    ): ZenkaiRelease? =
        withContext(Dispatchers.IO) {
            val wantBeta = includeBeta
                ?: context?.let { StorageManager(it).isBetaUpdatesEnabled() }
                ?: isBetaVersionTag(BuildConfig.VERSION_NAME)
            val chPrefix = if (wantBeta) "beta" else "latest"
            val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!forceRefresh && prefs != null) {
                val checkedAt = prefs.getLong("${chPrefix}_checked_at", 0L)
                val cachedRaw = prefs.getString("${chPrefix}_json", null)
                if (cachedRaw != null && (System.currentTimeMillis() - checkedAt) < CHECK_COOLDOWN_MS) {
                    try {
                        val parsed = parseReleaseJson(JSONObject(cachedRaw))
                        if (parsed.tag.isNotBlank()) return@withContext parsed
                    } catch (_: Exception) {}
                }
            }

            if (wantBeta) {
                // Beta channel: inspect recent non-draft releases (including prereleases) and pick newest SemVer
                val recent = fetchRecentReleases(limit = 8, fallbackToWeb = true)
                val best = recent.firstOrNull { cand ->
                    recent.none { other -> other.tag != cand.tag && isNewerVersion(other.tag, cand.tag) }
                } ?: recent.firstOrNull()
                if (best != null && best.tag.isNotBlank()) {
                    prefs?.edit()
                        ?.putLong("${chPrefix}_checked_at", System.currentTimeMillis())
                        ?.putString("${chPrefix}_tag", best.tag)
                        ?.apply()
                    return@withContext best
                }
            }

            // 1. Primary: GitHub Releases REST API (stable channel)
            var apiRelease: ZenkaiRelease? = null
            var apiRaw: String? = null
            try {
                val req = Request.Builder()
                    .url(LATEST_API_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "Zenkai-Android-Updater")
                    .build()
                apiClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.startsWith("{")) {
                        val obj = JSONObject(raw)
                        val rel = parseReleaseJson(obj)
                        if (rel.tag.isNotBlank()) {
                            apiRelease = rel
                            apiRaw = raw
                        }
                    }
                }
            } catch (_: Exception) {}

            // If REST API failed OR returned a CDN-cached older tag, check GitHub web redirect (no-cache, no API rate limit)
            val cachedTagMatches = apiRelease?.let {
                prefs?.getString("${chPrefix}_tag", null) == it.tag
            } ?: false
            if (apiRelease == null || forceRefresh || cachedTagMatches) {
                try {
                    val webRel = fetchLatestViaWebHtmlFallback(tagOverride = null)
                    if (webRel != null) {
                        val apiVer = apiRelease?.tag
                        if (apiRelease != null && apiVer != null && webRel.tag.equals(apiVer, ignoreCase = true)) {
                            prefs?.edit()
                                ?.putLong("${chPrefix}_checked_at", System.currentTimeMillis())
                                ?.putString("${chPrefix}_tag", apiRelease!!.tag)
                                ?.putString("${chPrefix}_json", apiRaw)
                                ?.apply()
                            return@withContext apiRelease
                        }
                        prefs?.edit()
                            ?.putLong("${chPrefix}_checked_at", System.currentTimeMillis())
                            ?.putString("${chPrefix}_tag", webRel.tag)
                            ?.apply()
                        return@withContext webRel
                    }
                } catch (_: Exception) {}
            }

            apiRelease?.let { rel ->
                prefs?.edit()
                    ?.putLong("${chPrefix}_checked_at", System.currentTimeMillis())
                    ?.putString("${chPrefix}_tag", rel.tag)
                    ?.putString("${chPrefix}_json", apiRaw)
                    ?.apply()
                return@withContext rel
            }

            // 3. Stale cache last resort
            prefs?.getString("${chPrefix}_json", null)?.let { cachedRaw ->
                try {
                    val parsed = parseReleaseJson(JSONObject(cachedRaw))
                    if (parsed.tag.isNotBlank()) return@withContext parsed
                } catch (_: Exception) {}
            }
            null
        }

    private fun fetchLatestViaWebHtmlFallback(tagOverride: String? = null): ZenkaiRelease? {
        val targetUrl = if (!tagOverride.isNullOrBlank()) {
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$tagOverride"
        } else {
            WEB_RELEASES_LATEST_URL
        }
        val req = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", "Mozilla/5.0 (Android) ZenkaiUpdater")
            .build()
        val finalUrl: String
        val pageHtml: String
        apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            finalUrl = resp.request.url.toString()
            pageHtml = resp.body?.string().orEmpty()
        }
        val tag = tagOverride?.takeIf { it.isNotBlank() }
            ?: Regex("""/releases/tag/([^/?#]+)""").find(finalUrl)?.groupValues?.get(1)?.trim()
            ?: return null

        var apkUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tag/ZENKAI.apk"
        var apkName = "ZENKAI.apk"
        try {
            val assetsReq = Request.Builder()
                .url("https://github.com/$REPO_OWNER/$REPO_NAME/releases/expanded_assets/$tag")
                .header("User-Agent", "Mozilla/5.0 (Android) ZenkaiUpdater")
                .build()
            apiClient.newCall(assetsReq).execute().use { aResp ->
                val aHtml = aResp.body?.string().orEmpty()
                val matches = Regex("""href="(/$REPO_OWNER/$REPO_NAME/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)
                    .findAll(aHtml)
                    .map { it.groupValues[1] }
                    .toList()
                val preferred = matches.firstOrNull { it.endsWith("/ZENKAI.apk", ignoreCase = true) }
                    ?: matches.firstOrNull()
                if (preferred != null) {
                    apkUrl = "https://github.com$preferred"
                    apkName = preferred.substringAfterLast('/')
                }
            }
        } catch (_: Exception) {}

        val titleMatch = Regex("""<h1[^>]*class="[^"]*d-inline[^"]*"[^>]*>(.*?)</h1>""", RegexOption.DOT_MATCHES_ALL)
            .find(pageHtml)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim()
            ?: "Zenkai $tag"
        val bodyHtml = Regex("""<div[^>]*class="[^"]*markdown-body[^"]*"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
            .find(pageHtml)?.groupValues?.get(1).orEmpty()
        val parsedBody = if (bodyHtml.isNotBlank()) {
            bodyHtml
                .replace(Regex("""<h[1-4][^>]*>""", RegexOption.IGNORE_CASE), "\n### ")
                .replace(Regex("""</h[1-4]>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "\n- ")
                .replace(Regex("""</li>""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""<(strong|b)[^>]*>(.*?)</(strong|b)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "**$2**")
                .replace(Regex("""<code[^>]*>(.*?)</code>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "`$1`")
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .lines()
                .map { it.trimEnd() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
        } else ""
        val relDate = Regex("""<relative-time[^>]*datetime="(\d{4}-\d{2}-\d{2})""").find(pageHtml)?.groupValues?.get(1).orEmpty()
        val isPre = isBetaVersionTag(tag) || pageHtml.contains("Pre-release", ignoreCase = true)

        return ZenkaiRelease(
            tag = tag,
            name = titleMatch,
            body = parsedBody,
            date = relDate,
            downloadUrl = apkUrl,
            htmlUrl = finalUrl,
            assetName = apkName,
            assetSizeBytes = 0L,
            isPrerelease = isPre,
        )
    }

    suspend fun fetchRecentReleases(limit: Int = 8, fallbackToWeb: Boolean = true): List<ZenkaiRelease> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "Zenkai-Android-Updater")
                .build()
            apiClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful && raw.startsWith("[")) {
                    val arr = JSONArray(raw)
                    val list = mutableListOf<ZenkaiRelease>()
                    for (i in 0 until arr.length()) {
                        if (list.size >= limit) break
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optBoolean("draft", false)) continue
                        val rel = parseReleaseJson(obj)
                        if (rel.tag.isNotBlank()) list.add(rel)
                    }
                    if (list.isNotEmpty()) return@withContext list
                }
            }
        } catch (_: Exception) {}
        if (!fallbackToWeb) return@withContext emptyList()
        return@withContext try {
            val webReq = Request.Builder()
                .url("https://github.com/$REPO_OWNER/$REPO_NAME/releases")
                .header("User-Agent", "Mozilla/5.0 (Android) ZenkaiUpdater")
                .build()
            val html = apiClient.newCall(webReq).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
            val tags = Regex("""/$REPO_OWNER/$REPO_NAME/releases/tag/([^"?#]+)""")
                .findAll(html)
                .map { it.groupValues[1].trim() }
                .distinct()
                .take(minOf(limit, 5))
                .toList()
            tags.mapNotNull { tag -> runCatching { fetchLatestViaWebHtmlFallback(tag) }.getOrNull() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun updatesDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(base, "updates").apply { if (!exists()) mkdirs() }
    }

    fun getCachedApkFile(context: Context, release: ZenkaiRelease): File? {
        val safeTag = release.tag.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
        val target = File(updatesDir(context), "ZENKAI-$safeTag.apk")
        if (!target.exists() || target.length() < 1_000_000L) return null
        if (release.assetSizeBytes > 0L && target.length() != release.assetSizeBytes) return null
        return if (isValidApkMagic(target)) target else null
    }

    private fun isValidApkMagic(file: File): Boolean = try {
        file.inputStream().use { ins ->
            val hdr = ByteArray(4)
            ins.read(hdr) == 4 && hdr[0] == 0x50.toByte() && hdr[1] == 0x4B.toByte()
        }
    } catch (_: Exception) {
        false
    }

    /**
     * Downloads the APK directly with real-time progress callback `(downloadedBytes, totalBytes)`.
     * Verifies APK/ZIP signature before returning the file cleanly for Android Package Installer.
     */
    suspend fun downloadApk(
        context: Context,
        release: ZenkaiRelease,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        getCachedApkFile(context, release)?.let { cached ->
            val len = cached.length()
            onProgress(len, len)
            return@withContext Result.success(cached)
        }

        val url = release.downloadUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest/download/ZENKAI.apk"

        val safeTag = release.tag.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
        val dir = updatesDir(context)
        // Clean older APKs to keep storage lean
        dir.listFiles()?.forEach { old ->
            if (old.name != "ZENKAI-$safeTag.apk") {
                try { old.delete() } catch (_: Exception) {}
            }
        }
        val partFile = File(dir, "ZENKAI-$safeTag.apk.part")
        val finalFile = File(dir, "ZENKAI-$safeTag.apk")

        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Zenkai-Android-Updater")
                .build()
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty response body"))
                val totalBytes = (body.contentLength().takeIf { it > 0L } ?: release.assetSizeBytes).coerceAtLeast(0L)
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buf = ByteArray(32 * 1024)
                        var lastUiEmitMs = 0L
                        while (coroutineContext.isActive) {
                            val n = input.read(buf)
                            if (n == -1) break
                            output.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            if (now - lastUiEmitMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastUiEmitMs = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        if (!coroutineContext.isActive) {
                            partFile.delete()
                            return@withContext Result.failure(IllegalStateException("Download cancelled"))
                        }
                        output.flush()
                    }
                }

                if (!isValidApkMagic(partFile) || partFile.length() < 1_000_000L) {
                    partFile.delete()
                    return@withContext Result.failure(IllegalStateException("Downloaded file is not a valid APK"))
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(finalFile.length(), finalFile.length())
                Result.success(finalFile)
            }
        } catch (e: Exception) {
            try { partFile.delete() } catch (_: Exception) {}
            Result.failure(e)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun openWebDownload(context: Context, release: ZenkaiRelease) {
        val url = release.downloadUrl?.takeIf { it.isNotBlank() }
            ?: release.htmlUrl?.takeIf { it.isNotBlank() }
            ?: WEB_RELEASES_LATEST_URL
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
