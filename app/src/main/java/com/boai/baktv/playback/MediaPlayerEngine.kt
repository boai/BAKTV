package com.boai.baktv.playback

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Media3 播放引擎：在线 URL 与本地文件共用。
 * ExoPlayer 的调用必须在主线程，因此 play/pause/seek 都投递到 mainScope。
 */
class MediaPlayerEngine(context: Context) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var pollJob: Job? = null

    val exoPlayer: ExoPlayer get() = ensurePlayer()

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val exo = ExoPlayer.Builder(appContext).build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val status = when (playbackState) {
                    Player.STATE_IDLE -> PlaybackStatus.IDLE
                    Player.STATE_BUFFERING -> PlaybackStatus.PREPARING
                    Player.STATE_READY -> PlaybackStatus.READY
                    Player.STATE_ENDED -> PlaybackStatus.ENDED
                    else -> PlaybackStatus.IDLE
                }
                val duration = exo.duration.coerceAtLeast(0L)
                _state.update { current ->
                    current.copy(
                        status = if (status == PlaybackStatus.READY && current.status == PlaybackStatus.PLAYING) {
                            PlaybackStatus.PLAYING
                        } else {
                            status
                        },
                        durationMs = if (duration > 0L) duration else current.durationMs,
                    )
                }
                if (playbackState == Player.STATE_READY) startPolling()
                if (playbackState == Player.STATE_ENDED) stopPolling()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    _state.update { it.copy(status = PlaybackStatus.PLAYING) }
                    startPolling()
                } else if (_state.value.status == PlaybackStatus.PLAYING) {
                    if (exo.playbackState == Player.STATE_BUFFERING) {
                        _state.update { it.copy(status = PlaybackStatus.PREPARING) }
                    } else {
                        _state.update { it.copy(status = PlaybackStatus.PAUSED) }
                        stopPolling()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                stopPolling()
                _state.update {
                    it.copy(
                        status = PlaybackStatus.ERROR,
                        error = "播放失败：${error.message ?: "未知错误"}",
                    )
                }
            }
        })
        player = exo
        return exo
    }

    override suspend fun prepare(song: Song) {
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            val exo = ensurePlayer()
            val uri = when {
                song.source == SongSource.LOCAL && !song.localPath.isNullOrBlank() ->
                    Uri.fromFile(File(song.localPath))
                !song.mediaUrl.isNullOrBlank() -> Uri.parse(song.mediaUrl)
                else -> throw IllegalArgumentException("缺少播放地址：${song.title}")
            }
            _state.value = PlaybackState(
                song = song,
                status = PlaybackStatus.PREPARING,
                durationMs = (song.durationSec ?: 0) * 1000L,
            )
            exo.setMediaItem(MediaItem.fromUri(uri))
            exo.prepare()
        }
    }

    override fun play() {
        mainScope.launch { ensurePlayer().play() }
    }

    override fun pause() {
        mainScope.launch { player?.pause() }
    }

    override fun seekTo(positionMs: Long) {
        mainScope.launch { player?.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    override fun setMelodyEnabled(enabled: Boolean) {
        // 在线/本地媒体没有独立伴唱轨，UI 会禁用该按钮。
    }

    override fun release() {
        stopPolling()
        val exo = player
        player = null
        if (Looper.myLooper() == Looper.getMainLooper()) {
            exo?.release()
        } else {
            mainScope.launch { exo?.release() }
        }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = mainScope.launch {
            while (isActive) {
                player?.let { exo ->
                    val duration = exo.duration.coerceAtLeast(0L)
                    val position = exo.currentPosition.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            positionMs = position,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }
}
