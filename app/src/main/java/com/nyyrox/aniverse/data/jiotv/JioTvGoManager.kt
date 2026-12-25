package com.nyyrox.aniverse.data.jiotv

import android.content.Context
import android.os.Process as AndroidProcess
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * Process supervisor for the embedded JioTV-Go v3.22.0 localhost server.
 * Handles duplicate-process prevention, port selection, health checks,
 * unexpected termination detection, and bounded auto-restart.
 */
object JioTvGoManager {

    private const val TAG = "JioTvGoManager"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _state = MutableStateFlow<JioTvServerState>(JioTvServerState.Stopped)
    val state: StateFlow<JioTvServerState> = _state.asStateFlow()

    @Volatile
    private var bridge: JioTvGoBridge? = null
    @Volatile
    private var activeConfig: JioTvConfig = JioTvConfig()
    @Volatile
    private var userRequestedStop: Boolean = false
    @Volatile
    private var restartAttempts: Int = 0
    private var watchdogJob: Job? = null

    private val healthClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .build()
    }

    private fun getOrCreateBridge(context: Context): JioTvGoBridge {
        val existing = bridge
        if (existing != null) return existing
        return JioTvGoBridge(context.applicationContext).also { bridge = it }
    }

    fun getActiveBaseUrl(): String? {
        return (_state.value as? JioTvServerState.Running)?.baseUrl
    }

    fun getRecentLogs(context: Context): List<String> = getOrCreateBridge(context).getRecentLogs()

    fun isBinaryAvailable(context: Context): Boolean = getOrCreateBridge(context).isBinaryAvailable()

    suspend fun start(
        context: Context,
        config: JioTvConfig = JioTvConfig()
    ): JioTvServerState = mutex.withLock {
        val appContext = context.applicationContext
        val br = getOrCreateBridge(appContext)
        userRequestedStop = false
        activeConfig = config.copy(host = JioTvConstants.LOCAL_HOST)

        // Reuse already-running managed instance (prevents duplicate processes)
        val cur = _state.value
        if (cur is JioTvServerState.Running && br.isProcessAlive()) {
            val h = checkHealth(cur.baseUrl)
            if (h.isHealthy) return@withLock cur
        }

        if (!br.isBinaryAvailable()) {
            val err = JioTvServerState.Error(
                message = "Embedded JioTV-Go binary (${JioTvConstants.BINARY_NAME}) is not packaged for ABI: ${br.supportedAbis().joinToString()}",
                binaryMissing = true
            )
            _state.value = err
            return@withLock err
        }

        // Clean up any stale PID recorded from an earlier process crash
        cleanupStalePid(br)

        // Pick localhost port (prefer configured port, otherwise first free fallback)
        val targetPort = selectAvailablePort(activeConfig.port)
        activeConfig = activeConfig.copy(port = targetPort)
        restartAttempts = 0

        return@withLock launchInternal(appContext, br, attempt = 1)
    }

    private suspend fun launchInternal(
        appContext: Context,
        br: JioTvGoBridge,
        attempt: Int
    ): JioTvServerState {
        _state.value = JioTvServerState.Starting(activeConfig.port, attempt)

        val startResult = br.start(activeConfig) { exitCode ->
            if (!userRequestedStop) {
                scope.launch { handleUnexpectedExit(appContext, br, exitCode) }
            }
        }

        val pid = startResult.getOrElse { t ->
            val err = JioTvServerState.Error(t.message ?: "Failed to launch JioTV-Go process")
            _state.value = err
            return err
        }

        writePidFile(br, pid)

        // Poll health endpoint until ready or timeout
        val deadline = System.currentTimeMillis() + JioTvConstants.HEALTH_STARTUP_TIMEOUT_MS
        var lastHealth = JioTvHealthStatus(isHealthy = false, error = "Timed out waiting for server")
        while (System.currentTimeMillis() < deadline) {
            if (!br.isProcessAlive()) {
                clearPidFile(br)
                val err = JioTvServerState.Error("JioTV-Go exited during startup")
                _state.value = err
                return err
            }
            val h = checkHealth(activeConfig.baseUrl)
            lastHealth = h
            if (h.isHealthy) {
                val running = JioTvServerState.Running(
                    port = activeConfig.port,
                    baseUrl = activeConfig.baseUrl,
                    pid = pid,
                    startedAtMs = System.currentTimeMillis(),
                    httpCode = h.httpCode
                )
                _state.value = running
                startWatchdog(appContext, br)
                return running
            }
            delay(JioTvConstants.HEALTH_POLL_INTERVAL_MS)
        }

        br.stop()
        clearPidFile(br)
        val err = JioTvServerState.Error(lastHealth.error ?: "JioTV-Go health check timed out")
        _state.value = err
        return err
    }

    private suspend fun handleUnexpectedExit(
        appContext: Context,
        br: JioTvGoBridge,
        exitCode: Int?
    ) = mutex.withLock {
        if (userRequestedStop) return@withLock
        clearPidFile(br)

        if (restartAttempts < JioTvConstants.MAX_AUTO_RESTARTS) {
            restartAttempts++
            val backoffMs = 1500L * (1L shl (restartAttempts - 1))
            _state.value = JioTvServerState.Crashed(
                exitCode = exitCode,
                restartAttempt = restartAttempts,
                message = "Server stopped unexpectedly (code=${exitCode ?: "?"}). Restarting in ${backoffMs / 1000.0}s..."
            )
            delay(backoffMs)
            if (!userRequestedStop) {
                launchInternal(appContext, br, attempt = restartAttempts + 1)
            }
        } else {
            _state.value = JioTvServerState.Error(
                message = "JioTV-Go crashed repeatedly (exit code=${exitCode ?: "?"}). Tap Retry to restart."
            )
        }
    }

    private fun startWatchdog(appContext: Context, br: JioTvGoBridge) {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive && !userRequestedStop) {
                delay(JioTvConstants.WATCHDOG_INTERVAL_MS)
                val cur = _state.value
                if (cur !is JioTvServerState.Running) break
                if (!br.isProcessAlive()) {
                    handleUnexpectedExit(appContext, br, null)
                    break
                }
            }
        }
    }

    suspend fun stop(context: Context? = null) = mutex.withLock {
        userRequestedStop = true
        watchdogJob?.cancel()
        watchdogJob = null
        val br = bridge ?: context?.let { getOrCreateBridge(it.applicationContext) }
        if (br != null) {
            br.stop()
            clearPidFile(br)
        }
        _state.value = JioTvServerState.Stopped
    }

    suspend fun checkHealth(baseUrl: String = activeConfig.baseUrl): JioTvHealthStatus =
        withContext(Dispatchers.IO) {
            val t0 = System.currentTimeMillis()
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/channels")
                    .get()
                    .build()
                healthClient.newCall(req).execute().use { resp ->
                    val ms = System.currentTimeMillis() - t0
                    // Any HTTP response (200/302/401/403) proves the Fiber HTTP server is bound & responding
                    JioTvHealthStatus(
                        isHealthy = resp.code in 200..499,
                        httpCode = resp.code,
                        latencyMs = ms
                    )
                }
            }.getOrElse { e ->
                JioTvHealthStatus(
                    isHealthy = false,
                    latencyMs = System.currentTimeMillis() - t0,
                    error = e.message
                )
            }
        }

    private fun selectAvailablePort(preferred: Int): Int {
        if (isPortFree(preferred)) return preferred
        for (p in JioTvConstants.FALLBACK_PORTS) {
            if (isPortFree(p)) return p
        }
        return preferred
    }

    private fun isPortFree(port: Int): Boolean {
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(JioTvConstants.LOCAL_HOST, port), 250)
                false
            }
        }.getOrDefault(true)
    }

    private fun pidFile(br: JioTvGoBridge): File = File(br.resolveWorkDir(), JioTvConstants.PID_FILE_NAME)

    private fun writePidFile(br: JioTvGoBridge, pid: Long?) {
        if (pid == null || pid <= 0L) return
        runCatching { pidFile(br).writeText(pid.toString()) }
    }

    private fun clearPidFile(br: JioTvGoBridge) {
        runCatching { pidFile(br).delete() }
    }

    private fun cleanupStalePid(br: JioTvGoBridge) {
        val f = pidFile(br)
        if (!f.exists()) return
        val oldPid = runCatching { f.readText().trim().toInt() }.getOrNull()
        if (oldPid != null && oldPid > 0 && oldPid != AndroidProcess.myPid()) {
            runCatching {
                val cmdline = File("/proc/$oldPid/cmdline").readText()
                if (cmdline.contains(JioTvConstants.BINARY_NAME)) {
                    AndroidProcess.killProcess(oldPid)
                    Log.d(TAG, "Cleaned up stale JioTV-Go process pid=$oldPid")
                }
            }
        }
        clearPidFile(br)
    }
}
