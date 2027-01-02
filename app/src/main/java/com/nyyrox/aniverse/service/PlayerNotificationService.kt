package com.nyyrox.aniverse.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.nyyrox.aniverse.MainActivity
import com.nyyrox.aniverse.R

/**
 * Media3 MediaSessionService that provides the system media notification with
 * working play/pause, seek-bar, and next/previous episode controls.
 */
@OptIn(UnstableApi::class)
class PlayerNotificationService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var boundPlayer: Player? = null
    private var isForegroundStarted = false

    companion object {
        const val CHANNEL_ID     = "playback_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_ATTACH = "com.nyyrox.aniverse.action.ATTACH_PLAYER"
        const val ACTION_DETACH = "com.nyyrox.aniverse.action.DETACH_PLAYER"
        const val ACTION_UPDATE = "com.nyyrox.aniverse.action.UPDATE_PLAYER"
        const val CMD_FAVORITE  = "com.nyyrox.aniverse.cmd.FAVORITE"
        const val CMD_REPEAT    = "com.nyyrox.aniverse.cmd.REPEAT"

        // Legacy compatibility aliases
        const val ACTION_START        = ACTION_ATTACH
        const val ACTION_STOP         = ACTION_DETACH
        const val EXTRA_TITLE         = "extra_title"
        const val EXTRA_EPISODE_INFO  = "extra_episode_info"
        const val EXTRA_IMAGE_URL     = "extra_image_url"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        ensureForegroundStarted()
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_zenkai_notification)
            }
        setMediaNotificationProvider(notificationProvider)
        rebuildSession(force = true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val act = intent?.action
        if (act != ACTION_DETACH && act != ACTION_STOP && !isForegroundStarted) {
            ensureForegroundStarted()
        }
        super.onStartCommand(intent, flags, startId)
        when (act) {
            ACTION_ATTACH, ACTION_START -> {
                if (!isForegroundStarted) {
                    ensureForegroundStarted()
                }
                rebuildSession(force = false)
            }
            ACTION_UPDATE -> {
                if (!isForegroundStarted) {
                    ensureForegroundStarted()
                }
                val realPlayer = ActivePlayerHolder.player
                val currentSession = mediaSession
                if (currentSession != null && realPlayer != null && boundPlayer === realPlayer) {
                    currentSession.setCustomLayout(buildCustomButtons())
                    onUpdateNotification(currentSession, true)
                } else {
                    rebuildSession(force = false)
                }
            }
            ACTION_DETACH, ACTION_STOP -> {
                mediaSession?.let { session ->
                    removeSession(session)
                    session.release()
                    mediaSession = null
                }
                boundPlayer = null
                isForegroundStarted = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    /** Replaces the current MediaSession with one bound to the active player when needed. */
    private fun rebuildSession(force: Boolean = false) {
        val realPlayer = ActivePlayerHolder.player
        if (!force && mediaSession != null && boundPlayer === realPlayer && realPlayer != null) {
            onUpdateNotification(mediaSession!!, true)
            return
        }
        val targetPlayer: Player = if (realPlayer != null) {
            object : ForwardingPlayer(realPlayer) {
                override fun getAvailableCommands(): Player.Commands {
                    val builder = super.getAvailableCommands().buildUpon()
                    builder.add(Player.COMMAND_PLAY_PAUSE)
                    builder.add(Player.COMMAND_STOP)
                    builder.add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    if (ActivePlayerHolder.hasNext) {
                        builder.add(Player.COMMAND_SEEK_TO_NEXT)
                        builder.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    } else {
                        builder.remove(Player.COMMAND_SEEK_TO_NEXT)
                        builder.remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    }
                    if (ActivePlayerHolder.hasPrev) {
                        builder.add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        builder.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    } else {
                        builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                        builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    }
                    return builder.build()
                }

                override fun isCommandAvailable(command: Int): Boolean {
                    return when (command) {
                        Player.COMMAND_PLAY_PAUSE, Player.COMMAND_STOP, Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM -> true
                        Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> ActivePlayerHolder.hasNext
                        Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> ActivePlayerHolder.hasPrev
                        else -> super.isCommandAvailable(command)
                    }
                }

                override fun seekToNext() {
                    ActivePlayerHolder.onSkipNext?.invoke()
                }

                override fun seekToNextMediaItem() {
                    ActivePlayerHolder.onSkipNext?.invoke()
                }

                override fun seekToPrevious() {
                    ActivePlayerHolder.onSkipPrev?.invoke()
                }

                override fun seekToPreviousMediaItem() {
                    ActivePlayerHolder.onSkipPrev?.invoke()
                }

                override fun getCurrentMediaItem(): androidx.media3.common.MediaItem? {
                    val base = super.getCurrentMediaItem()
                    val loadingMeta = if (super.getCurrentTimeline().isEmpty) ActivePlayerHolder.loadingMetadata else null
                    return if (loadingMeta != null) {
                        (base ?: androidx.media3.common.MediaItem.Builder().setMediaId("loading").build())
                            .buildUpon()
                            .setMediaMetadata(loadingMeta)
                            .build()
                    } else base
                }

                override fun getMediaMetadata(): androidx.media3.common.MediaMetadata {
                    val loadingMeta = if (super.getCurrentTimeline().isEmpty) ActivePlayerHolder.loadingMetadata else null
                    return loadingMeta ?: super.getMediaMetadata()
                }

                override fun getPlaybackState(): Int {
                    return if (super.getCurrentTimeline().isEmpty && ActivePlayerHolder.loadingMetadata != null) {
                        Player.STATE_BUFFERING
                    } else {
                        super.getPlaybackState()
                    }
                }

                override fun getPlayWhenReady(): Boolean {
                    return if (super.getCurrentTimeline().isEmpty && ActivePlayerHolder.loadingMetadata != null) {
                        true
                    } else {
                        super.getPlayWhenReady()
                    }
                }
            }
        } else {
            ExoPlayer.Builder(this).build().also { it.stop() }
        }

        // Keep the session on player swaps: recreating it drops the notification/foreground state
        mediaSession?.let {
            it.player = targetPlayer
            it.setCustomLayout(buildCustomButtons())
            boundPlayer = realPlayer
            onUpdateNotification(it, true)
            return
        }

        val returnToAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val newSession = MediaSession.Builder(this, targetPlayer)
            .setSessionActivity(returnToAppIntent)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(CMD_FAVORITE, Bundle.EMPTY))
                        .add(SessionCommand(CMD_REPEAT, Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        CMD_FAVORITE -> ActivePlayerHolder.onToggleFavorite?.invoke()
                        CMD_REPEAT -> ActivePlayerHolder.onCycleRepeat?.invoke()
                    }
                    session.setCustomLayout(buildCustomButtons())
                    onUpdateNotification(session, true)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        newSession.setCustomLayout(buildCustomButtons())
        mediaSession = newSession
        boundPlayer = realPlayer
        addSession(newSession)
        ActivePlayerHolder.onSessionReady?.invoke(newSession)
        if (realPlayer != null) {
            onUpdateNotification(newSession, true)
        }
    }

    private fun buildCustomButtons(): List<CommandButton> {
        if (!ActivePlayerHolder.isMusicPlayback) return emptyList()
        val favBtn = CommandButton.Builder(
            if (ActivePlayerHolder.isFavorite) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED
        )
            .setDisplayName(if (ActivePlayerHolder.isFavorite) "Unlike" else "Like")
            .setSessionCommand(SessionCommand(CMD_FAVORITE, Bundle.EMPTY))
            .build()
        val repIcon = when (ActivePlayerHolder.repeatMode) {
            Player.REPEAT_MODE_ONE -> CommandButton.ICON_REPEAT_ONE
            Player.REPEAT_MODE_ALL -> CommandButton.ICON_REPEAT_ALL
            else -> CommandButton.ICON_REPEAT_OFF
        }
        val repBtn = CommandButton.Builder(repIcon)
            .setDisplayName("Repeat")
            .setSessionCommand(SessionCommand(CMD_REPEAT, Bundle.EMPTY))
            .build()
        return listOf(favBtn, repBtn)
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // Media3 removes the notification if its controller isn't connected yet or the
        // timeline is empty (song still resolving). Keep the placeholder until then.
        if (session.mediaNotificationControllerInfo == null || session.player.currentTimeline.isEmpty) return
        super.onUpdateNotification(session, startInForegroundRequired)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.let { session ->
            removeSession(session)
            session.release()
        }
        mediaSession = null
        isForegroundStarted = false
        super.onDestroy()
    }

    private fun ensureForegroundStarted() {
        runCatching {
            val meta = ActivePlayerHolder.loadingMetadata ?: ActivePlayerHolder.player?.mediaMetadata
            val notif = androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_zenkai_notification)
                .setContentTitle(meta?.title ?: "Zenkai")
                .setContentText(meta?.artist ?: "Preparing playback…")
                .setSilent(true)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notif,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isForegroundStarted = true
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Media Playback", NotificationManager.IMPORTANCE_LOW)
                        .apply { description = "Zenkai player controls" }
                )
            }
        }
    }
}
