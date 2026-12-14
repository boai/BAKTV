package com.boai.baktv.playback.synth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** 渲染结果：交错立体声 PCM（size = frameCount * 2）。 */
data class RenderedSynth(
    val accompanimentPcm: ShortArray,
    val melodyPcm: ShortArray,
    val sampleRate: Int,
    val frameCount: Int,
    val durationMs: Long,
)

/**
 * 在设备上把 [SynthSong] 渲染成两轨 PCM：
 * - 伴奏：和弦垫 + 贝斯 + 鼓；
 * - 引导旋律：三角波近似 + 颤音，供“原唱/伴唱”开关实时混音。
 * 纯 Kotlin/JVM 实现，不依赖 Android，便于单测；默认 22.05kHz 立体声
 * （简单合成乐器足够，渲染耗时和内存约为 44.1kHz 的一半）。
 */
class SynthRenderer(private val sampleRate: Int = 22050) {

    suspend fun render(
        song: SynthSong,
        onProgress: (Float) -> Unit = {},
    ): RenderedSynth = withContext(Dispatchers.Default) {
        val frames = ((song.totalBeats.toDouble() * 60.0 / song.bpm) * sampleRate)
            .roundToInt()
            .coerceAtLeast(1)
        // 复用同一缓冲：先旋律→PCM，清空后渲染伴奏，降低 32 位电视上的峰值内存
        val buffer = FloatArray(frames * 2)
        val framesPerBeat = sampleRate * 60.0 / song.bpm
        val totalEvents = (song.melody.size + song.chords.size).coerceAtLeast(1)
        var processed = 0

        song.melody.forEach { note ->
            coroutineContext.ensureActive()
            val start = (note.startBeat * framesPerBeat).roundToInt()
            val duration = (note.durationBeats * framesPerBeat).roundToInt().coerceAtLeast(1)
            mixTone(
                buffer = buffer,
                frames = frames,
                startFrame = start,
                durationFrames = duration,
                frequency = midiToFrequency(note.midi),
                amplitude = 0.30f,
                pan = 0f,
                timbre = Timbre.GUIDE,
                vibrato = true,
            )
            processed++
            onProgress(processed.toFloat() / totalEvents)
        }

        val melodyPcm = buffer.toPcm16()
        java.util.Arrays.fill(buffer, 0f)

        song.chords.forEach { chord ->
            coroutineContext.ensureActive()
            val start = (chord.startBeat * framesPerBeat).roundToInt()
            val duration = (chord.durationBeats * framesPerBeat).roundToInt().coerceAtLeast(1)
            val intervals = if (chord.quality == ChordQuality.MINOR) intArrayOf(0, 3, 7) else intArrayOf(0, 4, 7)
            intervals.forEachIndexed { index, interval ->
                mixTone(
                    buffer = buffer,
                    frames = frames,
                    startFrame = start,
                    durationFrames = duration,
                    frequency = midiToFrequency(chord.rootMidi + interval),
                    amplitude = 0.085f,
                    pan = when (index) {
                        0 -> -0.25f
                        1 -> 0f
                        else -> 0.25f
                    },
                    timbre = Timbre.PAD,
                    attackMs = 80,
                    releaseMs = 220,
                )
            }
            // 低八度贝斯，略短于和弦，避免糊在一起
            mixTone(
                buffer = buffer,
                frames = frames,
                startFrame = start,
                durationFrames = (duration * 0.9).roundToInt().coerceAtLeast(1),
                frequency = midiToFrequency(chord.rootMidi - 12),
                amplitude = 0.20f,
                pan = 0f,
                timbre = Timbre.BASS,
                attackMs = 10,
                releaseMs = 120,
            )
            processed++
            onProgress(processed.toFloat() / totalEvents)
        }

        song.drumPattern.kickBeats.forEach { beat ->
            mixKick(buffer, frames, (beat * framesPerBeat).roundToInt())
        }
        song.drumPattern.snareBeats.forEach { beat ->
            mixSnare(buffer, frames, (beat * framesPerBeat).roundToInt(), beat)
        }
        song.drumPattern.hatBeats.forEach { beat ->
            mixHat(buffer, frames, (beat * framesPerBeat).roundToInt(), beat)
        }
        onProgress(1f)

        RenderedSynth(
            accompanimentPcm = buffer.toPcm16(),
            melodyPcm = melodyPcm,
            sampleRate = sampleRate,
            frameCount = frames,
            durationMs = frames * 1000L / sampleRate,
        )
    }

    private enum class Timbre { GUIDE, PAD, BASS }

