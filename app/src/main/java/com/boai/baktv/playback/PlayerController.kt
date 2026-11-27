package com.boai.baktv.playback

import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.data.catalog.SongLookup
import com.boai.baktv.data.lyrics.LrcLine
import com.boai.baktv.data.lyrics.LrcParser
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.data.settings.PlayerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 演唱页需要的完整状态。 */
data class PlayerUiState(
    val song: Song? = null,
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lyrics: List<LrcLine> = emptyList(),
    val melodyEnabled: Boolean = true,
    val autoNextRemainingSec: Int? = null,
    val error: String? = null,
    val completed: Boolean = false,
)

/**
 * 播放协调器：负责选引擎、加载歌词、8 秒自动下一首、队列联动与“继续欢唱”位置。
 * 纯 Kotlin 逻辑，引擎通过 EngineFactory 注入，便于单测。
 */
class PlayerController(
    private val queue: QueueStore,
    private val catalog: SongLookup,
    private val engineFactory: EngineFactory,
    private val lyricsProvider: LyricsProvider,
    private val settings: PlayerSettings,
    private val scope: CoroutineScope,
    private val autoNextDelayMs: Long = 8_000L,
) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var engine: PlaybackEngine? = null
    private var engineJob: Job? = null
    private var playJob: Job? = null
    private var autoNextJob: Job? = null
    private var currentSong: Song? = null

    /** 立即演唱某首歌；startAtMs 用于“继续欢唱”恢复进度。 */
    fun playSong(song: Song, startAtMs: Long = 0L) {
        cancelAutoNext()
        playJob?.cancel()
        playJob = scope.launch { loadAndPlay(song, startAtMs) }
    }

    fun resumeContinue(song: Song, positionMs: Long) = playSong(song, positionMs)

    /** 从已点队首开始。 */
    fun startQueue() {
        cancelAutoNext()
        playJob?.cancel()
        playJob = scope.launch {
            if (!playNextFromQueue()) markCompleted()
        }
    }

    fun next() {
        cancelAutoNext()
        playJob?.cancel()
        playJob = scope.launch {
            if (!playNextFromQueue()) markCompleted()
        }
    }

    fun togglePlayPause() {
        when (_uiState.value.status) {
            PlaybackStatus.PLAYING -> {
                engine?.pause()
                saveContinue()
            }
            PlaybackStatus.PAUSED, PlaybackStatus.READY -> engine?.play()
            PlaybackStatus.ENDED, PlaybackStatus.ERROR -> restart()
            else -> Unit
        }
    }

    fun restart() {
        currentSong?.let { playSong(it) }
    }

    fun toggleMelody() {
        if (currentSong?.kind != MediaKind.SYNTH) return
        val enabled = !_uiState.value.melodyEnabled
        engine?.setMelodyEnabled(enabled)
        _uiState.update { it.copy(melodyEnabled = enabled) }
    }

    fun stop() {
        cancelAutoNext()
        engine?.pause()
        saveContinue()
    }

    fun cancelAutoNext() {
        autoNextJob?.cancel()
        autoNextJob = null
        _uiState.update { it.copy(autoNextRemainingSec = null) }
    }

    fun exoPlayer(): ExoPlayer? = (engine as? MediaPlayerEngine)?.exoPlayer

    fun release() {
        cancelAutoNext()
        playJob?.cancel()
        releaseEngine()
        currentSong = null
    }

    private suspend fun loadAndPlay(song: Song, startAtMs: Long) {
        releaseEngine()
        currentSong = song
        _uiState.value = PlayerUiState(
            song = song,
            status = PlaybackStatus.PREPARING,
            durationMs = (song.durationSec ?: 0) * 1000L,
        )

        val lyrics = runCatching {
            song.lrc?.let { LrcParser.parse(it) } ?: lyricsProvider.lyricsFor(song)
        }.getOrDefault(emptyList())
        _uiState.update { it.copy(lyrics = lyrics) }

        val newEngine = engineFactory.create(song)
        engine = newEngine
        attachEngine(newEngine)

        val melody = runCatching { settings.defaultMelody.first() }.getOrDefault(true)
        newEngine.setMelodyEnabled(melody)

        val prepared = runCatching { newEngine.prepare(song) }
        if (prepared.isFailure) {
            engineJob?.cancel()
            engineJob = null
            engine?.release()
            engine = null
            _uiState.update {
                it.copy(
                    status = PlaybackStatus.ERROR,
                    error = prepared.exceptionOrNull()?.message ?: "播放失败",
                )
            }
            return
        }
        if (startAtMs > 0L) runCatching { newEngine.seekTo(startAtMs) }
        newEngine.play()
        runCatching { settings.setContinue(song.id, startAtMs) }
    }

    private fun attachEngine(newEngine: PlaybackEngine) {
        engineJob?.cancel()
        engineJob = scope.launch {
            newEngine.state.collect { state ->
                _uiState.update { current ->
                    current.copy(
                        song = state.song ?: current.song,
                        status = if (current.completed) PlaybackStatus.ENDED else state.status,
                        positionMs = state.positionMs,
                        durationMs = if (state.durationMs > 0L) state.durationMs else current.durationMs,
                        melodyEnabled = state.melodyEnabled,
                        error = state.error ?: current.error,
                    )
                }
                if (state.status == PlaybackStatus.ENDED) onEnded()
                if (state.status == PlaybackStatus.ERROR) {
                    _uiState.update { it.copy(error = state.error ?: "播放失败") }
                }
            }
        }
    }

    private fun onEnded() {
        if (_uiState.value.completed || autoNextJob?.isActive == true) return
        if (queue.entries.value.isEmpty()) {
            markCompleted()
            return
        }
        autoNextJob = scope.launch {
            val seconds = (autoNextDelayMs / 1000L).toInt().coerceAtLeast(1)
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(autoNextRemainingSec = remaining) }
                delay(1000L)
            }
            _uiState.update { it.copy(autoNextRemainingSec = null) }
            if (!playNextFromQueue()) markCompleted()
        }
    }

    private suspend fun playNextFromQueue(): Boolean {
        while (true) {
            val entry = queue.popNext() ?: return false
            val song = catalog.findById(entry.songId) ?: continue
            loadAndPlay(song, 0L)
            return true
        }
    }

    private fun markCompleted() {
        _uiState.update {
            it.copy(
                status = PlaybackStatus.ENDED,
                completed = true,
                autoNextRemainingSec = null,
            )
        }
        engine?.pause()
    }

    private fun saveContinue(positionMs: Long = _uiState.value.positionMs) {
        val song = currentSong ?: return
        scope.launch {
            runCatching { settings.setContinue(song.id, positionMs) }
        }
    }

    private fun releaseEngine() {
        engineJob?.cancel()
        engineJob = null
        engine?.release()
        engine = null
    }
}
