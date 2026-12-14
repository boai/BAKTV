package com.boai.baktv.ui.components

import com.boai.baktv.data.queue.QueueEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

class QueueUiStatusTest {

    private fun entry(songId: String) = QueueEntry(id = UUID.randomUUID().toString(), songId = songId, addedAt = 0L)

    @Test
    fun `统计队列里同一首歌被点的次数`() {
        val counts = queueCounts(listOf(entry("a"), entry("b"), entry("a")))
        assertEquals(mapOf("a" to 2, "b" to 1), counts)
    }

    @Test
    fun `点歌按钮状态根据已点次数变化`() {
        assertEquals("点歌", queueButtonLabel(0))
        assertEquals("已点 ✓", queueButtonLabel(1))
        assertEquals("已点 ×3", queueButtonLabel(3))
    }

    @Test
    fun `空闲点歌直接开唱时按钮显示正在唱`() {
        assertEquals("正在唱", songOrderLabel(0, playing = true))
        assertEquals("点歌", songOrderLabel(0, playing = false))
        assertEquals("已点 ✓", songOrderLabel(1, playing = true))
        assertEquals("已点 ×2", songOrderLabel(2, playing = true))
    }

    @Test
    fun `队列状态能查询单首歌的已点次数与是否在唱`() {
        val status = QueueUiStatus(counts = mapOf("a" to 2), nowPlayingId = "a")
        assertEquals(2, status.countFor("a"))
        assertEquals(0, status.countFor("b"))
        assertEquals(true, status.isPlaying("a"))
        assertEquals(false, status.isPlaying("b"))
    }
}
