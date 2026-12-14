package com.boai.baktv.ui.components

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.playback.PlaybackStatus
import com.boai.baktv.playback.PlayerUiState

/** 底部播放条的展示状态，便于单测与 Compose 渲染分离。 */
data class NowPlayingBarUi(
    val visible: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val statusLabel: String = "",
    val progress: Float = 0f,
    val isPlaying: Boolean = false,
    val canToggleMelody: Boolean = false,
    val melodyEnabled: Boolean = true,
    val queueCount: Int = 0,
    val idleContinueTitle: String? = null,
    val idleContinuePositionMs: Long = 0L,
    val ended: Boolean = false,
)

fun nowPlayingBarUi(
    player: PlayerUiState,
    queueCount: Int,
    continueSong: Song?,
    continuePositionMs: Long,
): NowPlayingBarUi {
    val song = player.song
    if (song == null) {
        return NowPlayingBarUi(
            visible = queueCount > 0 || continueSong != null,
            queueCount = queueCount,
            idleContinueTitle = continueSong?.title,
            idleContinuePositionMs = continuePositionMs,
        )
    }
    val progress = if (player.durationMs > 0L) {
        (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    return NowPlayingBarUi(
        visible = true,
        title = song.title,
        artist = song.artist,
        statusLabel = statusLabel(player.status),
        progress = progress,
        isPlaying = player.status == PlaybackStatus.PLAYING,
        canToggleMelody = song.kind == MediaKind.SYNTH || player.audioTracks.size > 1,
        melodyEnabled = if (song.kind == MediaKind.SYNTH) player.melodyEnabled else player.audioTrackIndex == 0,
        queueCount = queueCount,
        ended = player.status == PlaybackStatus.ENDED,
    )
}

private fun statusLabel(status: PlaybackStatus): String = when (status) {
    PlaybackStatus.IDLE -> "准备中"
    PlaybackStatus.PREPARING -> "缓冲中"
    PlaybackStatus.READY -> "准备中"
    PlaybackStatus.PLAYING -> "正在播放"
    PlaybackStatus.PAUSED -> "已暂停"
    PlaybackStatus.ENDED -> "已结束"
    PlaybackStatus.ERROR -> "播放失败"
}
