package com.boai.baktv.data.online

import com.boai.baktv.data.model.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 在线搜索仓库：调用在线源搜索，并把发现过的在线视频登记到本地缓存。
 * 登记后曲库可按 id 找到在线歌曲，队列持久化重启后也能恢复；最新发现的最多保留 [maxStored] 首。
 */
class OnlineSearchRepository(
    private val source: OnlineMusicSource,
    private val json: Json,
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val maxStored: Int = 300,
) {
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val mutex = Mutex()

    suspend fun load() = withContext(io) {
        mutex.withLock {
            _songs.value = readFile().takeLast(maxStored)
        }
    }

    suspend fun search(query: String): Result<OnlineSearchResult> {
        val result = source.search(query)
        result.onSuccess { outcome ->
            if (outcome.songs.isNotEmpty()) register(outcome.songs)
        }
        return result
    }

    suspend fun resolve(song: Song): Result<Song> = source.resolve(song)

    private suspend fun register(found: List<Song>) = withContext(io) {
        mutex.withLock {
            val current = _songs.value
            val known = current.mapTo(HashSet()) { it.id }
            val fresh = found.filter { it.id !in known }.distinctBy { it.id }
            if (fresh.isEmpty()) return@withLock
            val updated = (current + fresh).takeLast(maxStored)
            _songs.value = updated
            writeFile(updated)
        }
    }

    private fun readFile(): List<Song> = runCatching {
        if (!file.exists()) return emptyList()
        json.decodeFromString<List<Song>>(file.readText())
    }.getOrDefault(emptyList())

    private fun writeFile(songs: List<Song>) {
        runCatching {
            file.absoluteFile.parentFile?.mkdirs()
            val temp = File(file.absoluteFile.parentFile, "${file.name}.tmp")
            temp.writeText(json.encodeToString(songs))
            if (!temp.renameTo(file)) {
                file.writeText(temp.readText())
                temp.delete()
            }
        }
    }
}
