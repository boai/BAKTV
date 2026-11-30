package com.boai.baktv.data.builtin

import com.boai.baktv.playback.synth.ChordEvent
import com.boai.baktv.playback.synth.ChordQuality
import com.boai.baktv.playback.synth.DrumPattern
import com.boai.baktv.playback.synth.NoteEvent
import com.boai.baktv.playback.synth.SynthSong

/**
 * 8 首内置曲目的演示级编曲。旋律来自公有领域作品，配器为简单的和弦垫 + 贝斯 + 鼓。
 * 所有拍点都以拍为单位，渲染器负责换算成采样帧。
 */
internal object BuiltinCharts {

    private fun n(midi: Int, start: Int, dur: Int = 1) = NoteEvent(midi, start.toDouble(), dur.toDouble())

    private fun n(midi: Int, start: Int, dur: Double) = NoteEvent(midi, start.toDouble(), dur)

    private fun n(midi: Int, start: Double, dur: Double = 1.0) = NoteEvent(midi, start, dur)

    private fun repeatAt(notes: List<NoteEvent>, offset: Double): List<NoteEvent> =
        notes.map { it.copy(startBeat = it.startBeat + offset) }

    private fun chordBars(
        progression: List<Pair<Int, ChordQuality>>,
        barBeats: Int,
        totalBeats: Int,
    ): List<ChordEvent> {
        val bars = totalBeats / barBeats
        return (0 until bars).map { bar ->
            val (root, quality) = progression[bar % progression.size]
            ChordEvent(
                rootMidi = root,
                quality = quality,
                startBeat = (bar * barBeats).toDouble(),
                durationBeats = barBeats.toDouble(),
            )
        }
    }

    private fun drumPattern(
        totalBeats: Int,
        barBeats: Int,
        kickBeats: List<Int>,
        snareBeats: List<Int>,
        hatStep: Double = 0.5,
    ): DrumPattern {
        val kicks = mutableListOf<Double>()
        val snares = mutableListOf<Double>()
        var bar = 0
        while (bar < totalBeats) {
            kickBeats.forEach { kicks += (bar + it).toDouble() }
            snareBeats.forEach { snares += (bar + it).toDouble() }
            bar += barBeats
        }
        val hats = generateSequence(0.0) { it + hatStep }.takeWhile { it < totalBeats }.toList()
        return DrumPattern(kickBeats = kicks, snareBeats = snares, hatBeats = hats)
    }

    private fun major(root: Int) = root to ChordQuality.MAJOR
    private fun minor(root: Int) = root to ChordQuality.MINOR

    // 小星星：C 大调，两遍主题
    private val twinkleTheme = listOf(
        n(60, 0), n(60, 1), n(67, 2), n(67, 3), n(69, 4), n(69, 5), n(67, 6, 2),
        n(65, 8), n(65, 9), n(64, 10), n(64, 11), n(62, 12), n(62, 13), n(60, 14, 2),
        n(67, 16), n(67, 17), n(65, 18), n(65, 19), n(64, 20), n(64, 21), n(62, 22, 2),
        n(67, 24), n(67, 25), n(65, 26), n(65, 27), n(64, 28), n(64, 29), n(62, 30, 2),
        n(60, 32), n(60, 33), n(67, 34), n(67, 35), n(69, 36), n(69, 37), n(67, 38, 2),
        n(65, 40), n(65, 41), n(64, 42), n(64, 43), n(62, 44), n(62, 45), n(60, 46, 2),
    )

    // 两只老虎：C 大调，主题重复两遍
    private val twoTigersTheme = listOf(
        n(60, 0), n(62, 1), n(64, 2), n(60, 3),
        n(60, 4), n(62, 5), n(64, 6), n(60, 7),
        n(64, 8), n(65, 9), n(67, 10, 2),
        n(64, 12), n(65, 13), n(67, 14, 2),
        n(67, 16), n(69, 17), n(67, 18), n(65, 19),
        n(64, 20, 2), n(60, 22, 2),
        n(60, 24), n(67, 25), n(60, 26, 2),
        n(60, 28), n(67, 29), n(60, 30, 2),
    )

    // 生日快乐：3/4，四句 + 尾句
    private val happyBirthdayBase = listOf(
        n(67, 0, 0.5), n(67, 0.5, 0.5), n(69, 1), n(67, 2), n(72, 3), n(71, 4, 2),
        n(67, 6, 0.5), n(67, 6.5, 0.5), n(69, 7), n(67, 8), n(74, 9), n(72, 10, 2),
        n(67, 12, 0.5), n(67, 12.5, 0.5), n(79, 13), n(76, 14), n(72, 15), n(71, 16), n(69, 17),
        n(77, 18, 0.5), n(77, 18.5, 0.5), n(76, 19), n(72, 20), n(74, 21), n(72, 22, 2),
    )
    private val happyBirthdayCoda = listOf(
        n(67, 24, 0.5), n(67, 24.5, 0.5), n(69, 25), n(67, 26), n(72, 27), n(71, 28, 2),
        n(60, 30, 6),
    )

