package com.boai.baktv.playback.synth

import com.boai.baktv.data.builtin.BuiltinSongs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class SynthRendererTest {

    private fun rms(pcm: ShortArray): Double =
        sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size.coerceAtLeast(1))

    private fun chart() = SynthSong(
        id = "test",
        bpm = 120,
        beatsPerBar = 4,
        totalBeats = 4,
        melody = listOf(
            NoteEvent(60, 0.0, 1.0),
            NoteEvent(62, 1.0, 1.0),
            NoteEvent(64, 2.0, 2.0),
        ),
        chords = listOf(ChordEvent(48, ChordQuality.MAJOR, 0.0, 4.0)),
        drumPattern = DrumPattern(
            kickBeats = listOf(0.0, 2.0),
            snareBeats = listOf(1.0, 3.0),
            hatBeats = listOf(0.0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5),
        ),
    )

    @Test
    fun `渲染长度、双轨非静音且不削波`() = runTest {
        val out = SynthRenderer(sampleRate = 8000).render(chart())

        assertEquals(16_000, out.frameCount)
        assertEquals(32_000, out.accompanimentPcm.size)
        assertEquals(32_000, out.melodyPcm.size)
        assertEquals(2_000L, out.durationMs)
        assertTrue(out.accompanimentPcm.any { it != 0.toShort() })
        assertTrue(out.melodyPcm.any { it != 0.toShort() })
        assertNotEquals(out.accompanimentPcm.take(256), out.melodyPcm.take(256))
        assertTrue(out.accompanimentPcm.maxOf { kotlin.math.abs(it.toInt()) } < 32767)
        assertTrue(out.melodyPcm.maxOf { kotlin.math.abs(it.toInt()) } < 32767)
    }

    @Test
    fun `空旋律也能渲染伴奏`() = runTest {
        val out = SynthRenderer(sampleRate = 8000).render(
            chart().copy(melody = emptyList(), totalBeats = 2)
        )
        assertEquals(8_000, out.frameCount)
        assertTrue(out.accompanimentPcm.any { it != 0.toShort() })
        assertTrue(out.melodyPcm.all { it == 0.toShort() })
    }

    @Test
    fun `所有内置曲目旋律轨与伴奏轨都有声音`() = runTest {
        BuiltinSongs.songs.forEach { song ->
            val chart = BuiltinSongs.chartFor(song.synthId)
            assertTrue("缺少编曲：${song.title}", chart != null)
            val out = SynthRenderer(sampleRate = 4000).render(chart!!)
            val melodyRms = rms(out.melodyPcm)
            val accompanimentRms = rms(out.accompanimentPcm)
            println("${song.title}: melodyRms=$melodyRms accompanimentRms=$accompanimentRms")
            assertTrue("旋律轨静音：${song.title}", melodyRms > 100.0)
            assertTrue("伴奏轨静音：${song.title}", accompanimentRms > 100.0)
        }
    }
}
