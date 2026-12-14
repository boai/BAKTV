package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFilterTest {

    private val builtin = Song(id = "b1", title = "小星星", artist = "传统儿歌", source = SongSource.BUILTIN)
    private val online = Song(id = "o1", title = "晴天", artist = "周杰伦", source = SongSource.ONLINE)
    private val nas = Song(id = "n1", title = "海阔天空", artist = "Beyond", source = SongSource.NAS)
    private val local = Song(id = "l1", title = "后来", artist = "刘若英", source = SongSource.LOCAL)
    private val songs = listOf(builtin, online, nas, local)

    @Test
    fun `全部筛选包含内置曲目且数量与顶部总数一致`() {
        val all = filterLibrary(songs, LibraryFilter.All, emptyList())
        assertEquals(songs.size, all.size)
        assertTrue(all.any { it.id == builtin.id })
        assertEquals(songs.size, libraryFilterCount(LibraryFilter.All, songs, emptyList()))
    }

    @Test
    fun `各来源筛选数量与实际列表一致`() {
        assertEquals(1, libraryFilterCount(LibraryFilter.Online, songs, emptyList()))
        assertEquals(1, libraryFilterCount(LibraryFilter.Nas, songs, emptyList()))
        assertEquals(1, libraryFilterCount(LibraryFilter.Local, songs, emptyList()))
        assertEquals(1, libraryFilterCount(LibraryFilter.Builtin, songs, emptyList()))
        assertEquals(
            listOf("o1"),
            filterLibrary(songs, LibraryFilter.Online, emptyList()).map { it.id },
        )
        assertEquals(
            listOf("n1"),
            filterLibrary(songs, LibraryFilter.Nas, emptyList()).map { it.id },
        )
    }

    @Test
    fun `收藏数量只统计曲库里存在的歌曲`() {
        val favorites = listOf("o1", "missing-id")
        assertEquals(
            listOf("o1"),
            filterLibrary(songs, LibraryFilter.Favorite, favorites).map { it.id },
        )
        assertEquals(1, libraryFilterCount(LibraryFilter.Favorite, songs, favorites))
    }
}
