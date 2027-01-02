package com.nyyrox.aniverse.data.jiotv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nyyrox.aniverse.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service keeping the embedded JioTV-Go localhost server alive
 * during active Live TV playback and screen locking.
 */
class JioTvGoService : Service() {

    companion object {
        private const val CHANNEL_ID = "jiotv_go_server"
        private const val NOTIFICATION_ID = 42051

        const val ACTION_START = "com.nyyrox.aniverse.jiotv.START"
        const val ACTION_STOP = "com.nyyrox.aniverse.jiotv.STOP"
        const val EXTRA_PORT = "extra_port"

        fun startService(context: Context, port: Int = JioTvConstants.DEFAULT_PORT) {
            val intent = Intent(context, JioTvGoService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, JioTvGoService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        observeServerState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                scope.launch {
                    JioTvGoManager.stop(applicationContext)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            else -> {
                val port = intent?.getIntExtra(EXTRA_PORT, JioTvConstants.DEFAULT_PORT)
                    ?: JioTvConstants.DEFAULT_PORT
                val notif = buildNotification("Starting local JioTV server...")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                scope.launch {
                    JioTvGoManager.start(applicationContext, JioTvConfig(port = port))
                }
                return START_STICKY
            }
        }
    }

    private fun observeServerState() {
        scope.launch {
            JioTvGoManager.state.collectLatest { st ->
                val text = when (st) {
                    is JioTvServerState.Starting -> "Starting local server on 127.0.0.1:${st.port}..."
                    is JioTvServerState.Running -> "Running on ${st.baseUrl}"
                    is JioTvServerState.Crashed -> st.message
                    is JioTvServerState.Error -> st.message
                    JioTvServerState.Stopped -> "Stopped"
                }
                val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(NOTIFICATION_ID, buildNotification(text))
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "JioTV Local Server",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the local JioTV-Go server running during playback"
                setShowBadge(false)
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JioTvGoService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("JioTV Local Server")
            .setContentText(statusText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
