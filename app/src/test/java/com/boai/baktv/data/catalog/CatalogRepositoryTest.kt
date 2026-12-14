package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.settings.CatalogSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val online = Song(id = "o1", title = "在线歌", artist = "A", source = SongSource.ONLINE)
    private val builtin = Song(id = "b1", title = "内置", artist = "B", source = SongSource.BUILTIN)
    private val local = Song(
        id = "l1",
        title = "本地",
        artist = "L",
        source = SongSource.LOCAL,
        localPath = "/tmp/l1.mp3",
    )

    private class FakeSettings(
        val auto: MutableStateFlow<Boolean> = MutableStateFlow(true),
        val last: MutableStateFlow<Long> = MutableStateFlow(0L),
        val overrideUrl: MutableStateFlow<String?> = MutableStateFlow(null),
    ) : CatalogSettings {
        override val autoCheck: Flow<Boolean> = auto
        override val lastCatalogCheckAt: Flow<Long> = last
        override val catalogUrlOverride: Flow<String?> = overrideUrl
        override suspend fun setLastCatalogCheckAt(v: Long) {
            last.value = v
        }
    }

    private suspend fun cacheWith(catalog: Catalog?): CatalogCache {
        val file = File.createTempFile("baktv-catalog", ".json").apply { delete() }
        val cache = CatalogCache(file, json, Dispatchers.Unconfined)
        if (catalog != null) cache.write(catalog)
        return cache
    }

    private fun repository(
        cache: CatalogCache,
        remote: CatalogRemote,
        settings: FakeSettings = FakeSettings(),
        localSongs: MutableStateFlow<List<Song>> = MutableStateFlow(emptyList()),
        discoveredOnline: MutableStateFlow<List<Song>> = MutableStateFlow(emptyList()),
        scope: CoroutineScope,
    ) = CatalogRepository(
        builtin = listOf(builtin),
        localSongs = localSongs,
        discoveredOnline = discoveredOnline,
        remote = remote,
        cache = cache,
        settings = settings,
        seed = null,
        scope = scope,
        io = Dispatchers.Unconfined,
    )

    @Test
    fun `远端失败保留缓存且状态记录错误`() = runTest {
        val cache = cacheWith(Catalog(version = 2, songs = listOf(online)))
        val repo = repository(
            cache = cache,
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog = error("offline")
            },
            scope = backgroundScope,
        )
        repo.load()
        assertTrue(repo.songs.value.any { it.id == "o1" })

        val result = repo.refresh(force = true)

        assertTrue(result.isFailure)
        assertEquals(2, repo.status.value.version)
        assertTrue(repo.songs.value.any { it.id == "o1" })
        assertNotNull(repo.status.value.error)
        assertFalse(repo.status.value.isUpdating)
    }

    @Test
    fun `高版本远端替换缓存并写回`() = runTest {
        val cache = cacheWith(Catalog(version = 2, songs = listOf(online)))
        val repo = repository(
            cache = cache,
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog = Catalog(
                    version = 3,
                    songs = listOf(online.copy(id = "o2")),
                    updatedAt = "2026-11-28T00:00:00Z",
                )
            },
            scope = backgroundScope,
        )
        repo.load()
        assertTrue(repo.refresh(force = true).isSuccess)

        assertEquals(3, repo.status.value.version)
        assertTrue(repo.songs.value.any { it.id == "o2" })
        assertFalse(repo.songs.value.any { it.id == "o1" })
        assertTrue(cache.read()?.songs?.any { it.id == "o2" } == true)
    }

    @Test
    fun `低版本远端不覆盖缓存`() = runTest {
        val cache = cacheWith(Catalog(version = 2, songs = listOf(online)))
        val repo = repository(
            cache = cache,
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog = Catalog(version = 1, songs = emptyList())
            },
            scope = backgroundScope,
        )
        repo.load()
        assertTrue(repo.refresh(force = true).isSuccess)

        assertEquals(2, repo.status.value.version)
        assertTrue(repo.songs.value.any { it.id == "o1" })
    }

    @Test
    fun `本地曲库变化会自动合并`() = runTest {
        val localFlow = MutableStateFlow<List<Song>>(emptyList())
        val repo = repository(
            cache = cacheWith(null),
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog = Catalog()
            },
            localSongs = localFlow,
            scope = backgroundScope,
        )
        repo.load()
        localFlow.value = listOf(local)
        runCurrent()

        assertTrue(repo.songs.value.any { it.id == "l1" })
        assertTrue(repo.songs.value.any { it.id == "b1" })
    }

    @Test
    fun `在线搜索发现的歌曲自动合并进曲库并可按 id 查找`() = runTest {
        val discovered = MutableStateFlow<List<Song>>(emptyList())
        val repo = repository(
            cache = cacheWith(null),
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog = Catalog()
            },
            discoveredOnline = discovered,
            scope = backgroundScope,
        )
        repo.load()

        val bili = Song(
            id = "bili:BV1zZ4y1P78r",
            title = "晴天 KTV",
            artist = "周杰伦",
            source = SongSource.ONLINE,
        )
        discovered.value = listOf(bili)
        assertEquals("晴天 KTV", repo.findById(bili.id)?.title)
        runCurrent()

        assertTrue(repo.songs.value.any { it.id == bili.id })
        assertEquals(2, repo.status.value.count)
    }

    @Test
    fun `自动检查关闭时 refreshIfStale 不请求远端`() = runTest {
        var calls = 0
        val settings = FakeSettings(auto = MutableStateFlow(false))
        val repo = repository(
            cache = cacheWith(null),
            remote = object : CatalogRemote {
                override suspend fun fetchBest(urls: List<String>): Catalog {
                    calls++
                    return Catalog()
                }
            },
            settings = settings,
            scope = backgroundScope,
        )
        repo.load()
        repo.refreshIfStale()
        assertEquals(0, calls)
    }
}
