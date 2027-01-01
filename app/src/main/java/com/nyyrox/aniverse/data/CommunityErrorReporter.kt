package com.nyyrox.aniverse.data

import android.content.Context
import android.os.Build
import android.os.Process
import com.nyyrox.aniverse.BuildConfig
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class ReportSendResult {
    data class Sent(val attachmentUrl: String?) : ReportSendResult()
    data class NotLoggedIn(val reportText: String, val compressedZip: File?) : ReportSendResult()
    data class Failed(val reportText: String, val compressedZip: File?, val error: String?) : ReportSendResult()
}

/**
 * Collects recent runtime/extension error logs + Android logcat runtime logs,
 * compresses them into `report.txt` inside a `.zip` archive, and submits reports
 * directly into the Community "Error Reports" channel in Supabase.
 */
object CommunityErrorReporter {
    private const val MAX_ENTRIES = 60
    private val recentLogs = ConcurrentLinkedDeque<String>()
    private val httpClient = OkHttpClient()

    fun logError(tag: String, message: String, throwable: Throwable? = null) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val errSuffix = throwable?.let { " | ${it.javaClass.simpleName}: ${it.message.orEmpty()}" }.orEmpty()
        val line = "[$ts][$tag] $message$errSuffix".take(400)
        recentLogs.addLast(line)
        while (recentLogs.size > MAX_ENTRIES) {
            recentLogs.pollFirst()
        }
    }

    fun getRecentLogsBlock(maxLines: Int = 25): String {
        val list = recentLogs.toList().takeLast(maxLines)
        if (list.isNotEmpty()) return list.joinToString("\n")
        val logcatTail = captureRuntimeLogcat(maxLines)
        return if (logcatTail.startsWith("(empty") || logcatTail.startsWith("(logcat unavailable")) {
            "(no recent in-app error events recorded)"
        } else {
            logcatTail.lines().takeLast(maxLines).joinToString("\n")
        }
    }

    fun captureRuntimeLogcat(maxLines: Int = 250): String {
        return try {
            val pid = Process.myPid()
            val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", maxLines.toString(), "--pid=$pid"))
            val text = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            proc.waitFor()
            text.ifBlank { "(empty logcat buffer)" }
        } catch (e: Exception) {
            "(logcat unavailable: ${e.message})"
        }
    }

    fun buildFullReportText(
        context: Context?,
        title: String,
        summary: String,
        includeLogs: Boolean = true
    ): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        val deviceInfo = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"
        val lastCrash = context?.let { ctx ->
            runCatching {
                val f = File(ctx.filesDir, "last_crash.txt")
                if (f.exists()) f.readText().take(4000) else null
            }.getOrNull()
        }

        return buildString {
            appendLine("=== ZENKAI ISSUE REPORT ===")
            appendLine("Title: $title")
            appendLine("Time: $ts")
            appendLine("Device: $deviceInfo")
            appendLine()
            appendLine("=== SUMMARY ===")
            appendLine(summary.trim())
            if (includeLogs) {
                appendLine()
                appendLine("=== RECENT ERROR LOGS ===")
                appendLine(getRecentLogsBlock(MAX_ENTRIES))
                if (!lastCrash.isNullOrBlank()) {
                    appendLine()
                    appendLine("=== LAST CRASH LOG ===")
                    appendLine(lastCrash)
                }
                appendLine()
                appendLine("=== RUNTIME LOGCAT ===")
                appendLine(captureRuntimeLogcat(250))
            }
        }
    }

    fun compressReportToZipBytes(reportText: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("report.txt"))
            zos.write(reportText.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    fun createCompressedReportFile(cacheDir: File, reportText: String): File? {
        return runCatching {
            val dir = File(cacheDir, "reports").apply { mkdirs() }
            val outFile = File(dir, "zenkai_report_${System.currentTimeMillis()}.zip")
            outFile.writeBytes(compressReportToZipBytes(reportText))
            outFile
        }.getOrNull()
    }

    fun isLoggedIn(vm: MainViewModel?): Boolean {
        val uid = (vm?.authState as? AuthState.LoggedIn)?.userId
            ?: vm?.supabaseRepo?.getCurrentUserId()
            ?: vm?.userProfile?.id?.takeIf {
                it.isNotBlank() && it != "null" && it != "guest"
            }
        val token = vm?.supabaseRepo?.getAuthToken()
        return !uid.isNullOrBlank() && !token.isNullOrBlank()
    }

    private fun uploadReportAttachment(
        uid: String,
        token: String,
        reportText: String
    ): String? {
        val zipBytes = compressReportToZipBytes(reportText)
        val ts = System.currentTimeMillis()

        // Try compressed report.zip first, fall back to plain report.txt if bucket restricts zip MIME
        val candidates = listOf(
            Triple("${uid}_report_$ts.zip", "application/zip", zipBytes),
            Triple("${uid}_report_$ts.txt", "text/plain", reportText.toByteArray(Charsets.UTF_8))
        )
        for ((fileName, mime, bytes) in candidates) {
            try {
                val uploadUrl = "${SupabaseManager.SUPABASE_URL}/storage/v1/object/user_uploads/$fileName"
                val req = Request.Builder()
                    .url(uploadUrl)
                    .addHeader("apikey", SupabaseManager.ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Content-Type", mime)
                    .post(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        return "${SupabaseManager.SUPABASE_URL}/storage/v1/object/public/user_uploads/$fileName"
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    suspend fun sendReportWithAttachment(
        context: Context,
        vm: MainViewModel?,
        title: String,
        summary: String,
        includeLogs: Boolean = true,
        mediaId: String? = null,
        mediaTitle: String? = null
    ): ReportSendResult = withContext(Dispatchers.IO) {
        val fullReportText = buildFullReportText(context, title, summary, includeLogs)
        val zipFile = createCompressedReportFile(context.cacheDir, fullReportText)

        val uid = (vm?.authState as? AuthState.LoggedIn)?.userId
            ?: vm?.supabaseRepo?.getCurrentUserId()
            ?: vm?.userProfile?.id?.takeIf {
                it.isNotBlank() && it != "null" && it != "guest"
            }
        val token = vm?.supabaseRepo?.getAuthToken()
        if (uid.isNullOrBlank() || token.isNullOrBlank()) {
            return@withContext ReportSendResult.NotLoggedIn(fullReportText, zipFile)
        }

        try {
            val attachmentUrl = if (includeLogs) uploadReportAttachment(uid, token, fullReportText) else null

            val profile = vm?.cloudProfile
            val rawName = profile?.username?.takeIf { it.isNotBlank() }
                ?: vm?.userProfile?.username?.takeIf { it.isNotBlank() && !it.equals("Guest", true) }
                ?: "Zenkai User"
            val formattedAuthor = if (rawName.startsWith("@")) rawName else "@$rawName"
            val avatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            val frame = profile?.frame?.takeIf { it.isNotBlank() }

            val deviceInfo = "v${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (${Build.MODEL})"
            val postContent = buildString {
                appendLine(summary.trim())
                appendLine("Device: $deviceInfo")
                if (!attachmentUrl.isNullOrBlank()) {
                    appendLine("Report Archive (report.txt): $attachmentUrl")
                }
                if (includeLogs) {
                    appendLine("--- Error Logs ---")
                    append(getRecentLogsBlock(10))
                }
            }.take(1900)

            val payload = JSONObject().apply {
                put("user_id", uid)
                put("title", title.take(80))
                put("content", postContent)
                put("username", formattedAuthor)
                put("avatar_url", avatar ?: JSONObject.NULL)
                put("frame", frame ?: JSONObject.NULL)
                put("category", "Error Reports")
                put("anime_title", mediaTitle ?: JSONObject.NULL)
                put("anime_id", mediaId ?: JSONObject.NULL)
                put("anime_image", JSONObject.NULL)
                put("likes", 0)
                put("pinned", false)
                put("edited", false)
            }

            val token = vm?.supabaseRepo?.getAuthToken()
            val authHeader = if (!token.isNullOrBlank()) "Bearer $token" else "Bearer ${SupabaseManager.ANON_KEY}"
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/community_posts")
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", authHeader)
                .header("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    ReportSendResult.Sent(attachmentUrl)
                } else {
                    ReportSendResult.Failed(fullReportText, zipFile, "HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            ReportSendResult.Failed(fullReportText, zipFile, e.message)
        }
    }

    suspend fun sendToCommunityErrorReports(
        vm: MainViewModel?,
        title: String,
        summary: String,
        includeLogs: Boolean = true,
        mediaId: String? = null,
        mediaTitle: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val uid = (vm?.authState as? AuthState.LoggedIn)?.userId
                ?: vm?.supabaseRepo?.getCurrentUserId()
                ?: vm?.userProfile?.id?.takeIf {
                    it.isNotBlank() && it != "null" && it != "guest"
                }
            val profile = vm?.cloudProfile
            val rawName = profile?.username?.takeIf { it.isNotBlank() }
                ?: vm?.userProfile?.username?.takeIf { it.isNotBlank() && !it.equals("Guest", true) }
                ?: "Zenkai User"
            val formattedAuthor = if (rawName.startsWith("@")) rawName else "@$rawName"
            val avatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            val frame = profile?.frame?.takeIf { it.isNotBlank() }

            val deviceInfo = "v${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (${Build.MODEL})"
            val fullContent = buildString {
                appendLine(summary.trim())
                appendLine("Device: $deviceInfo")
                if (includeLogs) {
                    appendLine("--- Logs ---")
                    append(getRecentLogsBlock())
                }
            }.take(1800)

            val payload = JSONObject().apply {
                if (!uid.isNullOrBlank()) put("user_id", uid)
                put("title", title.take(80))
                put("content", fullContent)
                put("username", formattedAuthor)
                put("avatar_url", avatar ?: JSONObject.NULL)
                put("frame", frame ?: JSONObject.NULL)
                put("category", "Error Reports")
                put("anime_title", mediaTitle ?: JSONObject.NULL)
                put("anime_id", mediaId ?: JSONObject.NULL)
                put("anime_image", JSONObject.NULL)
                put("likes", 0)
                put("pinned", false)
                put("edited", false)
            }

            val token = vm?.supabaseRepo?.getAuthToken()
            val authHeader = if (!token.isNullOrBlank()) "Bearer $token" else "Bearer ${SupabaseManager.ANON_KEY}"
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/community_posts")
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", authHeader)
                .header("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }
}
