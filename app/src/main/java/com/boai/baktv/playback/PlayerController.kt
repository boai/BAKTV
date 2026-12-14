package com.boai.baktv.playback

import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.data.catalog.SongLookup
import com.boai.baktv.data.lyrics.LrcLine
import com.boai.baktv.data.lyrics.Lyrics
import com.boai.baktv.data.lyrics.parseLyrics
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.data.settings.PlayerSettings
import kotlinx.coroutines.CancellationException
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
    val plainLyrics: List<String> = emptyList(),
    val melodyEnabled: Boolean = true,
    val audioTracks: List<String> = emptyList(),
    val audioTrackIndex: Int = 0,
    val autoNextRemainingSec: Int? = null,
    val error: String? = null,
    val completed: Boolean = false,
    val mediaSpec: MediaSpec? = null,
)

/**
 * 播放协调器：选引擎、加载歌词、8 秒自动下一首、队列联动与“继续欢唱”位置。
 *
 * 并发约定：
 * - 每次新的播放请求递增 generation；旧请求在每次挂起点后检查 generation，过期即退出；
 * - CancellationException 永不吞掉；
 * - 释放引擎时只释放本次请求创建/持有的实例，避免旧请求释放新引擎；
 * - 内置曲目和视频不访问 LRCLIB；其余无歌词曲目在播放开始后后台拉取歌词。
 */
