package com.boai.baktv.data.builtin

import com.boai.baktv.data.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-11-30 新增的 10 首中文公版歌：元数据、歌词与编曲完整性。 */
class BuiltinChineseSongsTest {

    private fun song(id: String) = BuiltinSongs.songs.firstOrNull { it.id == id }

    private fun assertPlayable(id: String, title: String, artist: String) {
        val song = song(id)
        assertNotNull("缺少曲目：$title", song)
        song!!
        assertEquals(title, song.title)
        assertEquals(artist, song.artist)
        assertEquals("2026-11-30", song.addedAt)
        assertEquals("zh", song.language)
        assertTrue("缺少民歌标签：$title", song.tags.contains("民歌"))
        assertNotNull("缺少歌词：$title", song.lrc)
        val chart = BuiltinSongs.chartFor(song.synthId)
        assertNotNull("缺少编曲：$title", chart)
        chart!!
        assertTrue("旋律为空：$title", chart.melody.isNotEmpty())
        assertTrue("和弦为空：$title", chart.chords.isNotEmpty())
        assertEquals(
            "时长不一致：$title",
            song.durationSec!!.toDouble(),
            chart.totalBeats * 60.0 / chart.bpm,
            1.5,
        )
        val lines = LrcParser.parse(song.lrc!!)
        assertTrue("歌词为空：$title", lines.isNotEmpty())
        assertEquals("首行歌词不在 00:00：$title", 0L, lines.first().startMs)
        assertTrue(
            "末行歌词超出曲长：$title",
            lines.last().startMs < song.durationSec!! * 1000L,
        )
    }

    @Test
    fun `无锡景已内置且歌词与编曲有效`() {
        assertPlayable("builtin:wuxijing", "无锡景", "江苏民歌")
    }

    @Test
    fun `紫竹调已内置且歌词与编曲有效`() {
        assertPlayable("builtin:zizhudiao", "紫竹调", "江南民歌")
    }

    @Test
    fun `凤阳花鼓已内置且歌词与编曲有效`() {
        assertPlayable("builtin:fengyang", "凤阳花鼓", "安徽民歌")
    }

    @Test
    fun `放马山歌已内置且歌词与编曲有效`() {
        assertPlayable("builtin:fangma", "放马山歌", "云南民歌")
    }

    @Test
    fun `孟姜女已内置且歌词与编曲有效`() {
        assertPlayable("builtin:mengjiangnv", "孟姜女", "江苏民歌")
    }

    @Test
    fun `小白菜已内置且歌词与编曲有效`() {
        assertPlayable("builtin:xiaobaicai", "小白菜", "河北民歌")
    }

    @Test
    fun `兰花花已内置且歌词与编曲有效`() {
        assertPlayable("builtin:lanhuahua", "兰花花", "陕北民歌")
    }

    @Test
    fun `杨柳青已内置且歌词与编曲有效`() {
        assertPlayable("builtin:yangliuqing", "杨柳青", "扬州民歌")
    }

    @Test
    fun `绣荷包已内置且歌词与编曲有效`() {
        assertPlayable("builtin:xiuhebao", "绣荷包", "山西民歌")
    }

    @Test
    fun `小放牛已内置且歌词与编曲有效`() {
        assertPlayable("builtin:xiaofangniu", "小放牛", "河北民歌")
    }

    @Test
    fun `本批共 10 首且全部有日期与歌词`() {
        val ids = listOf(
            "builtin:wuxijing", "builtin:zizhudiao", "builtin:fengyang",
            "builtin:fangma", "builtin:mengjiangnv", "builtin:xiaobaicai",
            "builtin:lanhuahua", "builtin:yangliuqing", "builtin:xiuhebao",
            "builtin:xiaofangniu",
        )
        ids.forEach { id ->
            val song = song(id)
            assertNotNull("缺少曲目：$id", song)
            assertEquals("缺少日期：$id", "2026-11-30", song!!.addedAt)
            assertNotNull("缺少歌词：$id", song.lrc)
        }
    }
}
