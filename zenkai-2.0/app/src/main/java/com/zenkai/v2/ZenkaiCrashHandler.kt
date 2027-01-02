package com.zenkai.v2

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

class ZenkaiCrashHandler private constructor(
    private val appContext: Context,
    private val previousHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val report = buildCrashReport(appContext, thread, throwable)
            val crashFile = File(appContext.filesDir, CRASH_FILE_NAME)
            runCatching { crashFile.writeText(report) }

            val intent = Intent(appContext, CrashActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(EXTRA_CRASH_LOG, report.take(MAX_INTENT_LOG_CHARS))
                putExtra(EXTRA_CRASH_FILE_PATH, crashFile.absolutePath)
            }
            appContext.startActivity(intent)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to launch CrashActivity", e)
            previousHandler?.uncaughtException(thread, throwable)
            return
        }

        Process.killProcess(Process.myPid())
        exitProcess(10)
    }

    companion object {
        private const val TAG = "ZenkaiCrashHandler"
        const val CRASH_FILE_NAME = "last_crash.txt"
        private const val MAX_INTENT_LOG_CHARS = 64_000

        const val EXTRA_CRASH_LOG = "extra_crash_log"
        const val EXTRA_CRASH_FILE_PATH = "extra_crash_file_path"

        fun install(context: Context) {
            val appCtx = context.applicationContext
            if (isCrashProcess(appCtx)) return
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is ZenkaiCrashHandler) return
            Thread.setDefaultUncaughtExceptionHandler(ZenkaiCrashHandler(appCtx, current))
        }

        fun readLastCrash(context: Context): String? {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (!file.exists()) return null
            return runCatching { file.readText().takeIf { it.isNotBlank() } }.getOrNull()
        }

        fun clearLastCrash(context: Context) {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists()) runCatching { file.delete() }
        }

        private fun isCrashProcess(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return android.app.Application.getProcessName().endsWith(":crash")
            }
            val pid = Process.myPid()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            @Suppress("DEPRECATION")
            return am.runningAppProcesses?.any { it.pid == pid && it.processName.endsWith(":crash") } == true
        }

        fun buildCrashReport(context: Context, thread: Thread, throwable: Throwable): String {
            val pkgInfo = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }.getOrNull()
            val versionName = pkgInfo?.versionName ?: BuildConfig.VERSION_NAME
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.longVersionCode ?: BuildConfig.VERSION_CODE.toLong()
            } else {
                @Suppress("DEPRECATION")
                (pkgInfo?.versionCode ?: BuildConfig.VERSION_CODE).toLong()
            }
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
            val rawTrace = Log.getStackTraceString(throwable).ifBlank { throwable.toString() }
            val stackTrace = rawTrace
                .replace(Regex("""(?i)(token|api_key|w_payload|pk|tok|auth)=[^&\s]+"""), "$1=[REDACTED]")
                .replace(Regex("""https?://[^\s)]+"""), "[REDACTED_URL]")

            return buildString {
                appendLine("=== ZENKAI 2.0 CRASH REPORT ===")
                appendLine("App: Zenkai $versionName ($versionCode)")
                appendLine("Time: $timestamp")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Thread: ${thread.name}")
                appendLine()
                appendLine(stackTrace)
            }
        }
    }
}
