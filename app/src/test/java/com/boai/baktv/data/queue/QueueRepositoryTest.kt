package com.boai.baktv.data.queue

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class QueueRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private fun newFile(): File = File.createTempFile("baktv-queue", ".json").apply { delete() }

    @Test
    fun `写入后可重载且 popNext 移除队首`() = runTest {
        val file = newFile()
        val repo = QueueRepository(file, json, Dispatchers.Unconfined)
        repo.load()
        repo.add("s1")
        repo.add("s2")
        assertEquals(listOf("s1", "s2"), repo.entries.value.map { it.songId })

        assertEquals("s1", repo.popNext()?.songId)
        assertEquals(listOf("s2"), repo.entries.value.map { it.songId })

        val reloaded = QueueRepository(file, json, Dispatchers.Unconfined)
        reloaded.load()
        assertEquals(listOf("s2"), reloaded.entries.value.map { it.songId })
    }

    @Test
    fun `置顶移动删除与清空都会持久化`() = runTest {
        val file = newFile()
        val repo = QueueRepository(file, json, Dispatchers.Unconfined)
        repo.load()
        repo.add("a"); repo.add("b"); repo.add("c")
        val b = repo.entries.value[1].id
        repo.top(b)
        assertEquals(listOf("b", "a", "c"), repo.entries.value.map { it.songId })
        repo.moveDown(b)
        assertEquals(listOf("a", "b", "c"), repo.entries.value.map { it.songId })
        repo.remove(b)
        assertEquals(listOf("a", "c"), repo.entries.value.map { it.songId })
        repo.clear()
        assertEquals(emptyList<String>(), repo.entries.value.map { it.songId })

        val reloaded = QueueRepository(file, json, Dispatchers.Unconfined)
        reloaded.load()
        assertEquals(emptyList<String>(), reloaded.entries.value.map { it.songId })
    }

    @Test
    fun `损坏文件按空队列处理`() = runTest {
        val file = newFile()
        file.writeText("not json")
        val repo = QueueRepository(file, json, Dispatchers.Unconfined)
        repo.load()
        assertEquals(emptyList<QueueEntry>(), repo.entries.value)
    }
}
