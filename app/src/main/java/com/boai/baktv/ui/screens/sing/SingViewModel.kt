package com.boai.baktv.ui.screens.sing

import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import com.boai.baktv.playback.PlayerUiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SingQueueItem(val entryId: String, val song: Song)

/** 演唱页状态委托给全局 PlayerController。 */
class SingViewModel(private val container: AppContainer) {
    val state: StateFlow<PlayerUiState> = container.player.uiState

    /** 已点队列（含歌曲信息），供演唱页右侧面板切歌。 */
    val queue: StateFlow<List<SingQueueItem>> = combine(
        container.queue.entries,
        container.catalog.songs,
    ) { entries, songs ->
        val byId = songs.associateBy { it.id }
        entries.mapNotNull { entry ->
            byId[entry.songId]?.let { SingQueueItem(entry.id, it) }
        }
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun playQueueItem(item: SingQueueItem) {
        container.scope.launch { container.queue.remove(item.entryId) }
        container.player.playSong(item.song)
    }

    /** 已点队列下一首的标题，用于“下一首将在 N 秒后播放”提示。 */
    val nextSongTitle: StateFlow<String?> = combine(
        container.queue.entries,
        container.catalog.songs,
    ) { entries, songs ->
        val nextId = entries.firstOrNull()?.songId
        songs.firstOrNull { it.id == nextId }?.title
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun togglePlayPause() = container.player.togglePlayPause()
    fun restart() = container.player.restart()
    fun toggleMelody() = container.player.toggleMelody()
    fun next() = container.player.next()
    fun cancelAutoNext() = container.player.cancelAutoNext()
    fun exoPlayer(): ExoPlayer? = container.player.exoPlayer()
}
