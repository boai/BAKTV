package com.boai.baktv.data.queue

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueOpsTest {

    private fun entry(id: String) = QueueEntry(id = id, songId = "song-$id", addedAt = 0L)

    @Test
    fun `置顶与上下移动`() {
        val list = listOf(entry("a"), entry("b"), entry("c"))
        assertEquals(listOf("b", "a", "c"), QueueOps.top(list, "b").map { it.id })
        assertEquals(listOf("a", "c", "b"), QueueOps.moveDown(list, "b").map { it.id })
        assertEquals(listOf("b", "a", "c"), QueueOps.moveUp(list, "b").map { it.id })
        assertEquals(listOf("a", "c"), QueueOps.remove(list, "b").map { it.id })
    }

    @Test
    fun `边界移动保持原样`() {
        val list = listOf(entry("a"), entry("b"))
        assertEquals(list, QueueOps.moveUp(list, "a"))
        assertEquals(list, QueueOps.moveDown(list, "b"))
        assertEquals(list, QueueOps.top(list, "missing"))
    }

    @Test
    fun `添加允许重复曲目且可清空`() {
        val added = QueueOps.add(QueueOps.add(emptyList(), "s1", now = 1L), "s1", now = 2L)
        assertEquals(listOf("s1", "s1"), added.map { it.songId })
        assertEquals(emptyList<QueueEntry>(), QueueOps.clear())
    }
}
