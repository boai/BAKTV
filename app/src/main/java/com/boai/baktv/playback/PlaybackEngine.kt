package com.boai.baktv.playback

import com.boai.baktv.data.model.Song
import kotlinx.coroutines.flow.StateFlow

/** 播放器状态机。 */
enum class PlaybackStatus { IDLE, PREPARING, READY, PLAYING, PAUSED, ENDED, ERROR }

/** 引擎对外暴露的最小状态。 */
data class PlaybackState(
    val song: Song? = null,
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val melodyEnabled: Boolean = true,
    val error: String? = null,
)

/** 统一播放接口：Media3 与内置合成器都实现它。 */
interface PlaybackEngine {
    val state: StateFlow<PlaybackState>
    suspend fun prepare(song: Song)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setMelodyEnabled(enabled: Boolean)
    fun release()
}