    // 送别：C 大调，6 句
    private val farewellA = listOf(
        n(67, 0), n(69, 1), n(67, 2), n(64, 3), n(60, 4, 2),
        n(62, 6), n(64, 7, 2), n(62, 9), n(60, 10, 2),
    )
    private val farewellB = listOf(
        n(69, 0), n(72, 1), n(69, 2), n(67, 3), n(64, 4, 2),
        n(67, 6), n(69, 7, 2), n(67, 9), n(64, 10, 2),
    )
    private val farewellC = listOf(
        n(64, 0), n(67, 1), n(69, 2), n(72, 3), n(69, 4, 2),
        n(67, 6), n(64, 7, 2), n(62, 9), n(60, 10, 2),
    )

    // 茉莉花：C 大调五声，7 句
    private val jasmineA = listOf(
        n(64, 0), n(64, 1, 0.5), n(67, 1.5, 0.5), n(69, 2), n(67, 3, 2),
        n(64, 5), n(62, 6), n(60, 7, 2), n(62, 9), n(64, 10, 2),
    )
    private val jasmineB = listOf(
        n(69, 0), n(67, 1, 0.5), n(64, 1.5, 0.5), n(62, 2), n(60, 3, 2),
        n(62, 5), n(64, 6), n(67, 7, 2), n(69, 9), n(67, 10, 2),
    )
    private val jasmineC = listOf(
        n(67, 0), n(69, 1, 0.5), n(72, 1.5, 0.5), n(69, 2), n(67, 3, 2),
        n(64, 5), n(62, 6), n(64, 7, 2), n(67, 9), n(64, 10, 2),
    )

    // 无锡景：C 大调五声，2/4，20 小节 × 2 遍；旋律按传统简谱转写
    private val wuxijingFirst = listOf(
        n(69, 0.0, 0.5), n(69, 0.5, 0.25), n(67, 0.75, 0.25), n(69, 1.0, 0.5), n(62, 1.5, 0.5),
        n(60, 2.0, 0.25), n(62, 2.25, 0.25), n(60, 2.5, 0.5), n(69, 3.0, 0.5), n(67, 3.5, 0.5),
        n(69, 4.0, 0.25), n(60, 4.25, 0.25), n(60, 4.5, 0.25), n(60, 4.75, 0.25), n(69, 5.0, 0.25), n(67, 5.25, 0.25), n(69, 5.5, 0.5),
        n(72, 6.0, 2.0),
        n(72, 8.0, 0.5), n(72, 8.5, 0.5), n(62, 9.0, 1.0),
        n(64, 10.0, 0.5), n(62, 10.5, 0.5), n(64, 11.0, 0.5), n(62, 11.5, 0.5),
        n(72, 12.0, 0.5), n(64, 12.5, 0.5), n(62, 13.0, 0.5), n(72, 13.5, 0.5),
        n(69, 14.0, 0.5), n(72, 14.5, 0.5), n(67, 15.0, 1.0),
        n(69, 16.0, 0.5), n(60, 16.5, 0.25), n(69, 16.75, 0.25), n(67, 17.0, 0.5), n(64, 17.5, 0.5),
        n(72, 18.0, 0.5), n(72, 18.5, 0.5), n(62, 19.0, 1.0),
        n(69, 20.0, 0.5), n(72, 20.5, 0.5), n(67, 21.0, 1.0),
        n(69, 22.0, 0.5), n(60, 22.5, 0.25), n(69, 22.75, 0.25), n(67, 23.0, 0.5), n(64, 23.5, 0.5),
        n(67, 24.0, 0.5), n(67, 24.5, 0.5), n(69, 25.0, 0.5), n(60, 25.5, 0.5),
        n(67, 26.0, 0.5), n(69, 26.5, 0.25), n(67, 26.75, 0.25), n(64, 27.0, 0.5), n(62, 27.5, 0.5),
        n(64, 28.0, 0.5), n(67, 28.5, 0.25), n(67, 28.75, 0.25), n(67, 29.0, 0.5), n(62, 29.5, 0.5),
        n(64, 30.0, 0.5), n(67, 30.5, 0.25), n(64, 30.75, 0.25), n(62, 31.0, 0.5), n(60, 31.5, 0.5),
        n(64, 32.0, 0.5), n(67, 32.5, 0.25), n(67, 32.75, 0.25), n(67, 33.0, 0.5), n(69, 33.5, 0.5),
        n(64, 34.0, 0.25), n(67, 34.25, 0.25), n(64, 34.5, 0.5), n(67, 35.0, 0.25), n(64, 35.25, 0.25), n(62, 35.5, 0.5),
        n(60, 36.0, 2.0),
    )

