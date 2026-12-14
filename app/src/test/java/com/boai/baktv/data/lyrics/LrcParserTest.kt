package com.boai.baktv.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {

    @Test
    fun `多时间戳与 offset`() {
        val lines = LrcParser.parse(
            """
                [offset:100]
                [00:01.00][00:03.00]你好
                [00:05.5]世界
            """.trimIndent()
        )
        assertEquals(listOf(1100L, 3100L, 5600L), lines.map { it.startMs })
        assertEquals("你好", lines[0].text)
        assertEquals(1, LrcParser.currentIndex(lines, 4000))
        assertEquals(-1, LrcParser.currentIndex(lines, 500))
    }

    @Test
    fun `忽略元数据空行并按时间排序`() {
        val lines = LrcParser.parse(
            """
                [ar:测试歌手]
                [00:20.00]后面
                [00:10.00]前面

                [00:30.00]
            """.trimIndent()
        )
        assertEquals(listOf(10_000L, 20_000L), lines.map { it.startMs })
        assertEquals(listOf("前面", "后面"), lines.map { it.text })
    }

    @Test
    fun `空歌词返回空列表`() {
        assertEquals(emptyList<LrcLine>(), LrcParser.parse(""))
        assertEquals(-1, LrcParser.currentIndex(emptyList(), 100))
    }

    @Test
    fun `过滤版权提示等噪声歌词行`() {
        val lines = LrcParser.parse(
            """
                [00:01.00]正常歌词
                [03:42.29]未经许可,不得翻唱或使用
                [03:43.00]本歌曲来自某平台
            """.trimIndent()
        )
        assertEquals(listOf("正常歌词"), lines.map { it.text })
        val cleaned = LrcParser.stripNoiseLines("[00:01.00]正常歌词\n[03:42]未经许可,不得翻唱或使用")
        assertEquals("[00:01.00]正常歌词", cleaned)
    }
}
