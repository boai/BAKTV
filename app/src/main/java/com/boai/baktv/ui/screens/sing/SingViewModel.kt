package com.boai.baktv.ui.screens.sing

import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.di.AppContainer
import com.boai.baktv.playback.PlayerUiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** 演唱页状态委托给全局 PlayerController。 */
class SingViewModel(private val container: AppContainer) {
    val state: StateFlow<PlayerUiState> = container.player.uiState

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
