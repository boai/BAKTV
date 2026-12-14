package com.boai.baktv.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTimingTest {

    @Test
    fun `歌词扫光按字数和下一行间隔取较短时长`() {
        val lines = listOf(
            LrcLine(0L, "十个字左右的歌词内容"),
            LrcLine(6_000L, "下一句"),
        )
        val duration = LrcParser.estimatedLineDuration(lines[0], lines[1].startMs)
        assertEquals(3_800L, duration)
        assertEquals(0.5f, LrcParser.lineProgress(lines, 0, 1_900L), 0.01f)
        assertEquals(1f, LrcParser.lineProgress(lines, 0, 4_500L), 0.01f)
    }

    @Test
    fun `下一行来得很近时按实际间隔完成`() {
        val lines = listOf(LrcLine(0L, "十个字左右的歌词内容"), LrcLine(1_500L, "下一句"))
        assertEquals(1_500L, LrcParser.estimatedLineDuration(lines[0], lines[1].startMs))
        assertEquals(0.5f, LrcParser.lineProgress(lines, 0, 750L), 0.01f)
    }

    @Test
    fun `最后一行按估算时长推进且标点不占时间`() {
        val lines = listOf(LrcLine(1_000L, "你好，世界！"))
        val duration = LrcParser.estimatedLineDuration(lines[0], null)
        assertEquals(1_880L, duration)
        assertEquals(0.5f, LrcParser.lineProgress(lines, 0, 1_940L), 0.01f)
        val empty = listOf(LrcLine(0L, "你好，世界！"))
        assertEquals(1_880L, LrcParser.estimatedLineDuration(empty[0], null))
    }
}