    // 紫竹调：C 大调五声，2/4，20 小节 × 2 遍；旋律按传统简谱转写
    private val zizhudiaoFirst = listOf(
        n(69, 0.0, 0.5), n(72, 0.5, 0.5), n(67, 1.0, 0.5), n(64, 1.5, 0.5),
        n(69, 2.0, 0.25), n(67, 2.25, 0.25), n(69, 2.5, 0.25), n(72, 2.75, 0.25), n(67, 3.0, 0.5), n(64, 3.5, 0.5),
        n(62, 4.0, 0.5), n(64, 4.5, 0.5), n(62, 5.0, 0.5), n(60, 5.5, 0.25), n(69, 5.75, 0.25),
        n(72, 6.0, 1.0), n(60, 7.0, 0.5), n(62, 7.5, 0.5),
        n(64, 8.0, 0.5), n(72, 8.5, 0.5), n(69, 9.0, 0.5), n(67, 9.5, 0.5),
        n(64, 10.0, 0.5), n(67, 10.5, 0.5), n(69, 11.0, 0.25), n(67, 11.25, 0.25), n(69, 11.5, 0.25), n(72, 11.75, 0.25),
        n(67, 12.0, 0.5), n(69, 12.5, 0.5), n(67, 13.0, 1.0),
        n(64, 14.0, 0.5), n(67, 14.5, 0.5), n(69, 15.0, 0.25), n(67, 15.25, 0.25), n(69, 15.5, 0.25), n(72, 15.75, 0.25),
        n(67, 16.0, 0.5), n(69, 16.5, 0.5), n(67, 17.0, 1.0),
        n(72, 18.0, 0.25), n(69, 18.25, 0.25), n(67, 18.5, 0.25), n(64, 18.75, 0.25), n(67, 19.0, 0.25), n(69, 19.25, 0.25), n(72, 19.5, 0.5),
        n(67, 20.0, 0.5), n(69, 20.5, 0.5), n(67, 21.0, 1.0),
        n(67, 22.0, 0.5), n(69, 22.5, 0.5), n(67, 23.0, 0.5), n(72, 23.5, 0.5),
        n(69, 24.0, 0.25), n(72, 24.25, 0.25), n(69, 24.5, 0.25), n(67, 24.75, 0.25), n(64, 25.0, 0.25), n(62, 25.25, 0.25), n(64, 25.5, 0.5),
        n(67, 26.0, 0.5), n(62, 26.5, 0.5), n(64, 27.0, 0.25), n(67, 27.25, 0.25), n(64, 27.5, 0.25), n(62, 27.75, 0.25),
        n(60, 28.0, 2.0),
        n(60, 30.0, 0.5), n(62, 30.5, 0.5), n(67, 31.0, 0.5), n(64, 31.5, 0.5),
        n(62, 32.0, 0.5), n(64, 32.5, 0.5), n(62, 33.0, 0.5), n(60, 33.5, 0.25), n(62, 33.75, 0.25),
        n(64, 34.0, 0.25), n(67, 34.25, 0.25), n(72, 34.5, 0.25), n(69, 34.75, 0.25), n(67, 35.0, 0.25), n(64, 35.25, 0.25), n(62, 35.5, 0.5),
        n(72, 36.0, 0.5), n(74, 36.5, 0.5), n(71, 37.0, 0.5), n(69, 37.5, 0.25), n(67, 37.75, 0.25),
        n(69, 38.0, 2.0),
    )

    // 凤阳花鼓：C 大调五声，4/4，8 小节 × 2 段；旋律按传统简谱转写
    private val fengyangFirst = listOf(
        n(69, 0.0, 1.0), n(69, 1.0, 1.0), n(67, 2.0, 1.0), n(64, 3.0, 1.0),
        n(69, 4.0, 1.0), n(69, 5.0, 1.0), n(67, 6.0, 1.0), n(64, 7.0, 1.0),
        n(64, 8.0, 1.5), n(67, 9.5, 0.5), n(69, 10.0, 1.0), n(72, 11.0, 1.0),
        n(69, 12.0, 1.0), n(67, 13.0, 1.0), n(64, 14.0, 0.5), n(60, 14.5, 0.5), n(62, 15.0, 1.0),
        n(60, 16.0, 1.5), n(62, 17.5, 0.5), n(64, 18.0, 1.0), n(67, 19.0, 1.0),
        n(64, 20.0, 1.0), n(62, 21.0, 1.0), n(60, 22.0, 1.0), n(62, 23.0, 1.0),
        n(69, 24.0, 0.5), n(69, 24.5, 0.5), n(67, 25.0, 0.5), n(64, 25.5, 0.5), n(67, 26.0, 0.5), n(69, 26.5, 0.5), n(72, 27.0, 1.0),
        n(69, 28.0, 1.0), n(67, 29.0, 1.0), n(64, 30.0, 1.0), n(62, 31.0, 1.0),
    )

    // 放马山歌：C 大调五声，2/4，6 小节 × 4 遍；旋律按传统简谱转写
    private val fangmaFirst = listOf(
        n(64, 0.0, 0.5), n(64, 0.5, 0.25), n(64, 0.75, 0.25), n(62, 1.0, 0.5), n(72, 1.5, 0.5),
        n(64, 2.0, 0.25), n(64, 2.25, 0.25), n(64, 2.5, 0.25), n(62, 2.75, 0.25), n(72, 3.0, 0.25), n(62, 3.25, 0.25), n(64, 3.5, 0.25), n(62, 3.75, 0.25),
        n(62, 4.0, 1.0), n(60, 5.0, 0.5), n(69, 5.5, 0.5),
        n(64, 6.0, 0.5), n(64, 6.5, 0.25), n(64, 6.75, 0.25), n(62, 7.0, 0.5), n(72, 7.5, 0.5),
        n(62, 8.0, 0.5), n(62, 8.5, 0.5), n(72, 9.0, 0.5), n(69, 9.5, 0.5),
    )

