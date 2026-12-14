package com.boai.baktv.data.ktv

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.playback.PlaybackStatus
import com.boai.baktv.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * KTV 点歌语义：
 * - 点歌 = 加入已点；若当前空闲/已结束，立即从队首开始播；
 * - 演唱中再点歌只排队，不打断；
 * - 点歌不会跳走页面，底部播放条和右侧已点面板给反馈。
 */
class KtvController(
    private val queue: QueueStore,
    private val player: PlayerController,
    private val scope: CoroutineScope,
) {

    fun enqueue(song: Song) {
        scope.launch {
            queue.add(song.id)
            val state = player.uiState.value
            val idle = state.song == null ||
                state.status == PlaybackStatus.ENDED ||
                state.status == PlaybackStatus.ERROR ||
                state.status == PlaybackStatus.IDLE
            if (idle) player.startQueue()
        }
    }

    fun playNow(song: Song) {
        scope.launch { player.playSong(song) }
    }

    fun playFromQueue(entryId: String, song: Song) {
        scope.launch {
            queue.remove(entryId)
            player.playSong(song)
        }
    }

    fun top(entryId: String) = scope.launch { queue.top(entryId) }
    fun moveUp(entryId: String) = scope.launch { queue.moveUp(entryId) }
    fun moveDown(entryId: String) = scope.launch { queue.moveDown(entryId) }
    fun remove(entryId: String) = scope.launch { queue.remove(entryId) }
    fun clear() = scope.launch { queue.clear() }
}
