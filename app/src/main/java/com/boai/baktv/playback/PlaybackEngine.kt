package com.boai.baktv.playback

import com.boai.baktv.data.model.MediaSpec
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
    val audioTracks: List<String> = emptyList(),
    val audioTrackIndex: Int = 0,
    val error: String? = null,
    val mediaSpec: MediaSpec? = null,
)

/** 统一播放接口：Media3 与内置合成器都实现它。 */
interface PlaybackEngine {
    val state: StateFlow<PlaybackState>
    suspend fun prepare(song: Song)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setMelodyEnabled(enabled: Boolean)

    /** 视频多音轨（原唱/伴唱）标签；单音轨返回空。 */
    fun audioTracks(): List<String> = emptyList()

    fun selectAudioTrack(index: Int) = Unit

    fun release()
}
