package com.boai.baktv.data.search

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SongIndexTest {

    private val song = Song(
        id = "s1",
        title = "小星星",
        artist = "传统",
        tags = listOf("儿歌", "一闪一闪亮晶晶"),
        source = SongSource.BUILTIN,
    )

    private fun index() = SongIndex().index(listOf(song))

    @Test
    fun `歌手拼音首字母与全拼可被搜索`() {
        val artistSong = Song(
            id = "a1",
            title = "说好的幸福呢",
            artist = "周杰伦",
            source = SongSource.ONLINE,
        )
        val indexed = SongIndex().index(listOf(artistSong))
        assertEquals(listOf(artistSong), SongIndex().search(indexed, "zjl"))
        assertEquals(listOf(artistSong), SongIndex().search(indexed, "zhoujielun"))
    }

    @Test
    fun `内置曲目歌手李叔同首字母`() {
        val artistSong = Song(
            id = "b1",
            title = "送别",
            artist = "李叔同",
            source = SongSource.BUILTIN,
        )
        val indexed = SongIndex().index(listOf(artistSong))
        assertEquals(listOf(artistSong), SongIndex().search(indexed, "lst"))
    }

    @Test
    fun `拼音首字母、全拼、中文与标签都能命中`() {
        assertEquals(listOf(song), SongIndex().search(index(), "ysysljj"))
        assertEquals(listOf(song), SongIndex().search(index(), "xiaoxingxing"))
        assertEquals(listOf(song), SongIndex().search(index(), "小星星"))
        assertEquals(listOf(song), SongIndex().search(index(), "xxx"))
    }

    @Test
    fun `多关键词要求全部命中`() {
        assertEquals(listOf(song), SongIndex().search(index(), "小星星 儿歌"))
        assertEquals(emptyList<Song>(), SongIndex().search(index(), "小星星 不存在"))
    }

    @Test
    fun `空查询返回全部`() {
        assertEquals(listOf(song), SongIndex().search(index(), ""))
    }
}
