package com.boai.baktv.playback.synth

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.boai.baktv.data.builtin.BuiltinSongs
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.Song
import com.boai.baktv.playback.PlaybackEngine
import com.boai.baktv.playback.PlaybackState
import com.boai.baktv.playback.PlaybackStatus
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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 内置曲目播放器：先渲染两轨 PCM（伴奏 + 引导旋律），再用 AudioTrack 流式混音播放。
 * “原唱/伴唱”只改变引导旋律的增益，无需重新渲染或重启播放。
 */
class SynthPlayer(
    context: Context,
    private val renderer: SynthRenderer = SynthRenderer(),
    private val chartProvider: (String?) -> SynthSong? = BuiltinSongs::chartFor,
) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(PlaybackState())
    override val state = _state.asStateFlow()

    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null

    private var track: AudioTrack? = null
    private var rendered: RenderedSynth? = null
    private var writerJob: Job? = null
    private val frameIndex = AtomicInteger(0)

    @Volatile private var playing = false
    @Volatile private var melodyGain = 1f

    override suspend fun prepare(song: Song) {
        releasePlaybackResources()
        val chart = chartProvider(song.synthId)
            ?: throw IllegalStateException("缺少内置编曲：${song.title}")
        _state.value = PlaybackState(
            song = song,
            status = PlaybackStatus.PREPARING,
            durationMs = (song.durationSec ?: 0) * 1000L,
            melodyEnabled = melodyGain > 0f,
        )
        val result = renderer.render(chart)
        rendered = result
        frameIndex.set(0)
        ensureTrack(result.sampleRate)
        _state.value = PlaybackState(
            song = song,
            status = PlaybackStatus.READY,
            durationMs = result.durationMs,
            melodyEnabled = melodyGain > 0f,
            mediaSpec = MediaSpec(
                audioCodec = "PCM 合成",
                sampleRateHz = result.sampleRate,
                bitDepth = 16,
                channels = 2,
            ),
        )
    }

    override fun play() {
        val result = rendered ?: return
        val audio = track ?: return
        requestAudioFocus()
        if (frameIndex.get() >= result.frameCount) frameIndex.set(0)
        playing = true
        runCatching { audio.play() }
        _state.update { it.copy(status = PlaybackStatus.PLAYING) }
        startWriter()
    }

    override fun pause() {
        playing = false
        runCatching { track?.pause() }
        _state.update { it.copy(status = PlaybackStatus.PAUSED) }
    }

    override fun seekTo(positionMs: Long) {
        val result = rendered ?: return
        val frame = ((positionMs.coerceAtLeast(0L) * result.sampleRate) / 1000L)
            .coerceAtMost((result.frameCount - 1).coerceAtLeast(0).toLong())
            .toInt()
        frameIndex.set(frame)
        runCatching {
            track?.pause()
            track?.flush()
            if (playing) track?.play()
        }
        _state.update { it.copy(positionMs = frame * 1000L / result.sampleRate) }
    }

    override fun setMelodyEnabled(enabled: Boolean) {
        melodyGain = if (enabled) 1f else 0f
        _state.update { it.copy(melodyEnabled = enabled) }
    }

    override fun release() {
        playing = false
        writerJob?.cancel()
        writerJob = null
        releasePlaybackResources()
        _state.value = PlaybackState()
    }

    private fun startWriter() {
        if (writerJob?.isActive == true) return
        writerJob = scope.launch {
            val result = rendered ?: return@launch
            val audio = track ?: return@launch
            val frames = result.frameCount
            val blockFrames = 2048
            val mix = ShortArray(blockFrames * 2)
            var blocks = 0

            while (isActive) {
                if (!playing) {
                    delay(15L)
                    continue
                }
                val start = frameIndex.get()
                if (start >= frames) {
                    playing = false
                    _state.update { it.copy(status = PlaybackStatus.ENDED, positionMs = it.durationMs) }
                    break
                }
                val count = min(blockFrames, frames - start)
                val accompaniment = result.accompanimentPcm
                val melody = result.melodyPcm
                val gain = melodyGain
                for (i in 0 until count) {
                    val index = (start + i) * 2
                    // 两轨相加后软限幅，避免大声段落硬削波
                    val rawLeft = (accompaniment[index] + melody[index] * gain) / 32768f
                    val rawRight = (accompaniment[index + 1] + melody[index + 1] * gain) / 32768f
                    val softLeft = rawLeft / (1f + abs(rawLeft))
                    val softRight = rawRight / (1f + abs(rawRight))
                    mix[i * 2] = (softLeft * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                    mix[i * 2 + 1] = (softRight * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                }
                val written = audio.write(mix, 0, count * 2, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    _state.update {
                        it.copy(status = PlaybackStatus.ERROR, error = "合成伴奏写入失败：$written")
                    }
                    break
                }
                frameIndex.set(start + count)
                blocks += 1
                // 约 180ms 更新一次 UI 位置，减少 32 位电视上的重组压力
                if (blocks % 4 == 0) {
                    _state.update {
                        it.copy(positionMs = (start + count) * 1000L / result.sampleRate)
                    }
                }
            }
        }
    }

    private fun ensureTrack(sampleRate: Int) {
        track?.release()
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)
        val bufferSize = maxOf(minBuffer * 2, 8192)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun requestAudioFocus() {
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                if (change < 0) pause()
            }
            .build()
            .also { focusRequest = it }
        runCatching { audioManager.requestAudioFocus(request) }
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }

    private fun releasePlaybackResources() {
        playing = false
        writerJob?.cancel()
        writerJob = null
        runCatching {
            track?.pause()
            track?.flush()
            track?.release()
        }
        track = null
        rendered = null
        abandonAudioFocus()
    }
}
