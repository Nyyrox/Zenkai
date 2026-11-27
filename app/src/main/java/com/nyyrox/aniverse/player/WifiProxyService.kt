package com.nyyrox.aniverse.player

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
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nyyrox.aniverse.MainActivity
import com.nyyrox.aniverse.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground Service keeping the in-app Wi-Fi Proxy & Chromecast HTTP bridge alive
 * with full CPU, low-latency Wi-Fi, and Multicast locks plus network-change tracking.
 */
class WifiProxyService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    companion object {
        private const val TAG = "WifiProxyService"
        const val CHANNEL_ID = "zenkai_wifi_proxy"
        const val NOTIFICATION_ID = 2045

        const val ACTION_START = "com.nyyrox.aniverse.action.START_WIFI_PROXY_SERVICE"
        const val ACTION_STOP = "com.nyyrox.aniverse.action.STOP_WIFI_PROXY_SERVICE"
        const val ACTION_REFRESH = "com.nyyrox.aniverse.action.REFRESH_WIFI_PROXY_SERVICE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }

        fun requestIgnoreBatteryOptimizations(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
            runCatching {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            }
        }

        fun start(context: Context) {
            try {
                val appCtx = context.applicationContext
                StreamProxyServer.attachContext(appCtx)
                StreamProxyServer.start()
                val intent = Intent(appCtx, WifiProxyService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Wi-Fi proxy service: ${e.message}", e)
            }
        }

        fun stop(context: Context) {
            try {
                val appCtx = context.applicationContext
                if (!_isRunning.value) return
                val intent = Intent(appCtx, WifiProxyService::class.java).apply {
                    action = ACTION_STOP
                }
                appCtx.startService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop Wi-Fi proxy service: ${e.message}", e)
            }
        }

        fun refreshNotification(context: Context) {
            if (!_isRunning.value) return
            try {
                val appCtx = context.applicationContext
                val intent = Intent(appCtx, WifiProxyService::class.java).apply {
                    action = ACTION_REFRESH
                }
                appCtx.startService(intent)
            } catch (_: Exception) {}
        }
    }

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        StreamProxyServer.attachContext(applicationContext)
        StreamProxyServer.start()
        acquireLocks()
        registerNetworkWatcher()
        startInForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                StreamProxyServer.onForegroundServiceStopped()
                _isRunning.value = false
                unregisterNetworkWatcher()
                releaseLocks()
                try {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } catch (_: Exception) {}
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> {
                StreamProxyServer.refreshStats()
                updateNotification()
            }
            else -> {
                _isRunning.value = true
                StreamProxyServer.start()
                acquireLocks()
                registerNetworkWatcher()
                startInForeground()
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Stop cleanly if keep-alive was disabled instead of launching a foreground service from background
        if (!StreamProxyServer.isWifiProxyEnabled() || !StreamProxyServer.isKeepAliveEnabled()) {
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        _isRunning.value = false
        unregisterNetworkWatcher()
        releaseLocks()
        super.onDestroy()
    }

    private fun registerNetworkWatcher() {
        if (networkCallback != null) return
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    StreamProxyServer.refreshStats()
                    updateNotification()
                }
                override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                    StreamProxyServer.refreshStats()
                    updateNotification()
                }
                override fun onLost(network: Network) {
                    StreamProxyServer.refreshStats()
                    updateNotification()
                }
            }
            networkCallback = cb
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                .build()
            cm.registerNetworkCallback(req, cb)
        }
    }

    private fun unregisterNetworkWatcher() {
        val cb = networkCallback ?: return
        networkCallback = null
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.unregisterNetworkCallback(cb)
        }
    }

    private fun acquireLocks() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Zenkai:WifiProxyWakeLock").apply {
                    setReferenceCounted(false)
                    acquire(24 * 60 * 60 * 1000L)
                }
            }
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiLock == null && wm != null) {
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "Zenkai:WifiProxyWifiLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
                if (multicastLock == null) {
                    multicastLock = wm.createMulticastLock("Zenkai:WifiProxyMulticast").apply {
                        setReferenceCounted(false)
                        acquire()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire wake/wifi locks: ${e.message}")
        }
    }

    private fun releaseLocks() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
            wifiLock?.let { if (it.isHeld) it.release() }
            wifiLock = null
            multicastLock?.let { if (it.isHeld) it.release() }
            multicastLock = null
        } catch (_: Exception) {}
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Wi-Fi Proxy & Cast Server",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps Zenkai's LAN HTTP proxy alive for Chromecast and Wi-Fi devices"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(): Notification {
        createNotificationChannel()
        val lanUrl = StreamProxyServer.lanBaseUrl() ?: "http://127.0.0.1:${StreamProxyServer.getPort()}"
        val nowTitle = StreamProxyServer.getNowPlaying()?.title

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WifiProxyService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (!nowTitle.isNullOrBlank()) {
            "$lanUrl • $nowTitle"
        } else {
            "LAN Hub: $lanUrl"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_zenkai_notification)
            .setContentTitle("Zenkai Wi-Fi Proxy Active")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\nServing streams for Chromecast & local Wi-Fi devices."))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Background", stopPending)
            .build()
    }

    private fun startInForeground() {
        try {
            val notif = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed: ${e.message}", e)
        }
    }

    private fun updateNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {}
    }
}
