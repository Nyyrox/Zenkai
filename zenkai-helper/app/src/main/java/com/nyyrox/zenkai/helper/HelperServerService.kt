package com.nyyrox.zenkai.helper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HelperServerService : Service() {

    companion object {
        const val CHANNEL_ID = "zenkai_helper_service"
        const val NOTIFICATION_ID = 48912
        const val ACTION_START = "com.nyyrox.zenkai.helper.START"
        const val ACTION_STOP = "com.nyyrox.zenkai.helper.STOP"

        fun start(context: Context) {
            val intent = Intent(context, HelperServerService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, HelperServerService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var maintenanceJob: Job? = null
    private var netCallback: ConnectivityManager.NetworkCallback? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        HelperHttpServer.attachContext(applicationContext)
        ensureChannel()
        acquireWifiLock()
        registerNetworkWatcher()
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "ZenkaiHelper::LanBridgeLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            maintenanceJob?.cancel()
            HelperHttpServer.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        HelperHttpServer.start()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
        startMaintenanceLoop()
        return START_STICKY
    }

    private fun startMaintenanceLoop() {
        if (maintenanceJob?.isActive == true) return
        maintenanceJob = serviceScope.launch {
            // Immediate background token + dynamic provider URLs warm-up
            runCatching { HelperMovieBoxResolver.ensureFreshTokenInBackground() }
            runCatching { HelperCloudStreamExtractor.getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl") }
            while (isActive) {
                delay(15_000L)
                // Watchdog: ensure loopback socket stayed alive
                if (!HelperHttpServer.isServerRunning()) {
                    HelperLogBuffer.warn("Watchdog", "Local server socket dropped; restarting automatically")
                    HelperHttpServer.start()
                }
                // Keep MovieBox token warm and refreshed before expiration
                if (!HelperMovieBoxResolver.hasValidCachedToken() ||
                    HelperMovieBoxResolver.cachedExpiry() - System.currentTimeMillis() < 20 * 60 * 1000L
                ) {
                    HelperMovieBoxResolver.ensureFreshTokenInBackground()
                }
            }
        }
    }

    private fun registerNetworkWatcher() {
        runCatching {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    serviceScope.launch {
                        // Refresh MovieBox token cleanly when switching Wi-Fi <-> Mobile Data
                        if (HelperHttpServer.isServerRunning()) {
                            HelperLogBuffer.info("Network", "Network online — verifying MovieBox auth token")
                            HelperMovieBoxResolver.getTokenSnapshot(forceRefresh = true)
                        }
                    }
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            netCallback = cb
        }
    }

    override fun onDestroy() {
        maintenanceJob?.cancel()
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        runCatching {
            netCallback?.let { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(it) }
        }
        HelperHttpServer.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Zenkai Helper Local Server",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps local bridge running on 127.0.0.1 for Zenkai Web streaming."
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this,
            1,
            Intent(this, HelperServerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_helper_logo)
            .setContentTitle("Zenkai Helper Active")
            .setContentText("Auto-bridge ready on http://127.0.0.1:${HelperHttpServer.getPort()}")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }
}
