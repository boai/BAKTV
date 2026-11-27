package com.boai.baktv.playback.synth

/** 一个旋律/贝斯音符；startBeat 与 durationBeats 都以拍为单位。 */
data class NoteEvent(
    val midi: Int,
    val startBeat: Double,
    val durationBeats: Double,
)

/** 和弦性质：大三和弦 / 小三和弦。 */
enum class ChordQuality { MAJOR, MINOR }

/** 和弦事件，渲染器会展开成三个音 + 低音。 */
data class ChordEvent(
    val rootMidi: Int,
    val quality: ChordQuality,
    val startBeat: Double,
    val durationBeats: Double,
)

/** 鼓点：拍点列表，渲染器按拍换算成采样帧。 */
data class DrumPattern(
    val kickBeats: List<Double>,
    val snareBeats: List<Double>,
    val hatBeats: List<Double>,
)

/**
 * 内置曲目的编曲数据：旋律 + 和弦进行 + 鼓点。
 * 全部旋律来自公有领域作品，编曲为演示级简单配器。
 */
data class SynthSong(
    val id: String,
    val bpm: Int,
    val beatsPerBar: Int,
    val totalBeats: Int,
    val melody: List<NoteEvent>,
    val chords: List<ChordEvent>,
    val drumPattern: DrumPattern,
) {
    val durationMs: Long
        get() = (totalBeats * 60_000.0 / bpm).toLong()
}
