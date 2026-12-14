package com.boai.baktv.ui.screens.search

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchResultsTest {

    private fun song(id: String, source: SongSource = SongSource.ONLINE) = Song(
        id = id,
        title = "歌$id",
        artist = "歌手",
        source = source,
        kind = MediaKind.VIDEO,
    )

    @Test
    fun `合并本地与在线结果时按 id 去重并保留本地在前`() {
        val local = listOf(song("a", SongSource.BUILTIN), song("b"))
        val online = listOf(song("b"), song("c"))

        val merged = mergeSearchResults(local, online, null)

        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
    }

    @Test
    fun `筛选来源时同时对本地和在线结果过滤`() {
        val local = listOf(song("a", SongSource.NAS), song("b"))
        val online = listOf(song("c"))

        assertEquals(
            listOf("b", "c"),
            mergeSearchResults(local, online, SongSource.ONLINE).map { it.id },
        )
        assertEquals(
            listOf("a"),
            mergeSearchResults(local, online, SongSource.NAS).map { it.id },
        )
    }
}
