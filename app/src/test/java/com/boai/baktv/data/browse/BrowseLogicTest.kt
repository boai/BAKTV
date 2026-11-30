package com.boai.baktv.data.browse

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseLogicTest {

    private fun song(
        id: String,
        artist: String = "歌手A",
        source: SongSource = SongSource.BUILTIN,
        addedAt: String? = null,
        language: String? = "zh",
    ) = Song(
        id = id,
        title = id,
        artist = artist,
        source = source,
        addedAt = addedAt,
        language = language,
    )

    @Test
    fun `歌手分组按数量降序且空歌手归为未知`() {
        val songs = listOf(
            song("a1", "A"),
            song("a2", "A"),
            song("b1", "B"),
            song("x1", ""),
        )
        val groups = artistGroups(songs)
        assertEquals(listOf("A", "B", "未知歌手"), groups.map { it.artist })
        assertEquals(2, groups.first().songs.size)
        assertEquals(listOf("x1"), songsByArtist(songs, "未知歌手").map { it.id })
    }

    @Test
    fun `语种分类区分中英纯音乐并单独列出在线`() {
        val songs = listOf(
            song("zh", language = "zh"),
            song("en", language = "en"),
            song("inst", language = "纯音乐"),
            song("online", source = SongSource.ONLINE, language = "spa"),
        )
        assertEquals(listOf("zh"), songsForLanguage(songs, LanguageCategory.Chinese).map { it.id })
        assertEquals(listOf("en"), songsForLanguage(songs, LanguageCategory.English).map { it.id })
        assertEquals(listOf("inst"), songsForLanguage(songs, LanguageCategory.Instrumental).map { it.id })
        assertEquals(listOf("online"), songsForLanguage(songs, LanguageCategory.Online).map { it.id })
    }

    @Test
    fun `分类过滤与最新排序`() {
        val songs = listOf(
            song("builtinNew", source = SongSource.BUILTIN, addedAt = "2026-11-30"),
            song("builtinOld", source = SongSource.BUILTIN, addedAt = null),
            song("online", source = SongSource.ONLINE, addedAt = "2026-11-27"),
            song("local", source = SongSource.LOCAL, addedAt = "2026-11-01"),
        )
        assertEquals(
            listOf("builtinNew", "online", "local"),
            songsForCategory(songs, CategoryKey.Newest).map { it.id },
        )
        assertEquals(listOf("local"), songsForCategory(songs, CategoryKey.Local).map { it.id })
        assertEquals(listOf("online"), songsForCategory(songs, CategoryKey.Online).map { it.id })
        assertEquals(
            listOf("builtinNew", "builtinOld"),
            songsForCategory(songs, CategoryKey.Builtin).map { it.id },
        )
    }

    @Test
    fun `空列表不崩溃`() {
        assertTrue(artistGroups(emptyList()).isEmpty())
        assertTrue(songsForCategory(emptyList(), CategoryKey.Newest).isEmpty())
        assertTrue(songsForLanguage(emptyList(), LanguageCategory.Chinese).isEmpty())
    }
}
