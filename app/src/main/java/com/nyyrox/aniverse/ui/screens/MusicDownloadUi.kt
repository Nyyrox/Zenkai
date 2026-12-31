package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.DlState
import com.nyyrox.aniverse.data.music.DlStatus
import com.nyyrox.aniverse.data.music.DownloadRepository
import com.nyyrox.aniverse.data.music.MusicPlayerState
import com.nyyrox.aniverse.data.music.MusicRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Like playerValue, but the selector is applied before collection, so a composable that only
 * needs e.g. `isPlaying` is NOT recomposed by the 80 ms position ticks.
 */
@Composable
internal fun <T> playerSlice(select: (MusicPlayerState) -> T): T {
    val flow = remember { MusicRepository.playerState.map { select(it) }.distinctUntilChanged() }
    val v by flow.collectAsState(initial = select(MusicRepository.playerState.value))
    return v
}

/** Per-song download state; only recomposes when THIS song's state changes. */
@Composable
internal fun downloadStateOf(id: String): DlState? {
    val flow = remember(id) { DownloadRepository.state.map { it[id] }.distinctUntilChanged() }
    val v by flow.collectAsState(initial = DownloadRepository.state.value[id])
    return v
}

/** Download button that morphs: arrow -> progress ring (tap = cancel) -> check (tap = remove) / retry. */
@Composable
internal fun DownloadButton(
    song: SongItem,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val st = downloadStateOf(song.id)
    IconButton(
        onClick = {
            when (st?.status) {
                null, DlStatus.FAILED -> DownloadRepository.download(song)
                DlStatus.QUEUED, DlStatus.RUNNING -> DownloadRepository.cancel(song.id)
                DlStatus.DONE -> DownloadRepository.remove(song.id)
            }
        },
        modifier = modifier.size(size),
    ) {
        Crossfade(targetState = st?.status, animationSpec = tween(220), label = "dl") { s ->
            Box(Modifier.size(size * 0.55f), Alignment.Center) {
                when (s) {
                    null -> Icon(Icons.Outlined.FileDownload, "Download", tint = tint)
                    DlStatus.QUEUED -> CircularProgressIndicator(strokeWidth = 2.dp, color = tint)
                    DlStatus.RUNNING -> {
                        val p = st?.progress ?: 0f
                        if (p > 0f) CircularProgressIndicator(progress = { p }, strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        else CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Rounded.Close, "Cancel", Modifier.size(size * 0.28f), tint = tint)
                    }
                    DlStatus.DONE -> Icon(Icons.Rounded.CheckCircle, "Downloaded", tint = MaterialTheme.colorScheme.primary)
                    DlStatus.FAILED -> Icon(Icons.Rounded.ErrorOutline, "Retry download", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
