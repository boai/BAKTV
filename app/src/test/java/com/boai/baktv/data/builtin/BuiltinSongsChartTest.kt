package com.boai.baktv.data.builtin

import com.boai.baktv.data.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinSongsChartTest {

    @Test
    fun `每首内置曲目都有编曲且时长与元数据一致`() {
        BuiltinSongs.songs.forEach { song ->
            val chart = BuiltinSongs.chartFor(song.synthId)
            assertNotNull("缺少编曲：${song.title}", chart)
            chart!!
            assertTrue("旋律为空：${song.title}", chart.melody.isNotEmpty())
            assertTrue("和弦为空：${song.title}", chart.chords.isNotEmpty())
            val seconds = chart.totalBeats * 60.0 / chart.bpm
            assertEquals("时长不一致：${song.title}", song.durationSec!!.toDouble(), seconds, 1.5)
        }
    }

    @Test
    fun `有歌词的内置曲目可以解析且时间为正`() {
        BuiltinSongs.songs.filter { it.lrc != null }.forEach { song ->
            val lines = LrcParser.parse(song.lrc!!)
            assertTrue("歌词为空：${song.title}", lines.isNotEmpty())
            assertTrue("歌词时间非法：${song.title}", lines.all { it.startMs >= 0 })
        }
    }
}
