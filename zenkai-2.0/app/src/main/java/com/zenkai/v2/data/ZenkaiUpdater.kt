package com.zenkai.v2.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class ZenkaiUpdateInfo(
    val tag: String,
    val version: String,
    val title: String,
    val changelog: String,
    val apkUrl: String,
    val htmlUrl: String,
    val isNewer: Boolean
)

/**
 * Checks GitHub releases in `Nyyrox/Zenkai` filtered by the `zenkai-tv-` tag prefix
 * so Zenkai TV/Mobile builds receive dedicated release notices and changelogs.
 */
object ZenkaiUpdater {
    private const val RELEASES_API = "https://api.github.com/repos/Nyyrox/Zenkai/releases?per_page=30"
    private const val TAG_PREFIX = "zenkai-tv-"

    private val json = Json { ignoreUnknownKeys = true }
    private val okHttp = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.RESTRICTED_TLS, ConnectionSpec.MODERN_TLS))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    private val http = HttpClient(OkHttp) {
        engine {
            preconfigured = okHttp
        }
    }

    suspend fun checkForUpdate(currentVersion: String): ZenkaiUpdateInfo? = withContext(Dispatchers.IO) {
        val raw = runCatching {
            http.get(RELEASES_API) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "Zenkai-TV/$currentVersion")
            }.bodyAsText()
        }.getOrNull() ?: return@withContext null

        val arr = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
            ?: return@withContext null

        var best: ZenkaiUpdateInfo? = null
        for (el in arr) {
            val obj = el as? JsonObject ?: continue
            val tag = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (!tag.startsWith(TAG_PREFIX, ignoreCase = true)) continue

            val ver = tag.removePrefix(TAG_PREFIX).removePrefix("v").trim()
            val title = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { "Zenkai $ver" }
            val body = (obj["body"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val htmlUrl = (obj["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()

            var apkUrl = ""
            val assets = obj["assets"] as? JsonArray
            if (assets != null) {
                for (aEl in assets) {
                    val aObj = aEl as? JsonObject ?: continue
                    val name = (aObj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val dl = (aObj["browser_download_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                        apkUrl = dl
                        if (name.contains("zenkai-tv", ignoreCase = true)) break
                    }
                }
            }

            val candidate = ZenkaiUpdateInfo(
                tag = tag,
                version = ver,
                title = title,
                changelog = body,
                apkUrl = apkUrl.ifBlank { htmlUrl },
                htmlUrl = htmlUrl,
                isNewer = isNewerVersion(ver, currentVersion)
            )
            if (best == null || isNewerVersion(candidate.version, best.version)) {
                best = candidate
            }
        }
        best
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "zenkai-tv-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty APK response")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) {
                onProgress(100)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(permIntent)
                } else {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        outFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(installIntent)
                }
            }
        }
    }
}
