package com.nyyrox.aniverse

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

/**
 * Global uncaught exception handler that captures crashes, writes a formatted
 * crash report to disk, and launches [CrashActivity] in a separate `:crash`
 * process so users can copy, share, or restart the app immediately.
 */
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
        private const val CRASH_FILE_NAME = "last_crash.txt"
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

        private fun isCrashProcess(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return ApplicationProcessNameCompat.get()?.endsWith(":crash") == true
            }
            val pid = Process.myPid()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            return am.runningAppProcesses?.any { it.pid == pid && it.processName.endsWith(":crash") } == true
        }

        private object ApplicationProcessNameCompat {
            fun get(): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                android.app.Application.getProcessName()
            } else {
                null
            }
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
            val stackTrace = Log.getStackTraceString(throwable).ifBlank { throwable.toString() }

            val runtimeLogs = runCatching {
                com.nyyrox.aniverse.data.CommunityErrorReporter.captureRuntimeLogcat(150)
            }.getOrNull()
            val recentErrors = runCatching {
                com.nyyrox.aniverse.data.CommunityErrorReporter.getRecentLogsBlock(25)
            }.getOrNull()

            return buildString {
                appendLine("App: Zenkai $versionName ($versionCode)")
                appendLine("Time: $timestamp")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Thread: ${thread.name}")
                appendLine()
                appendLine(stackTrace)
                if (!recentErrors.isNullOrBlank()) {
                    appendLine()
                    appendLine("=== RECENT ERROR LOGS ===")
                    appendLine(recentErrors)
                }
                if (!runtimeLogs.isNullOrBlank()) {
                    appendLine()
                    appendLine("=== RUNTIME LOGCAT ===")
                    appendLine(runtimeLogs)
                }
            }
        }
    }
}