    // 孟姜女：C 大调五声，2/4，16 小节 × 2 段；旋律按传统春调简谱转写
    private val mengjiangnvFirst = listOf(
        n(60, 0.0, 0.5), n(69, 0.5, 0.5), n(60, 1.0, 0.5), n(62, 1.5, 0.5),
        n(64, 2.0, 0.5), n(67, 2.5, 0.25), n(64, 2.75, 0.25), n(62, 3.0, 0.5), n(64, 3.5, 0.5),
        n(67, 4.0, 0.25), n(69, 4.25, 0.25), n(67, 4.5, 0.25), n(64, 4.75, 0.25), n(62, 5.0, 0.25), n(64, 5.25, 0.25), n(60, 5.5, 0.5),
        n(62, 6.0, 2.0),
        n(67, 8.0, 0.25), n(67, 8.25, 0.25), n(64, 8.5, 0.25), n(67, 8.75, 0.25), n(64, 9.0, 0.5), n(62, 9.5, 0.5),
        n(60, 10.0, 0.25), n(69, 10.25, 0.25), n(60, 10.5, 0.25), n(62, 10.75, 0.25), n(64, 11.0, 0.5), n(67, 11.5, 0.5),
        n(62, 12.0, 0.25), n(64, 12.25, 0.25), n(62, 12.5, 0.25), n(60, 12.75, 0.25), n(69, 13.0, 0.25), n(67, 13.25, 0.25), n(69, 13.5, 0.25), n(60, 13.75, 0.25),
        n(67, 14.0, 2.0),
        n(69, 16.0, 0.5), n(60, 16.5, 0.5), n(67, 17.0, 0.25), n(69, 17.25, 0.25), n(60, 17.5, 0.5),
        n(62, 18.0, 0.5), n(64, 18.5, 0.25), n(65, 18.75, 0.25), n(62, 19.0, 0.5), n(64, 19.5, 0.5),
        n(65, 20.0, 0.25), n(67, 20.25, 0.25), n(64, 20.5, 0.25), n(62, 20.75, 0.25), n(60, 21.0, 0.25), n(62, 21.25, 0.25), n(64, 21.5, 0.25), n(67, 21.75, 0.25),
        n(62, 22.0, 0.5), n(71, 22.5, 0.5), n(69, 23.0, 1.0),
        n(69, 24.0, 0.25), n(60, 24.25, 0.25), n(62, 24.5, 0.25), n(64, 24.75, 0.25), n(60, 25.0, 0.25), n(62, 25.25, 0.25), n(71, 25.5, 0.25), n(69, 25.75, 0.25),
        n(67, 26.0, 0.5), n(64, 26.5, 0.25), n(67, 26.75, 0.25), n(69, 27.0, 0.25), n(60, 27.25, 0.25), n(64, 27.5, 0.5),
        n(62, 28.0, 0.25), n(64, 28.25, 0.25), n(62, 28.5, 0.25), n(60, 28.75, 0.25), n(69, 29.0, 0.25), n(67, 29.25, 0.25), n(60, 29.5, 0.25), n(69, 29.75, 0.25),
        n(67, 30.0, 2.0),
    )

    // 小白菜：C 大调五声，3/4，8 小节 × 2 段；旋律按传统简谱转写
    private val xiaobaicaiFirst = listOf(
        n(67, 0.0, 1.0), n(64, 1.0, 1.0), n(64, 2.0, 1.0),
        n(62, 3.0, 3.0),
        n(67, 6.0, 1.0), n(67, 7.0, 0.5), n(64, 7.5, 0.5), n(64, 8.0, 0.5), n(62, 8.5, 0.5),
        n(60, 9.0, 3.0),
        n(62, 12.0, 1.0), n(62, 13.0, 1.0), n(64, 14.0, 1.0),
        n(62, 15.0, 3.0),
        n(67, 18.0, 1.0), n(67, 19.0, 0.5), n(64, 19.5, 0.5), n(64, 20.0, 0.5), n(62, 20.5, 0.5),
        n(60, 21.0, 3.0),
    )

    // 兰花花：C 大调五声，2/4，8 小节 × 4 遍；旋律按传统信天游简谱转写
    private val lanhuahuaFirst = listOf(
        n(69, 0.0, 0.5), n(71, 0.5, 0.5), n(69, 1.0, 0.25), n(69, 1.25, 0.25), n(67, 1.5, 0.5),
        n(69, 2.0, 0.5), n(71, 2.5, 0.5), n(69, 3.0, 1.0),
        n(67, 4.0, 0.5), n(69, 4.5, 0.25), n(64, 4.75, 0.25), n(64, 5.0, 0.5), n(62, 5.5, 0.5),
        n(60, 6.0, 1.0), n(69, 7.0, 1.0),
        n(62, 8.0, 0.5), n(64, 8.5, 0.25), n(67, 8.75, 0.25), n(67, 9.0, 0.5), n(67, 9.5, 0.5),
        n(64, 10.0, 0.5), n(69, 10.5, 0.5), n(67, 11.0, 0.5), n(64, 11.5, 0.5),
        n(62, 12.0, 0.25), n(64, 12.25, 0.25), n(62, 12.5, 0.25), n(60, 12.75, 0.25), n(69, 13.0, 0.25), n(67, 13.25, 0.75),
        n(69, 14.0, 2.0),
    )