class PlayerController(
    private val queue: QueueStore,
    private val catalog: SongLookup,
    private val engineFactory: EngineFactory,
    private val lyricsProvider: LyricsProvider,
    private val settings: PlayerSettings,
    private val scope: CoroutineScope,
    private val songResolver: (suspend (Song) -> Song)? = null,
    private val autoNextDelayMs: Long = 8_000L,
) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var engine: PlaybackEngine? = null
    private var engineJob: Job? = null
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var autoNextJob: Job? = null
    private var currentSong: Song? = null
    private var generation = 0

    fun playSong(song: Song, startAtMs: Long = 0L) {
        val gen = beginRequest()
        playJob = scope.launch { loadAndPlay(song, startAtMs, gen) }
    }

    fun resumeContinue(song: Song, positionMs: Long) = playSong(song, positionMs)

    fun startQueue() {
        val gen = beginRequest()
        playJob = scope.launch {
            if (!playNextFromQueue(gen)) markCompleted(gen)
        }
    }

    fun next() {
        val gen = beginRequest()
        playJob = scope.launch {
            if (!playNextFromQueue(gen)) markCompleted(gen)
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

    /** 内置曲目切引导旋律；视频多音轨（原唱/伴唱）循环切换。 */
    fun toggleMelody() {
        val song = currentSong ?: return
        if (song.kind == MediaKind.SYNTH) {
            val enabled = !_uiState.value.melodyEnabled
            engine?.setMelodyEnabled(enabled)
            _uiState.update { it.copy(melodyEnabled = enabled) }
            return
        }
        val state = _uiState.value
        if (state.audioTracks.size > 1) {
            val next = (state.audioTrackIndex + 1) % state.audioTracks.size
            engine?.selectAudioTrack(next)
            _uiState.update { it.copy(audioTrackIndex = next) }
            return
        }
        // 单音轨 MV/音频：切到伴唱时做中置人声消除。
        val enabled = !state.melodyEnabled
        engine?.setMelodyEnabled(enabled)
        _uiState.update { it.copy(melodyEnabled = enabled) }
    }

    /** 退出演唱页：停止所有请求并释放 PCM/ExoPlayer，避免后台出声。 */
    fun stop() {
        generation += 1
        autoNextJob?.cancel()
        autoNextJob = null
        lyricsJob?.cancel()
        lyricsJob = null
        playJob?.cancel()
        playJob = null
        saveContinue()
        releaseEngine()
        currentSong = null
        _uiState.value = PlayerUiState()
    }

    fun cancelAutoNext() {
        autoNextJob?.cancel()
        autoNextJob = null
        _uiState.update { it.copy(autoNextRemainingSec = null) }
    }

    fun exoPlayer(): ExoPlayer? = (engine as? MediaPlayerEngine)?.exoPlayer

    private fun beginRequest(): Int {
        generation += 1
        autoNextJob?.cancel()
        autoNextJob = null
        lyricsJob?.cancel()
        lyricsJob = null
        playJob?.cancel()
        playJob = null
        _uiState.update { it.copy(autoNextRemainingSec = null) }
        return generation
    }

    private suspend fun loadAndPlay(song: Song, startAtMs: Long, gen: Int) {
        if (gen != generation) return
        releaseEngine()
        if (gen != generation) return

        currentSong = song
        val immediateLyrics = parseLyrics(song.lrc, song.durationSec)
        _uiState.value = PlayerUiState(
            song = song,
            status = PlaybackStatus.PREPARING,
            durationMs = (song.durationSec ?: 0) * 1000L,
            lyrics = immediateLyrics.timed,
            plainLyrics = immediateLyrics.plain,
            mediaSpec = song.spec,
        )

        var playable = song
        if (songResolver != null && playable.mediaUrl.isNullOrBlank()) {
            val resolved = attempt { songResolver.invoke(playable) }
            if (gen != generation) return
            if (resolved.isFailure) {
                _uiState.update {
                    it.copy(
                        status = PlaybackStatus.ERROR,
                        error = "在线视频解析失败：${resolved.exceptionOrNull()?.message ?: "未知错误"}",
                    )
                }
                return
            }
            playable = resolved.getOrThrow()
            currentSong = playable
            _uiState.update {
                val resolvedLyrics = playable.lrc?.let { parseLyrics(it, playable.durationSec) }
                it.copy(
                    song = playable,
                    durationMs = (playable.durationSec ?: 0) * 1000L,
                    mediaSpec = playable.spec ?: it.mediaSpec,
                    lyrics = resolvedLyrics?.timed ?: it.lyrics,
                    plainLyrics = resolvedLyrics?.plain ?: it.plainLyrics,
                )
            }
        }

        val newEngine = engineFactory.create(playable)
        if (gen != generation) {
            newEngine.release()
            return
        }
        engine = newEngine
        attachEngine(newEngine, gen)

        val melody = attempt { settings.defaultMelody.first() }.getOrDefault(true)
        if (gen != generation) {
            newEngine.release()
            return
        }
        newEngine.setMelodyEnabled(melody)

        val prepared = attempt { newEngine.prepare(playable) }
        if (gen != generation) {
            newEngine.release()
            return
        }
        if (prepared.isFailure) {
            detachAndRelease(newEngine)
            _uiState.update {
                it.copy(
                    status = PlaybackStatus.ERROR,
                    error = prepared.exceptionOrNull()?.message ?: "播放失败",
                )
            }
            return
        }
        if (startAtMs > 0L) attempt { newEngine.seekTo(startAtMs) }
        if (gen != generation) {
            newEngine.release()
            return
        }
        newEngine.play()
        scope.launch { attempt { settings.setContinue(playable.id, startAtMs) } }

        // 歌词不阻塞播放：内置合成不查；在线视频无同名 LRC 时不查 LRCLIB；
        // NAS/本机的视频与音频没有同名 LRC 时都会自动在线搜索歌词。
        val shouldFetchLyrics = playable.lrc.isNullOrBlank() && playable.kind != MediaKind.SYNTH &&
            (playable.kind != MediaKind.VIDEO || playable.source != SongSource.ONLINE || !playable.lrcUrl.isNullOrBlank())
        if (shouldFetchLyrics) {
            val engineDurationSec = _uiState.value.durationMs.takeIf { it > 0L }?.div(1000L)?.toInt()
            val songForLyrics = if (playable.durationSec == null && engineDurationSec != null) {
                playable.copy(durationSec = engineDurationSec)
            } else {
                playable
            }
            lyricsJob = scope.launch {
                val loaded = attempt { lyricsProvider.lyricsFor(songForLyrics) }.getOrNull() ?: Lyrics()
                if (gen == generation && !loaded.isEmpty) {
                    _uiState.update { it.copy(lyrics = loaded.timed, plainLyrics = loaded.plain) }
                }
            }
        }
    }

    private fun attachEngine(newEngine: PlaybackEngine, gen: Int) {
        engineJob?.cancel()
        engineJob = scope.launch {
            newEngine.state.collect { state ->
                if (gen != generation) return@collect
                _uiState.update { current ->
                    current.copy(
                        song = state.song ?: current.song,
                        status = if (current.completed) PlaybackStatus.ENDED else state.status,
                        positionMs = state.positionMs,
                        durationMs = if (state.durationMs > 0L) state.durationMs else current.durationMs,
                        melodyEnabled = state.melodyEnabled,
                        audioTracks = state.audioTracks,
                        audioTrackIndex = state.audioTrackIndex,
                        mediaSpec = state.mediaSpec ?: current.mediaSpec,
                        error = state.error ?: current.error,
                    )
                }
                if (state.status == PlaybackStatus.ENDED) onEnded(gen)
                if (state.status == PlaybackStatus.ERROR) {
                    _uiState.update { it.copy(error = state.error ?: "播放失败") }
                }
            }
        }
    }

    private fun onEnded(gen: Int) {
        if (gen != generation || _uiState.value.completed || autoNextJob?.isActive == true) return
        if (queue.entries.value.isEmpty()) {
            markCompleted(gen)
            return
        }
        autoNextJob = scope.launch {
            val seconds = (autoNextDelayMs / 1000L).toInt().coerceAtLeast(1)
            for (remaining in seconds downTo 1) {
                if (gen != generation) return@launch
                _uiState.update { it.copy(autoNextRemainingSec = remaining) }
                delay(1000L)
            }
            if (gen != generation) return@launch
            _uiState.update { it.copy(autoNextRemainingSec = null) }
            if (!playNextFromQueue(gen)) markCompleted(gen)
        }
    }

    private suspend fun playNextFromQueue(gen: Int): Boolean {
        while (true) {
            if (gen != generation) return false
            val entry = queue.popNext() ?: return false
            val song = catalog.findById(entry.songId) ?: continue
            loadAndPlay(song, 0L, gen)
            return true
        }
    }

    private fun markCompleted(gen: Int) {
        if (gen != generation) return
        _uiState.update {
            it.copy(
                status = PlaybackStatus.ENDED,
                completed = true,
                autoNextRemainingSec = null,
            )
        }
        currentSong?.let { song ->
            scope.launch { attempt { settings.setContinue(song.id, 0L) } }
        }
        engine?.pause()
    }

    private fun saveContinue(positionMs: Long = _uiState.value.positionMs) {
        val song = currentSong ?: return
        val duration = _uiState.value.durationMs
        val atEnd = _uiState.value.completed || (duration > 0L && positionMs >= duration - 1_500L)
        val savePosition = if (atEnd) 0L else positionMs.coerceAtLeast(0L)
        scope.launch { attempt { settings.setContinue(song.id, savePosition) } }
    }

    private fun detachAndRelease(target: PlaybackEngine) {
        if (engine === target) {
            engineJob?.cancel()
            engineJob = null
            engine = null
        }
        target.release()
    }

    private fun releaseEngine() {
        engineJob?.cancel()
        engineJob = null
        engine?.release()
        engine = null
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.failure(error)
    }
}
