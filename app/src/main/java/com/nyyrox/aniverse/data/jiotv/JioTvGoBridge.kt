package com.nyyrox.aniverse.data.jiotv

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Low-level process bridge that executes the pinned JioTV-Go binary directly
 * from applicationInfo.nativeLibraryDir (SELinux W^X compliant on Android 10-15+).
 *
 * Binds strictly to 127.0.0.1 and redacts sensitive values from captured logs.
 */
class JioTvGoBridge(private val context: Context) {

    companion object {
        private const val TAG = "JioTvGoBridge"
        private const val MAX_LOG_LINES = 120

        private val REDACT_PATTERNS = listOf(
            Regex("""(?i)(token|cookie|authorization|bearer|otp|auth|sso|refresh|access)[=:\s]+[^\s,;'"&]+"""),
            Regex("""\b\d{10,12}\b"""), // Indian mobile numbers
            Regex("""\b\d{4,6}\b""")    // OTP codes
        )

        fun redact(line: String): String {
            var out = line
            for (pattern in REDACT_PATTERNS) {
                out = pattern.replace(out) { m ->
                    val key = m.groupValues.getOrNull(1)
                    if (!key.isNullOrBlank()) "$key=[REDACTED]" else "[REDACTED]"
                }
            }
            return out
        }
    }

    private val lock = Any()
    @Volatile
    private var process: Process? = null
    private var stdoutThread: Thread? = null
    private var stderrThread: Thread? = null
    private val recentLogs = ArrayDeque<String>(MAX_LOG_LINES)

    fun resolveBinaryFile(): File {
        return File(context.applicationInfo.nativeLibraryDir, JioTvConstants.BINARY_NAME)
    }

    fun resolveWorkDir(): File {
        return File(context.filesDir, JioTvConstants.STORE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun resolveLogDir(): File {
        return File(resolveWorkDir(), JioTvConstants.LOG_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun isBinaryAvailable(): Boolean {
        val f = resolveBinaryFile()
        return f.exists() && f.isFile && f.length() > 0L
    }

    fun supportedAbis(): List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()

    fun isProcessAlive(): Boolean = process?.isAlive == true

    fun currentPid(): Long? {
        val p = process ?: return null
        return runCatching {
            val field = p.javaClass.getDeclaredField("pid")
            field.isAccessible = true
            (field.get(p) as? Int)?.toLong()
        }.getOrNull()
    }

    fun getRecentLogs(): List<String> = synchronized(recentLogs) { recentLogs.toList() }

    private fun appendLog(source: String, line: String) {
        val safe = redact(line)
        synchronized(recentLogs) {
            if (recentLogs.size >= MAX_LOG_LINES) recentLogs.removeFirst()
            recentLogs.addLast("[$source] $safe")
        }
        Log.d(TAG, "[$source] $safe")
    }

    fun start(
        config: JioTvConfig,
        onUnexpectedExit: (exitCode: Int?) -> Unit
    ): Result<Long?> = synchronized(lock) {
        if (process?.isAlive == true) {
            return Result.success(currentPid())
        }

        val binary = resolveBinaryFile()
        if (!binary.exists() || !binary.isFile) {
            return Result.failure(
                IllegalStateException(
                    "JioTV-Go binary missing at ${binary.absolutePath} (ABIs: ${supportedAbis().joinToString()})"
                )
            )
        }
        if (!binary.canExecute()) {
            runCatching { binary.setExecutable(true, true) }
        }

        val workDir = resolveWorkDir()
        val logDir = resolveLogDir()
        val safeHost = JioTvConstants.LOCAL_HOST // Enforce localhost-only binding

        val command = listOf(
            binary.absolutePath,
            "--skip-update-check",
            "serve",
            "--host",
            safeHost,
            "--port",
            config.port.toString()
        )

        val pb = ProcessBuilder(command)
            .directory(workDir)
            .redirectErrorStream(false)

        pb.environment().apply {
            put("HOME", workDir.absolutePath)
            put("JIOTV_PATH_PREFIX", workDir.absolutePath)
            put("JIOTV_LOG_PATH", logDir.absolutePath)
            put("JIOTV_LOG_TO_STDOUT", "true")
            put("JIOTV_EPG", config.enableEpg.toString())
            put("JIOTV_DEBUG", config.debugLogs.toString())
            put("JIOTV_DRM", "false")
            put("JIOTV_DISABLE_LOGOUT", "false")
            put("JIOTV_DISABLE_URL_ENCRYPTION", "false")
        }

        return runCatching {
            synchronized(recentLogs) { recentLogs.clear() }
            val proc = pb.start()
            process = proc
            val pid = currentPid()
            appendLog("SYS", "Started JioTV-Go ${JioTvConstants.PINNED_VERSION} on $safeHost:${config.port} (pid=${pid ?: "unknown"})")

            stdoutThread = Thread({
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).useLines { lines ->
                        lines.forEach { appendLog("OUT", it) }
                    }
                }
            }, "jiotv-go-stdout").apply { isDaemon = true; start() }

            stderrThread = Thread({
                runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream)).useLines { lines ->
                        lines.forEach { appendLog("ERR", it) }
                    }
                }
            }, "jiotv-go-stderr").apply { isDaemon = true; start() }

            Thread({
                val exit = runCatching { proc.waitFor() }.getOrNull()
                val wasCurrent = synchronized(lock) {
                    if (process === proc) {
                        process = null
                        true
                    } else {
                        false
                    }
                }
                if (wasCurrent) {
                    appendLog("SYS", "JioTV-Go exited with code=${exit ?: "unknown"}")
                    onUnexpectedExit(exit)
                }
            }, "jiotv-go-wait").apply { isDaemon = true; start() }

            pid
        }
    }

    fun stop(graceMs: Long = 1500L) = synchronized(lock) {
        val proc = process ?: return
        process = null
        appendLog("SYS", "Stopping JioTV-Go process")
        runCatching {
            proc.destroy()
            if (!proc.waitFor(graceMs, TimeUnit.MILLISECONDS)) {
                proc.destroyForcibly()
                proc.waitFor(500L, TimeUnit.MILLISECONDS)
            }
        }
        stdoutThread?.interrupt()
        stderrThread?.interrupt()
        stdoutThread = null
        stderrThread = null
    }
}
