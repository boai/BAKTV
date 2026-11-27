package com.boai.baktv.ui.screens.sing

import androidx.media3.exoplayer.ExoPlayer
import com.boai.baktv.di.AppContainer
import com.boai.baktv.playback.PlayerUiState
import kotlinx.coroutines.flow.StateFlow

/** 演唱页状态委托给全局 PlayerController。 */
class SingViewModel(private val container: AppContainer) {
    val state: StateFlow<PlayerUiState> = container.player.uiState

    fun togglePlayPause() = container.player.togglePlayPause()
    fun restart() = container.player.restart()
    fun toggleMelody() = container.player.toggleMelody()
    fun next() = container.player.next()
    fun cancelAutoNext() = container.player.cancelAutoNext()
    fun exoPlayer(): ExoPlayer? = container.player.exoPlayer()
}
