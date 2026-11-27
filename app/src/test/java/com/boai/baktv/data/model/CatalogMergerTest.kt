package com.boai.baktv.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 目录合并规则：来源优先级为 local > builtin > online；同 id 只保留先出现的一条。
 */
class CatalogMergerTest {

    private fun song(id: String, source: SongSource) = Song(
        id = id,
        title = id,
        artist = "测试",
        source = source,
    )

    @Test
    fun `同 id 时保留高优先级来源`() {
        val local = song("same", SongSource.LOCAL)
        val builtin = song("same", SongSource.BUILTIN)
        val merged = CatalogMerger.merge(listOf(listOf(local), listOf(builtin)))
        assertEquals(1, merged.size)
        assertEquals(SongSource.LOCAL, merged[0].source)
    }

    @Test
    fun `无冲突时保持优先级顺序`() {
        val merged = CatalogMerger.merge(
            listOf(
                listOf(song("l", SongSource.LOCAL)),
                listOf(song("b", SongSource.BUILTIN)),
                listOf(song("o", SongSource.ONLINE)),
            )
        )
        assertEquals(listOf("l", "b", "o"), merged.map { it.id })
    }

    @Test
    fun `空来源不报错`() {
        assertEquals(emptyList<Song>(), CatalogMerger.merge(emptyList()))
        assertEquals(emptyList<Song>(), CatalogMerger.merge(listOf(emptyList(), emptyList())))
    }
}
