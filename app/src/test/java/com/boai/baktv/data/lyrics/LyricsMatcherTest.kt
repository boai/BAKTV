package com.boai.baktv.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsMatcherTest {

    @Test
    fun `优先同步歌词并按歌名歌手选优`() {
        val tracks = listOf(
            LrclibTrack(trackName = "送别", artistName = "韩红", syncedLyrics = "[00:01.00]长亭外"),
            LrclibTrack(trackName = "送别", artistName = "韩红", plainLyrics = "纯文本"),
            LrclibTrack(trackName = "别的歌", artistName = "别人", syncedLyrics = "[00:01.00]x"),
        )
        assertEquals("[00:01.00]长亭外", LyricsMatcher.pick(tracks, "送别", "韩红"))
        assertNull(LyricsMatcher.pick(emptyList(), "送别", "韩红"))
    }

    @Test
    fun `没有同步歌词时回退纯文本`() {
        val tracks = listOf(LrclibTrack(trackName = "送别", artistName = "韩红", plainLyrics = "纯文本"))
        assertEquals("纯文本", LyricsMatcher.pick(tracks, "送别", "韩红"))
    }

    @Test
    fun `歌名歌手都不匹配时不返回无关歌词`() {
        val tracks = listOf(LrclibTrack(trackName = "别的歌", artistName = "别人", syncedLyrics = "[00:01.00]x"))
        assertNull(LyricsMatcher.pick(tracks, "送别", "韩红"))
        val sameArtistDifferentSong = listOf(
            LrclibTrack(trackName = "别的歌", artistName = "韩红", syncedLyrics = "[00:01.00]x"),
        )
        assertNull(LyricsMatcher.pick(sameArtistDifferentSong, "送别", "韩红"))
    }

    @Test
    fun `歌手别名顺序不同也能匹配`() {
        val tracks = listOf(
            LrclibTrack(
                trackName = "辞九门回忆",
                artistName = "等什么君(邓寓君)",
                syncedLyrics = "[00:01.00]一曲定重楼",
            ),
        )
        val picked = LyricsMatcher.pick(tracks, "辞九门回忆【十倍音质】", "0217.邓寓君(等什么君)", 240)
        assertEquals("[00:01.00]一曲定重楼", picked)
    }

    @Test
    fun `同时长更接近的版本优先`() {
        val tracks = listOf(
            LrclibTrack(
                trackName = "辞九门回忆",
                artistName = "邓寓君(等什么君)",
                duration = 245.0,
                syncedLyrics = "[00:10.00]慢版本",
            ),
            LrclibTrack(
                trackName = "辞九门回忆",
                artistName = "邓寓君(等什么君)",
                duration = 211.0,
                syncedLyrics = "[00:10.00]短版本",
            ),
        )
        assertEquals(
            "[00:10.00]短版本",
            LyricsMatcher.pick(tracks, "辞九门回忆", "邓寓君(等什么君)", 211),
        )
        assertEquals(
            "[00:10.00]慢版本",
            LyricsMatcher.pick(tracks, "辞九门回忆", "邓寓君(等什么君)", 245),
        )
    }
}