    // 杨柳青：C 大调五声，2/4，16 小节 × 2 遍；旋律按传统扬州民歌简谱转写
    private val yangliuqingFirst = listOf(
        n(72, 0.0, 0.5), n(69, 0.5, 0.5), n(67, 1.0, 1.0),
        n(72, 2.0, 0.5), n(69, 2.5, 0.5), n(67, 3.0, 1.0),
        n(69, 4.0, 0.5), n(72, 4.5, 0.5), n(67, 5.0, 0.5), n(69, 5.5, 0.5),
        n(67, 6.0, 0.5), n(64, 6.5, 0.5), n(60, 7.0, 1.0),
        n(62, 8.0, 0.5), n(64, 8.5, 0.5), n(62, 9.0, 0.5), n(60, 9.5, 0.5),
        n(62, 10.0, 2.0),
        n(62, 12.0, 1.0), n(69, 13.0, 1.0),
        n(67, 14.0, 0.5), n(67, 14.5, 0.5), n(64, 15.0, 1.0),
        n(62, 16.0, 1.0), n(64, 17.0, 0.5), n(67, 17.5, 0.5),
        n(64, 18.0, 1.0), n(67, 19.0, 0.5), n(64, 19.5, 0.25), n(62, 19.75, 0.25),
        n(60, 20.0, 0.5), n(60, 20.5, 0.5), n(60, 21.0, 1.0),
        n(67, 22.0, 0.5), n(64, 22.5, 0.5), n(67, 23.0, 0.5), n(69, 23.5, 0.5),
        n(60, 24.0, 0.5), n(60, 24.5, 0.5), n(60, 25.0, 1.0),
        n(69, 26.0, 0.5), n(67, 26.5, 0.5), n(64, 27.0, 0.5), n(67, 27.5, 0.5),
        n(69, 28.0, 0.5), n(67, 28.5, 0.5), n(64, 29.0, 0.5), n(62, 29.5, 0.5),
        n(60, 30.0, 0.5), n(60, 30.5, 0.5), n(60, 31.0, 1.0),
    )

    // 绣荷包：C 大调五声，2/4，16 小节 × 2 遍；旋律按传统山西民歌简谱转写
    private val xiuhebaoFirst = listOf(
        n(67, 0.0, 0.5), n(67, 0.5, 0.5), n(72, 1.0, 0.5), n(74, 1.5, 0.5),
        n(67, 2.0, 0.5), n(65, 2.5, 0.5), n(67, 3.0, 1.0),
        n(72, 4.0, 0.25), n(67, 4.25, 0.25), n(69, 4.5, 0.25), n(67, 4.75, 0.25), n(65, 5.0, 0.25), n(62, 5.25, 0.75),
        n(60, 6.0, 2.0),
        n(62, 8.0, 0.5), n(67, 8.5, 0.5), n(72, 9.0, 1.0),
        n(67, 10.0, 0.25), n(69, 10.25, 0.25), n(65, 10.5, 0.25), n(62, 10.75, 0.25), n(60, 11.0, 1.0),
        n(65, 12.0, 0.25), n(65, 12.25, 0.25), n(62, 12.5, 0.25), n(60, 12.75, 0.25), n(62, 13.0, 0.5), n(69, 13.5, 0.5),
        n(67, 14.0, 2.0),
        n(67, 16.0, 0.5), n(67, 16.5, 0.5), n(72, 17.0, 0.5), n(74, 17.5, 0.5),
        n(67, 18.0, 0.5), n(65, 18.5, 0.5), n(67, 19.0, 1.0),
        n(72, 20.0, 0.25), n(67, 20.25, 0.25), n(69, 20.5, 0.25), n(67, 20.75, 0.25), n(65, 21.0, 0.25), n(62, 21.25, 0.75),
        n(60, 22.0, 2.0),
        n(62, 24.0, 0.5), n(67, 24.5, 0.5), n(72, 25.0, 1.0),
        n(67, 26.0, 0.25), n(69, 26.25, 0.25), n(65, 26.5, 0.25), n(62, 26.75, 0.25), n(60, 27.0, 1.0),
        n(65, 28.0, 0.25), n(67, 28.25, 0.25), n(67, 28.5, 0.25), n(69, 28.75, 0.25), n(60, 29.0, 1.0),
        n(67, 30.0, 0.5), n(65, 30.5, 0.5), n(67, 31.0, 1.0),
    )

