package com.boai.baktv.data.model

import com.boai.baktv.data.search.SongIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongCodeTest {

    @Test
    fun `编号稳定且为五位`() {
        val first = SongCode.of("nas:abc123")
        assertEquals(first, SongCode.of("nas:abc123"))
        assertEquals(5, first.length)
        assertTrue(first.toInt() in 10_000..99_999)
    }

    @Test
    fun `可按编号搜索`() {
        val song = Song(id = "nas:abc123", title = "晴天", artist = "周杰伦", source = SongSource.NAS)
        val index = SongIndex()
        val result = index.search(index.index(listOf(song)), SongCode.of(song.id))
        assertEquals(listOf(song), result)
    }
}
