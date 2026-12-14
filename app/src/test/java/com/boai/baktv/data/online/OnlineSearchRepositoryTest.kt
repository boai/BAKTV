package com.boai.baktv.data.online

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OnlineSearchRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private fun song(n: Int) = Song(
        id = "bili:BV$n",
        title = "歌曲$n",
        artist = "歌手",
        source = SongSource.ONLINE,
        kind = MediaKind.VIDEO,
    )

    private class FakeSource : OnlineMusicSource {
        var searchResult: Result<OnlineSearchResult> =
            Result.success(OnlineSearchResult("关键词", emptyList()))
        var resolveResult: (Song) -> Result<Song> = { Result.success(it) }
        var searchCalls = 0

        override suspend fun search(query: String): Result<OnlineSearchResult> {
            searchCalls += 1
            return searchResult
        }

        override suspend fun resolve(song: Song): Result<Song> = resolveResult(song)
    }

    private fun tempFile(): File = File.createTempFile("baktv-online", ".json").apply { delete() }

    @Test
    fun `搜索成功后登记新歌并去重且能持久化重载`() = runTest {
        val file = tempFile()
        val source = FakeSource()
        val repo = OnlineSearchRepository(source, json, file, Dispatchers.Unconfined)

        source.searchResult = Result.success(OnlineSearchResult("晴天 KTV", listOf(song(1), song(2))))
        assertTrue(repo.search("晴天").isSuccess)
        source.searchResult = Result.success(OnlineSearchResult("晴天 KTV", listOf(song(2), song(3))))
        assertTrue(repo.search("晴天").isSuccess)

        assertEquals(listOf("bili:BV1", "bili:BV2", "bili:BV3"), repo.songs.value.map { it.id })
        assertTrue(file.exists())

        val reloaded = OnlineSearchRepository(FakeSource(), json, file, Dispatchers.Unconfined)
        reloaded.load()
        assertEquals(listOf("bili:BV1", "bili:BV2", "bili:BV3"), reloaded.songs.value.map { it.id })
        assertEquals("歌曲1", reloaded.songs.value.first().title)
    }

    @Test
    fun `超过最大缓存数量时保留最新发现的歌曲`() = runTest {
        val file = tempFile()
        val source = FakeSource()
        val repo = OnlineSearchRepository(source, json, file, Dispatchers.Unconfined, maxStored = 2)

        source.searchResult = Result.success(OnlineSearchResult("k", listOf(song(1), song(2), song(3))))
        repo.search("k")

        assertEquals(listOf("bili:BV2", "bili:BV3"), repo.songs.value.map { it.id })
    }

    @Test
    fun `搜索失败不清空已发现歌曲`() = runTest {
        val file = tempFile()
        val source = FakeSource()
        val repo = OnlineSearchRepository(source, json, file, Dispatchers.Unconfined)
        source.searchResult = Result.success(OnlineSearchResult("k", listOf(song(1))))
        repo.search("k")

        source.searchResult = Result.failure(IllegalStateException("offline"))
        assertTrue(repo.search("k").isFailure)

        assertEquals(listOf("bili:BV1"), repo.songs.value.map { it.id })
    }

    @Test
    fun `空结果或损坏缓存文件按空处理`() = runTest {
        val file = tempFile()
        file.writeText("not json")
        val repo = OnlineSearchRepository(FakeSource(), json, file, Dispatchers.Unconfined)
        repo.load()
        assertTrue(repo.songs.value.isEmpty())
        assertNull(repo.songs.value.firstOrNull())
    }

    @Test
    fun `resolve 透传源解析结果`() = runTest {
        val file = tempFile()
        val source = FakeSource()
        source.resolveResult = { s -> Result.success(s.copy(mediaUrl = "https://cdn/${s.id}.mp4")) }
        val repo = OnlineSearchRepository(source, json, file, Dispatchers.Unconfined)

        val resolved = repo.resolve(song(1)).getOrThrow()

        assertEquals("https://cdn/bili:BV1.mp4", resolved.mediaUrl)
    }
}