    // 小放牛：C 大调五声，2/4，16 小节 × 2 遍；旋律按传统河北民歌简谱转写
    private val xiaofangniuFirst = listOf(
        n(67, 0.0, 0.5), n(64, 0.5, 0.5), n(67, 1.0, 1.0),
        n(69, 2.5, 0.5), n(67, 3.0, 1.0),
        n(64, 4.0, 1.0), n(67, 5.0, 0.25), n(69, 5.25, 0.25), n(72, 5.5, 0.5),
        n(67, 6.0, 0.5), n(64, 6.5, 0.5), n(62, 7.0, 1.0),
        n(67, 8.0, 0.5), n(64, 8.5, 0.5), n(67, 9.0, 0.5), n(64, 9.5, 0.5),
        n(62, 10.0, 0.5), n(67, 10.5, 0.5), n(64, 11.0, 0.5), n(62, 11.5, 0.5),
        n(60, 12.0, 1.0), n(62, 13.0, 0.25), n(60, 13.25, 0.25), n(69, 13.5, 0.5),
        n(67, 14.0, 1.0), n(69, 15.0, 1.0),
        n(60, 16.0, 0.5), n(69, 16.5, 0.5), n(60, 17.0, 0.5), n(60, 17.5, 0.5),
        n(60, 18.0, 0.5), n(62, 18.5, 0.25), n(69, 18.75, 0.25), n(64, 19.0, 0.25), n(67, 19.25, 0.25), n(72, 19.5, 0.5),
        n(67, 20.0, 0.5), n(64, 20.5, 0.5), n(62, 21.0, 1.0),
        n(67, 22.0, 0.5), n(64, 22.5, 0.5), n(67, 23.0, 0.5), n(64, 23.5, 0.5),
        n(62, 24.0, 0.5), n(67, 24.5, 0.5), n(64, 25.0, 0.5), n(62, 25.5, 0.5),
        n(60, 26.0, 0.5), n(62, 26.5, 0.5), n(64, 27.0, 0.5), n(67, 27.5, 0.5),
        n(62, 28.0, 0.5), n(60, 28.5, 0.5), n(69, 29.0, 0.5), n(60, 29.5, 0.5),
        n(67, 30.0, 2.0),
    )

    // Jingle Bells：C 大调，4 遍
    private val jingleTheme = listOf(
        n(64, 0), n(64, 1), n(64, 2, 2),
        n(64, 4), n(64, 5), n(64, 6, 2),
        n(64, 8), n(67, 9), n(72, 10), n(74, 11), n(64, 12, 2), n(64, 14, 2),
        n(65, 16), n(65, 17), n(65, 18), n(65, 19),
        n(65, 20), n(64, 21), n(64, 22), n(64, 23),
    )

    // 欢乐颂：C 大调，两遍
    private val odeTheme = listOf(
        n(64, 0), n(64, 1), n(65, 2), n(67, 3),
        n(67, 4), n(65, 5), n(64, 6), n(62, 7),
        n(60, 8), n(60, 9), n(62, 10), n(64, 11),
        n(64, 12, 1.5), n(62, 13.5, 0.5), n(62, 14, 2),
        n(64, 16), n(64, 17), n(65, 18), n(67, 19),
        n(67, 20), n(65, 21), n(64, 22), n(62, 23),
        n(60, 24), n(60, 25), n(62, 26), n(64, 27),
        n(62, 28, 1.5), n(60, 29.5, 0.5), n(60, 30, 2),
    )

    // 绿袖子：A 小调，5 句
    private val greenA = listOf(
        n(57, 0, 2), n(60, 2), n(62, 3, 2),
        n(64, 5, 0.5), n(65, 5.5, 0.5), n(64, 6), n(62, 7, 2),
        n(59, 9), n(57, 10, 2),
    )
    private val greenB = listOf(
        n(60, 0, 2), n(62, 2), n(64, 3, 2),
        n(65, 5, 0.5), n(67, 5.5, 0.5), n(65, 6), n(64, 7, 2),
        n(62, 9), n(60, 10, 2),
    )
    private val greenC = listOf(
        n(57, 0, 2), n(60, 2), n(62, 3, 2),
        n(64, 5, 0.5), n(65, 5.5, 0.5), n(67, 6), n(69, 7, 2),
        n(67, 9), n(64, 10, 2),
    )
    private val greenD = listOf(
        n(65, 0, 2), n(64, 2), n(62, 3, 2),
        n(60, 5, 0.5), n(59, 5.5, 0.5), n(57, 6), n(59, 7, 2),
        n(60, 9), n(57, 10, 2),
    )

    private val twinkleProgression = listOf(
        major(60), major(65), major(60), major(67),
        major(60), major(65), major(67), major(60),
    )

    private val twoTigersProgression = listOf(
        major(60), major(60), major(67), major(67),
        major(60), major(60), major(67), major(60),
    )

    private val happyBirthdayProgression = listOf(
        major(60), major(67), major(67), major(60),
        major(60), major(65), major(60), major(67),
        major(60), major(65), major(67), major(60),
    )

    private val farewellProgression = listOf(
        major(60), major(67), minor(57), minor(52),
        major(65), major(60), major(67), major(60),
    )

    private val jasmineProgression = listOf(
        major(60), minor(57), major(65), major(67),
        major(60), minor(57), major(67), major(60),
    )

    private val wuxijingProgression = listOf(
        major(60), major(65), minor(57), major(60),
        major(60), major(67), minor(57), major(65),
        minor(57), major(65), major(60), major(67),
        major(65), major(60), major(67), major(60),
        minor(57), major(67), major(60), major(60),
    )

