package com.boai.baktv.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameParserTest {

    @Test
    fun `歌手 歌名`() {
        assertEquals(ParsedName("晴天", "周杰伦"), FileNameParser.parse("周杰伦 - 晴天.mp3"))
        assertEquals(ParsedName("晴天", "周杰伦"), FileNameParser.parse("01. 周杰伦 - 晴天.flac"))
    }

    @Test
    fun `歌手在前且歌名较长`() {
        assertEquals(ParsedName("说好的幸福呢", "周杰伦"), FileNameParser.parse("周杰伦 - 说好的幸福呢.mp3"))
        assertEquals(ParsedName("晴天", "周杰伦"), FileNameParser.parse("01 - 周杰伦 - 晴天.mp3"))
    }

    @Test
    fun `无分隔符与未知歌手`() {
        assertEquals(ParsedName("test", "未知"), FileNameParser.parse("test.mp3"))
        assertEquals(ParsedName("孤勇者", "未知"), FileNameParser.parse("01 孤勇者.mp3"))
    }

    @Test
    fun `多段时第一段作为歌手`() {
        assertEquals(ParsedName("晴天 - Live", "周杰伦"), FileNameParser.parse("周杰伦 - 晴天 - Live.mp3"))
    }
}
