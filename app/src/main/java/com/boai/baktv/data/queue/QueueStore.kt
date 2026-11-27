package com.boai.baktv.data.queue

import kotlinx.coroutines.flow.StateFlow

/** 已点队列的抽象，播放控制器依赖它，便于用内存实现做单测。 */
interface QueueStore {
    val entries: StateFlow<List<QueueEntry>>
    suspend fun load()
    suspend fun add(songId: String)
    suspend fun popNext(): QueueEntry?
    suspend fun remove(entryId: String)
    suspend fun top(entryId: String)
    suspend fun moveUp(entryId: String)
    suspend fun moveDown(entryId: String)
    suspend fun clear()
}
