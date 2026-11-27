package com.boai.baktv.data.queue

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
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 已点队列持久化：JSON 文件 + Mutex 串行化 + 临时文件原子替换。
 * 文件损坏时按空队列处理，不让应用崩溃。
 */
class QueueRepository(
    private val file: File,
    private val json: Json,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : QueueStore {

    private val _entries = MutableStateFlow<List<QueueEntry>>(emptyList())
    override val entries: StateFlow<List<QueueEntry>> = _entries.asStateFlow()
    private val mutex = Mutex()

    override suspend fun load() = withContext(io) {
        mutex.withLock {
            _entries.value = runCatching {
                if (file.exists()) {
                    json.decodeFromString<List<QueueEntry>>(file.readText()).distinctBy { it.id }
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
        }
    }

    override suspend fun add(songId: String) = update {
        QueueOps.add(it, songId, System.currentTimeMillis())
    }

    override suspend fun popNext(): QueueEntry? = withContext(io) {
        mutex.withLock {
            val first = _entries.value.firstOrNull() ?: return@withLock null
            _entries.value = _entries.value.drop(1)
            persist()
            first
        }
    }

    override suspend fun remove(entryId: String) = update { QueueOps.remove(it, entryId) }

    override suspend fun top(entryId: String) = update { QueueOps.top(it, entryId) }

    override suspend fun moveUp(entryId: String) = update { QueueOps.moveUp(it, entryId) }

    override suspend fun moveDown(entryId: String) = update { QueueOps.moveDown(it, entryId) }

    override suspend fun clear() = update { QueueOps.clear() }

    private suspend fun update(transform: (List<QueueEntry>) -> List<QueueEntry>) = withContext(io) {
        mutex.withLock {
            _entries.value = transform(_entries.value)
            persist()
        }
    }

    private fun persist() {
        runCatching {
            val parent = file.absoluteFile.parentFile ?: return@runCatching
            parent.mkdirs()
            val temp = File(parent, "${file.name}.tmp")
            temp.writeText(json.encodeToString(_entries.value))
            runCatching {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }.recoverCatching {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        }
    }
}