    private val zizhudiaoProgression = listOf(
        major(60), minor(57), major(67), major(60),
        major(60), minor(57), major(67), major(60),
        major(65), major(60), major(67), major(60),
        major(65), major(67), major(60), major(60),
        major(67), major(60), major(67), major(60),
    )

    private val fengyangProgression = listOf(
        major(60), major(60), major(65), major(60),
        major(65), major(67), major(60), major(67),
    )

    private val fangmaProgression = listOf(
        major(60), major(67), major(60),
        major(60), major(67), major(60),
    )

    private val mengjiangnvProgression = listOf(
        major(60), major(67), major(60), major(67),
        major(60), major(67), major(60), major(67),
        major(65), major(60), major(67), major(60),
        major(65), major(67), major(60), major(67),
    )

    private val xiaobaicaiProgression = listOf(
        major(60), major(67), major(60), major(60),
        major(65), major(60), major(67), major(60),
    )

    private val lanhuahuaProgression = listOf(
        major(60), major(60), major(67), major(60),
        major(65), major(60), major(67), major(60),
    )

    private val yangliuqingProgression = listOf(
        major(60), major(60), major(67), major(60),
        major(67), major(60), major(67), major(60),
        major(65), major(60), major(67), major(60),
        major(65), major(60), major(67), major(60),
    )

    private val xiuhebaoProgression = listOf(
        major(60), major(67), major(60), major(67),
        major(60), major(67), major(65), major(67),
        major(60), major(67), major(60), major(67),
        major(60), major(67), major(65), major(67),
    )

    private val xiaofangniuProgression = listOf(
        major(60), major(60), major(65), major(60),
        major(67), major(60), major(65), major(67),
        major(60), major(65), major(60), major(67),
        major(60), major(65), major(67), major(60),
    )

    private val jingleProgression = listOf(
        major(60), major(60), major(60), major(67),
        major(60), major(67), major(60), major(60),
    )

    private val odeProgression = listOf(
        major(60), major(67), minor(57), minor(52),
        major(65), major(60), major(67), major(60),
    )

    private val greensleevesProgression = listOf(
        minor(57), major(67), major(60), major(64),
    )

