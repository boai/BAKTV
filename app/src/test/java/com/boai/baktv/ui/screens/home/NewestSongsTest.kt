package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Test

class NewestSongsTest {

    private fun song(id: String, source: SongSource, addedAt: String?) =
        Song(id = id, title = id, artist = "t", source = source, addedAt = addedAt)

    @Test
    fun `最新加入只含有日期的内置歌并按日期倒序`() {
        val oldBuiltin = song("builtin:old", SongSource.BUILTIN, null)
        val newBuiltin = song("builtin:new", SongSource.BUILTIN, "2026-11-30")
        val online = song("ia:one", SongSource.ONLINE, "2026-11-27")

        val newest = newestSongs(listOf(oldBuiltin, newBuiltin), listOf(online))

        assertEquals(listOf("builtin:new", "ia:one"), newest.map { it.id })
    }

    @Test
    fun `最新加入最多取 20 首`() {
        val online = (1..30).map { song("ia:$it", SongSource.ONLINE, "2026-11-27") }
        assertEquals(20, newestSongs(emptyList(), online).size)
    }
}
