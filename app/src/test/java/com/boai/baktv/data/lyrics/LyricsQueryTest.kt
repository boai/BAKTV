package com.boai.baktv.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsQueryTest {

    @Test
    fun `清洗音质标签、序号与歌手别名`() {
        assertEquals("辞九门回忆", LyricsQuery.cleanTitle("辞九门回忆【十倍音质】"))
        assertEquals("辞九门回忆", LyricsQuery.coreTitle("辞九门回忆 (DJ版)"))
        assertEquals("邓寓君(等什么君)", LyricsQuery.cleanArtist("0217.邓寓君(等什么君)"))
        assertEquals(setOf("邓寓君", "等什么君"), LyricsQuery.artistTokens("邓寓君(等什么君)"))
        assertEquals(setOf("等什么君", "邓寓君"), LyricsQuery.artistTokens("等什么君(邓寓君)"))
        assertEquals("邓寓君", LyricsQuery.primaryArtist("邓寓君(等什么君)"))
        assertTrue(LyricsQuery.artistTokens("未知").isEmpty())
    }

    @Test
    fun `生成从精确到宽松的查询候选`() {
        val queries = LyricsQuery.queries("辞九门回忆【十倍音质】", "0217.邓寓君(等什么君)")
        assertEquals("辞九门回忆" to "邓寓君(等什么君)", queries.first())
        assertTrue(queries.any { it == ("辞九门回忆" to "邓寓君") })
        assertTrue(queries.any { it == ("辞九门回忆" to null) })
        assertEquals(queries.distinct(), queries)
    }

    @Test
    fun `有时间戳解析为同步歌词，无时间戳回退纯文本并过滤元数据`() {
        val synced = parseLyrics("[ti:测试]\n[00:01.50]第一句")
        assertEquals(1, synced.timed.size)
        assertTrue(synced.plain.isEmpty())

        val plain = parseLyrics("[ti:测试]\n第一句\n\n第二句")
        assertTrue(plain.timed.isEmpty())
        assertEquals(listOf("第一句", "第二句"), plain.plain)
        assertFalse(plain.isEmpty)

        assertTrue(parseLyrics("").isEmpty)
        assertTrue(parseLyrics("[ti:只有元数据]").isEmpty)
    }
}
