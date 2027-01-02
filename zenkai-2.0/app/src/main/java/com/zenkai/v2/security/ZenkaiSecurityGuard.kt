package com.zenkai.v2.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

data class SecurityPosture(
    val signatureValid: Boolean,
    val signatureSha256: String,
    val isDebuggable: Boolean,
    val isDebuggerAttached: Boolean,
    val rootIndicatorsFound: Boolean,
    val hookingIndicatorsFound: Boolean,
    val keystoreActive: Boolean
)

/**
 * Runtime integrity, APK signing certificate verification, and risk-posture
 * inspector. Never blocks legitimate users via false positives; reports posture
 * for diagnostics and server-side verification.
 */
object ZenkaiSecurityGuard {
    private const val EXPECTED_RELEASE_CERT_SHA256 =
        "8807EA1D92E1AF8FA8DC7F8D4BB81A53FC40EB54D85BB192A82FC1B46EF614F4"

    fun inspect(context: Context): SecurityPosture {
        val sigSha = getSigningCertSha256(context)
        val sigValid = sigSha.equals(EXPECTED_RELEASE_CERT_SHA256, ignoreCase = true)
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val debugger = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val rootFound = checkRootIndicators()
        val hookFound = checkHookingIndicators()
        val ksOk = runCatching {
            val probe = ZenkaiKeystoreCrypto.encryptString("zenkai_probe")
            probe.isNotBlank() && ZenkaiKeystoreCrypto.decryptString(probe) == "zenkai_probe"
        }.getOrDefault(false)

        return SecurityPosture(
            signatureValid = sigValid,
            signatureSha256 = sigSha,
            isDebuggable = isDebuggable,
            isDebuggerAttached = debugger,
            rootIndicatorsFound = rootFound,
            hookingIndicatorsFound = hookFound,
            keystoreActive = ksOk
        )
    }

    @Suppress("DEPRECATION")
    fun getSigningCertSha256(context: Context): String = runCatching {
        val pm = context.packageManager
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return@runCatching ""
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.joinToString("") { "%02X".format(it) }
    }.getOrDefault("")

    private fun checkRootIndicators(): Boolean {
        val paths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/data/adb/magisk"
        )
        return paths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    private fun checkHookingIndicators(): Boolean = runCatching {
        val maps = File("/proc/self/maps").takeIf { it.canRead() }?.readText().orEmpty().lowercase()
        maps.contains("frida") || maps.contains("xposed") || maps.contains("lsposed") || maps.contains("substrate")
    }.getOrDefault(false)
}
