package com.nyyrox.aniverse.service

import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer

/**
 * Singleton bridge between CinePlayerView (which owns the real ExoPlayer)
 * and PlayerNotificationService (which hosts the MediaSession).
 *
 * CinePlayerView calls [attach] when the player is ready and [detach] on dispose.
 * PlayerNotificationService reads [player] to build/update the MediaSession.
 */
object ActivePlayerHolder {
    @Volatile var player: ExoPlayer? = null
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrev: (() -> Unit)? = null
    @Volatile var onToggleFavorite: (() -> Unit)? = null
    @Volatile var onCycleRepeat: (() -> Unit)? = null
    @Volatile var isFavorite: Boolean = false
    @Volatile var repeatMode: Int = 0
    @Volatile var hasNext: Boolean = false
    @Volatile var hasPrev: Boolean = false
    @Volatile var isMusicPlayback: Boolean = false
    @Volatile var loadingMetadata: MediaMetadata? = null
    @Volatile var onSessionReady: ((androidx.media3.session.MediaSession) -> Unit)? = null

    fun attach(
        exoPlayer: ExoPlayer,
        skipNext: (() -> Unit)? = null,
        skipPrev: (() -> Unit)? = null,
        hasNextEp: Boolean = false,
        hasPrevEp: Boolean = false,
        isMusic: Boolean = false,
        toggleFavorite: (() -> Unit)? = null,
        cycleRepeat: (() -> Unit)? = null,
        favorite: Boolean = false,
        repeat: Int = 0
    ) {
        player = exoPlayer
        onSkipNext = skipNext
        onSkipPrev = skipPrev
        onToggleFavorite = toggleFavorite
        onCycleRepeat = cycleRepeat
        isFavorite = favorite
        repeatMode = repeat
        hasNext = hasNextEp
        hasPrev = hasPrevEp
        isMusicPlayback = isMusic
    }

    fun updateNavigation(
        hasNextEp: Boolean,
        hasPrevEp: Boolean,
        skipNext: (() -> Unit)?,
        skipPrev: (() -> Unit)?,
        favorite: Boolean = isFavorite,
        repeat: Int = repeatMode
    ) {
        hasNext = hasNextEp
        hasPrev = hasPrevEp
        onSkipNext = skipNext
        onSkipPrev = skipPrev
        isFavorite = favorite
        repeatMode = repeat
    }

    fun detach() {
        player = null
        onSkipNext = null
        onSkipPrev = null
        onToggleFavorite = null
        onCycleRepeat = null
        isFavorite = false
        repeatMode = 0
        hasNext = false
        hasPrev = false
        isMusicPlayback = false
        loadingMetadata = null
    }
}
