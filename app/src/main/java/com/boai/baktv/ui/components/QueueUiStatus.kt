package com.boai.baktv.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.boai.baktv.data.queue.QueueEntry

/** 当前已点/正在播放状态，供歌单按钮显示「已点 ✓」「已点 ×2」等反馈。 */
data class QueueUiStatus(
    val counts: Map<String, Int> = emptyMap(),
    val nowPlayingId: String? = null,
) {
    fun countFor(songId: String): Int = counts[songId] ?: 0
    fun isQueued(songId: String): Boolean = countFor(songId) > 0
    fun isPlaying(songId: String): Boolean = nowPlayingId == songId
}

val LocalQueueStatus = compositionLocalOf { QueueUiStatus() }

fun queueCounts(entries: List<QueueEntry>): Map<String, Int> = buildMap {
    entries.forEach { entry ->
        put(entry.songId, (get(entry.songId) ?: 0) + 1)
    }
}

fun queueButtonLabel(count: Int): String = when (count) {
    0 -> "点歌"
    1 -> "已点 ✓"
    else -> "已点 ×$count"
}

/** 点歌按钮文案：优先显示已点次数，其次正在唱，最后才是「点歌」。 */
fun songOrderLabel(queuedCount: Int, playing: Boolean): String = when {
    queuedCount > 0 -> queueButtonLabel(queuedCount)
    playing -> "正在唱"
    else -> "点歌"
}
