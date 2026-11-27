package com.boai.baktv.data.model

/**
 * 按优先级顺序合并多个来源，同 id 只保留先出现的一条。
 * 调用方按 local, builtin, online 的顺序传入，实现“本地覆盖内置、内置覆盖在线”。
 */
object CatalogMerger {
    fun merge(priorityOrder: List<List<Song>>): List<Song> {
        val seen = LinkedHashMap<String, Song>()
        priorityOrder.forEach { group ->
            group.forEach { song -> seen.putIfAbsent(song.id, song) }
        }
        return seen.values.toList()
    }
}
