package com.lagradost.cloudstream3.ui.player

enum class CSPlayerEvent {
    Pause,
    Play,
    SeekForward,
    SeekBack,
    PlayPauseToggle,
    NextEpisode,
    PrevEpisode,
    Restart
}

enum class PlayerEventSource {
    UI,
    Sync,
    Player
}

data class SubtitleData(
    val name: String = "",
    val originalName: String = name,
    val url: String = "",
    val headers: Map<String, String> = emptyMap()
)

interface IPlayer {
    fun getIsPlaying(): Boolean
    val duration: Long?
    val position: Long?
    fun isActive(): Boolean
    fun handleEvent(event: CSPlayerEvent, source: PlayerEventSource = PlayerEventSource.UI)
    fun seekTo(positionMs: Long, source: PlayerEventSource = PlayerEventSource.UI)
    fun setPreferredSubtitles(subtitle: SubtitleData?): Boolean
    fun getCurrentPreferredSubtitle(): SubtitleData?
}
