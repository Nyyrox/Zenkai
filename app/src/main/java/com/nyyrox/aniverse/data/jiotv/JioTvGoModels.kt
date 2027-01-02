package com.nyyrox.aniverse.data.jiotv

object JioTvConstants {
    const val PINNED_VERSION = "v3.22.0"
    const val BINARY_NAME = "libjiotv_go.so"
    const val BINARY_SHA256_ARM64 = "cbd0aa985f10806f409960078b4604011e2da6c3526a6c31421f082d5edcdf88"
    const val UPSTREAM_REPO_URL = "https://github.com/JioTV-Go/jiotv_go"
    const val ANDROID_REF_REPO_URL = "https://github.com/JioTV-Go/jiotv_go_app"
    const val DEVELOPER_TELEGRAM_URL = "https://t.me/StreamverseOfc"
    const val LICENSE_NAME = "CC-BY-4.0"

    const val LOCAL_HOST = "127.0.0.1"
    const val DEFAULT_PORT = 5001
    val FALLBACK_PORTS = 5002..5010

    const val STORE_DIR_NAME = "jiotv_go"
    const val LOG_DIR_NAME = "logs"
    const val PID_FILE_NAME = "jiotv_go.pid"

    const val MAX_AUTO_RESTARTS = 3
    const val HEALTH_POLL_INTERVAL_MS = 400L
    const val HEALTH_STARTUP_TIMEOUT_MS = 12_000L
    const val WATCHDOG_INTERVAL_MS = 4_000L
}

data class JioTvConfig(
    val host: String = JioTvConstants.LOCAL_HOST,
    val port: Int = JioTvConstants.DEFAULT_PORT,
    val enableEpg: Boolean = true,
    val debugLogs: Boolean = false
) {
    val baseUrl: String
        get() = "http://$host:$port"
}

sealed class JioTvServerState {
    data object Stopped : JioTvServerState()
    data class Starting(val port: Int, val attempt: Int = 1) : JioTvServerState()
    data class Running(
        val port: Int,
        val baseUrl: String,
        val pid: Long?,
        val startedAtMs: Long,
        val httpCode: Int
    ) : JioTvServerState()
    data class Crashed(
        val exitCode: Int?,
        val restartAttempt: Int,
        val message: String
    ) : JioTvServerState()
    data class Error(
        val message: String,
        val binaryMissing: Boolean = false
    ) : JioTvServerState()
}

data class JioTvHealthStatus(
    val isHealthy: Boolean,
    val httpCode: Int = -1,
    val latencyMs: Long = 0L,
    val error: String? = null
)

enum class JioTvQuality(val label: String, val pathSegment: String?) {
    AUTO("Auto", null),
    HIGH("High", "high"),
    MEDIUM("Medium", "medium"),
    LOW("Low", "low")
}

data class JioTvChannel(
    val id: String,
    val name: String,
    val category: String,
    val language: String,
    val logoUrl: String,
    val streamUrl: String,
    val isHd: Boolean = false,
    val isCatchupAvailable: Boolean = false
) {
    fun urlForQuality(baseUrl: String, quality: JioTvQuality): String {
        val cleanBase = baseUrl.trimEnd('/')
        return when (quality.pathSegment) {
            null -> "$cleanBase/live/$id"
            else -> "$cleanBase/live/${quality.pathSegment}/$id"
        }
    }
}

data class JioTvEpgProgramme(
    val channelId: String,
    val title: String,
    val description: String,
    val startMs: Long,
    val endMs: Long
) {
    fun progressAt(nowMs: Long): Float {
        val dur = (endMs - startMs).coerceAtLeast(1L)
        return ((nowMs - startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }
}

data class JioTvChannelGuide(
    val now: JioTvEpgProgramme? = null,
    val next: JioTvEpgProgramme? = null
)

sealed class JioTvAuthState {
    data object Unknown : JioTvAuthState()
    data object LoggedOut : JioTvAuthState()
    data class OtpSent(val maskedNumber: String) : JioTvAuthState()
    data object LoggedIn : JioTvAuthState()
    data class Error(val message: String) : JioTvAuthState()
}