    val charts: Map<String, SynthSong> = mapOf(
        "twinkle" to SynthSong(
            id = "twinkle",
            bpm = 100,
            beatsPerBar = 4,
            totalBeats = 96,
            melody = twinkleTheme + repeatAt(twinkleTheme, 48.0),
            chords = chordBars(twinkleProgression, 4, 96),
            drumPattern = drumPattern(96, 4, listOf(0, 2), listOf(1, 3)),
        ),
        "two_tigers" to SynthSong(
            id = "two_tigers",
            bpm = 110,
            beatsPerBar = 4,
            totalBeats = 64,
            melody = twoTigersTheme + repeatAt(twoTigersTheme, 32.0),
            chords = chordBars(twoTigersProgression, 4, 64),
            drumPattern = drumPattern(64, 4, listOf(0, 2), listOf(1, 3)),
        ),
        "happy_birthday" to SynthSong(
            id = "happy_birthday",
            bpm = 90,
            beatsPerBar = 3,
            totalBeats = 36,
            melody = happyBirthdayBase + happyBirthdayCoda,
            chords = chordBars(happyBirthdayProgression, 3, 36),
            drumPattern = drumPattern(36, 3, listOf(0), listOf(1, 2), hatStep = 1.0),
        ),
        "farewell" to SynthSong(
            id = "farewell",
            bpm = 72,
            beatsPerBar = 4,
            totalBeats = 72,
            melody = farewellA +
                repeatAt(farewellB, 12.0) +
                repeatAt(farewellC, 24.0) +
                repeatAt(farewellA, 36.0) +
                repeatAt(farewellB, 48.0) +
                repeatAt(farewellC, 60.0),
            chords = chordBars(farewellProgression, 4, 72),
            drumPattern = drumPattern(72, 4, listOf(0, 2), listOf(1, 3), hatStep = 1.0),
        ),
        "jasmine" to SynthSong(
            id = "jasmine",
            bpm = 84,
            beatsPerBar = 4,
            totalBeats = 84,
            melody = jasmineA +
                repeatAt(jasmineB, 12.0) +
                repeatAt(jasmineC, 24.0) +
                repeatAt(jasmineA, 36.0) +
                repeatAt(jasmineB, 48.0) +
                repeatAt(jasmineC, 60.0) +
                repeatAt(jasmineA, 72.0),
            chords = chordBars(jasmineProgression, 4, 84),
            drumPattern = drumPattern(84, 4, listOf(0, 2), listOf(1, 3)),
        ),
        "wuxijing" to SynthSong(
            id = "wuxijing",
            bpm = 84,
            beatsPerBar = 2,
            totalBeats = 80,
            melody = wuxijingFirst + repeatAt(wuxijingFirst, 40.0),
            chords = chordBars(wuxijingProgression, 2, 80),
            drumPattern = drumPattern(80, 2, listOf(0), listOf(1)),
        ),
        "zizhudiao" to SynthSong(
            id = "zizhudiao",
            bpm = 84,
            beatsPerBar = 2,
            totalBeats = 80,
            melody = zizhudiaoFirst + repeatAt(zizhudiaoFirst, 40.0),
            chords = chordBars(zizhudiaoProgression, 2, 80),
            drumPattern = drumPattern(80, 2, listOf(0), listOf(1)),
        ),
        "fengyang" to SynthSong(
            id = "fengyang",
            bpm = 96,
            beatsPerBar = 4,
            totalBeats = 64,
            melody = fengyangFirst + repeatAt(fengyangFirst, 32.0),
            chords = chordBars(fengyangProgression, 4, 64),
            drumPattern = drumPattern(64, 4, listOf(0, 2), listOf(1, 3)),
        ),
        "fangma" to SynthSong(
            id = "fangma",
            bpm = 88,
            beatsPerBar = 2,
            totalBeats = 48,
            melody = fangmaFirst +
                repeatAt(fangmaFirst, 12.0) +
                repeatAt(fangmaFirst, 24.0) +
                repeatAt(fangmaFirst, 36.0),
            chords = chordBars(fangmaProgression, 2, 48),
            drumPattern = drumPattern(48, 2, listOf(0), listOf(1)),
        ),
        "mengjiangnv" to SynthSong(
            id = "mengjiangnv",
            bpm = 60,
            beatsPerBar = 2,
            totalBeats = 64,
            melody = mengjiangnvFirst + repeatAt(mengjiangnvFirst, 32.0),
            chords = chordBars(mengjiangnvProgression, 2, 64),
            drumPattern = drumPattern(64, 2, listOf(0), listOf(1), hatStep = 1.0),
        ),
        "xiaobaicai" to SynthSong(
            id = "xiaobaicai",
            bpm = 72,
            beatsPerBar = 3,
            totalBeats = 48,
            melody = xiaobaicaiFirst + repeatAt(xiaobaicaiFirst, 24.0),
            chords = chordBars(xiaobaicaiProgression, 3, 48),
            drumPattern = drumPattern(48, 3, listOf(0), listOf(1, 2), hatStep = 1.0),
        ),
        "lanhuahua" to SynthSong(
            id = "lanhuahua",
            bpm = 76,
            beatsPerBar = 2,
            totalBeats = 64,
            melody = lanhuahuaFirst +
                repeatAt(lanhuahuaFirst, 16.0) +
                repeatAt(lanhuahuaFirst, 32.0) +
                repeatAt(lanhuahuaFirst, 48.0),
            chords = chordBars(lanhuahuaProgression, 2, 64),
            drumPattern = drumPattern(64, 2, listOf(0), listOf(1)),
        ),
        "yangliuqing" to SynthSong(
            id = "yangliuqing",
            bpm = 100,
            beatsPerBar = 2,
            totalBeats = 64,
            melody = yangliuqingFirst + repeatAt(yangliuqingFirst, 32.0),
            chords = chordBars(yangliuqingProgression, 2, 64),
            drumPattern = drumPattern(64, 2, listOf(0), listOf(1)),
        ),
        "xiuhebao" to SynthSong(
            id = "xiuhebao",
            bpm = 80,
            beatsPerBar = 2,
            totalBeats = 64,
            melody = xiuhebaoFirst + repeatAt(xiuhebaoFirst, 32.0),
            chords = chordBars(xiuhebaoProgression, 2, 64),
            drumPattern = drumPattern(64, 2, listOf(0), listOf(1), hatStep = 1.0),
        ),
        "xiaofangniu" to SynthSong(
            id = "xiaofangniu",
            bpm = 100,
            beatsPerBar = 2,
            totalBeats = 64,
            melody = xiaofangniuFirst + repeatAt(xiaofangniuFirst, 32.0),
            chords = chordBars(xiaofangniuProgression, 2, 64),
            drumPattern = drumPattern(64, 2, listOf(0), listOf(1)),
        ),
        "jingle_bells" to SynthSong(
            id = "jingle_bells",
            bpm = 120,
            beatsPerBar = 4,
            totalBeats = 96,
            melody = jingleTheme +
                repeatAt(jingleTheme, 24.0) +
                repeatAt(jingleTheme, 48.0) +
                repeatAt(jingleTheme, 72.0),
            chords = chordBars(jingleProgression, 4, 96),
            drumPattern = drumPattern(96, 4, listOf(0, 2), listOf(1, 3)),
        ),
        "ode_to_joy" to SynthSong(
            id = "ode_to_joy",
            bpm = 96,
            beatsPerBar = 4,
            totalBeats = 64,
            melody = odeTheme + repeatAt(odeTheme, 32.0),
            chords = chordBars(odeProgression, 4, 64),
            drumPattern = drumPattern(64, 4, listOf(0, 2), listOf(1, 3), hatStep = 1.0),
        ),
        "greensleeves" to SynthSong(
            id = "greensleeves",
            bpm = 80,
            beatsPerBar = 3,
            totalBeats = 60,
            melody = greenA +
                repeatAt(greenB, 12.0) +
                repeatAt(greenC, 24.0) +
                repeatAt(greenD, 36.0) +
                repeatAt(greenA, 48.0),
            chords = chordBars(greensleevesProgression, 3, 60),
            drumPattern = drumPattern(60, 3, listOf(0), listOf(1, 2), hatStep = 1.0),
        ),
    )
}
