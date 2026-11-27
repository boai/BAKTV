package com.boai.baktv.data.queue

/** 纯函数队列操作，便于单测；不负责持久化。 */
object QueueOps {

    fun add(
        entries: List<QueueEntry>,
        songId: String,
        now: Long,
        id: String = java.util.UUID.randomUUID().toString(),
    ): List<QueueEntry> = entries + QueueEntry(id = id, songId = songId, addedAt = now)

    fun remove(entries: List<QueueEntry>, entryId: String): List<QueueEntry> =
        entries.filterNot { it.id == entryId }

    /** 把指定项移到队首。 */
    fun top(entries: List<QueueEntry>, entryId: String): List<QueueEntry> {
        val item = entries.find { it.id == entryId } ?: return entries
        return listOf(item) + entries.filterNot { it.id == entryId }
    }

    fun moveUp(entries: List<QueueEntry>, entryId: String): List<QueueEntry> = move(entries, entryId, -1)

    fun moveDown(entries: List<QueueEntry>, entryId: String): List<QueueEntry> = move(entries, entryId, 1)

    fun clear(): List<QueueEntry> = emptyList()

    private fun move(entries: List<QueueEntry>, entryId: String, delta: Int): List<QueueEntry> {
        val index = entries.indexOfFirst { it.id == entryId }
        val target = index + delta
        if (index < 0 || target !in entries.indices) return entries
        val mutable = entries.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        return mutable
    }
}
