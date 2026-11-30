package com.boai.baktv.data.builtin

import com.boai.baktv.data.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 内置曲库必须离线可用、元数据完整：id 唯一、都有合成编曲 id 与许可说明。
 */
class BuiltinSongsTest {

    @Test
    fun `内置曲目 id 唯一且有许可信息`() {
        assertTrue(BuiltinSongs.songs.size >= 8)
        assertEquals(BuiltinSongs.songs.size, BuiltinSongs.songs.map { it.id }.toSet().size)
        BuiltinSongs.songs.forEach { song ->
            assertEquals(SongSource.BUILTIN, song.source)
            assertNotNull("缺少许可：${song.title}", song.license)
            assertNotNull("缺少编曲 id：${song.title}", song.synthId)
            assertNotNull("缺少时长：${song.title}", song.durationSec)
        }
    }

    @Test
    fun `标题不重复且按设计包含儿歌民歌与纯音乐`() {
        assertEquals(BuiltinSongs.songs.size, BuiltinSongs.songs.map { it.title }.toSet().size)
        val tags = BuiltinSongs.songs.flatMap { it.tags }.toSet()
        assertTrue(tags.contains("儿歌"))
        assertTrue(tags.contains("民歌"))
        assertTrue(tags.contains("纯音乐"))
    }
}