    private fun mixTone(
        buffer: FloatArray,
        frames: Int,
        startFrame: Int,
        durationFrames: Int,
        frequency: Double,
        amplitude: Float,
        pan: Float,
        timbre: Timbre,
        attackMs: Int = 15,
        releaseMs: Int = 180,
        vibrato: Boolean = false,
    ) {
        if (startFrame >= frames || durationFrames <= 0) return
        val end = min(frames, startFrame + durationFrames)
        val attackFrames = (sampleRate * attackMs / 1000.0).toInt().coerceAtLeast(1)
        val releaseFrames = (sampleRate * releaseMs / 1000.0).toInt().coerceAtLeast(1)
        val leftGain = amplitude * (1f - pan.coerceIn(-1f, 1f)) / 2f
        val rightGain = amplitude * (1f + pan.coerceIn(-1f, 1f)) / 2f
        var phase = 0.0
        val baseStep = 2.0 * PI * frequency / sampleRate

        for (frame in startFrame until end) {
            val local = frame - startFrame
            val envelope = when {
                local < attackFrames -> local.toFloat() / attackFrames
                local > durationFrames - releaseFrames ->
                    ((durationFrames - local).toFloat() / releaseFrames).coerceIn(0f, 1f)
                else -> 1f
            }
            val vibratoFactor = if (vibrato) {
                1.0 + 0.004 * sinLookup(TWO_PI * 5.5 * local / sampleRate)
            } else {
                1.0
            }
            val sample = wave(phase, timbre) * envelope
            val index = frame * 2
            buffer[index] += (sample * leftGain).toFloat()
            buffer[index + 1] += (sample * rightGain).toFloat()
            phase += baseStep * vibratoFactor
            if (phase >= 2.0 * PI) phase -= 2.0 * PI
        }
    }

    private fun wave(phase: Double, timbre: Timbre): Float = when (timbre) {
        Timbre.GUIDE -> (
            sinLookup(phase) * 0.78 +
                sinLookup(phase * 2.0) * 0.16 +
                sinLookup(phase * 3.0) * 0.06
            ).toFloat()
        Timbre.PAD -> (
            sinLookup(phase) * 0.7 +
                sinLookup(phase * 2.0) * 0.18 +
                sinLookup(phase * 0.5) * 0.12
            ).toFloat()
        Timbre.BASS -> (sinLookup(phase) * 0.85 + sinLookup(phase * 2.0) * 0.15).toFloat()
    }

    companion object {
        private const val TWO_PI = 2.0 * PI
        private const val TABLE_SIZE = 4096
        private const val TABLE_MASK = TABLE_SIZE - 1
        private const val INV_TWO_PI = 1.0 / TWO_PI
        private val SIN_TABLE = FloatArray(TABLE_SIZE) { i ->
            sin(TWO_PI * i / TABLE_SIZE).toFloat()
        }

        /** 查表近似 sin，避免每个采样点多次调用 Math.sin（32 位电视上慢 5~10 倍）。 */
        private fun sinLookup(angle: Double): Double {
            val index = ((angle * INV_TWO_PI) * TABLE_SIZE).toInt() and TABLE_MASK
            return SIN_TABLE[index].toDouble()
        }
    }

    private fun mixKick(buffer: FloatArray, frames: Int, startFrame: Int) {
        if (startFrame >= frames) return
        val duration = (0.16 * sampleRate).toInt().coerceAtLeast(1)
        var phase = 0.0
        for (index in 0 until duration) {
            val frame = startFrame + index
            if (frame >= frames) break
            val time = index.toDouble() / sampleRate
            val frequency = 45.0 + 120.0 * exp(-time * 18.0)
            val envelope = exp(-time * 16.0)
            val sample = sin(phase) * envelope * 0.55
            val pos = frame * 2
            buffer[pos] += sample.toFloat()
            buffer[pos + 1] += sample.toFloat()
            phase += 2.0 * PI * frequency / sampleRate
        }
    }

    private fun mixSnare(buffer: FloatArray, frames: Int, startFrame: Int, seed: Double) {
        if (startFrame >= frames) return
        val random = Random(seed.toLong() * 31 + 7)
        val duration = (0.13 * sampleRate).toInt().coerceAtLeast(1)
        for (index in 0 until duration) {
            val frame = startFrame + index
            if (frame >= frames) break
            val time = index.toDouble() / sampleRate
            val envelope = exp(-time * 30.0)
            val noise = random.nextFloat() * 2f - 1f
            val sample = (noise * 0.20f + sin(2.0 * PI * 180.0 * time).toFloat() * 0.06f) * envelope.toFloat()
            val pos = frame * 2
            buffer[pos] += sample
            buffer[pos + 1] += sample
        }
    }

    private fun mixHat(buffer: FloatArray, frames: Int, startFrame: Int, seed: Double) {
        if (startFrame >= frames) return
        val random = Random(seed.toLong() * 17 + 3)
        val duration = (0.04 * sampleRate).toInt().coerceAtLeast(1)
        var previous = 0f
        for (index in 0 until duration) {
            val frame = startFrame + index
            if (frame >= frames) break
            val time = index.toDouble() / sampleRate
            val envelope = exp(-time * 90.0).toFloat()
            val noise = random.nextFloat() * 2f - 1f
            // 一阶差分近似高通，让镲片更亮
            val bright = noise - previous * 0.7f
            previous = noise
            val sample = bright * envelope * 0.10f
            val pos = frame * 2
            buffer[pos] += sample
            buffer[pos + 1] += sample
        }
    }

    private fun midiToFrequency(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    /** 软限幅到 ±32000，避免 16-bit 削波失真。 */
    private fun FloatArray.toPcm16(): ShortArray = ShortArray(size) { index ->
        val clamped = this[index].coerceIn(-1f, 1f)
        (clamped * 32_000f).roundToInt().toShort()
    }
}
