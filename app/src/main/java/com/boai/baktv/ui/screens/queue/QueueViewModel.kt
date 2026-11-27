package com.boai.baktv.ui.screens.queue

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.queue.QueueEntry
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QueueItem(val entry: QueueEntry, val song: Song)

data class QueueUiState(
    val items: List<QueueItem> = emptyList(),
    val totalDurationSec: Int = 0,
)

class QueueViewModel(private val container: AppContainer) {

    private val scope = container.scope

    val state: StateFlow<QueueUiState> = combine(
        container.queue.entries,
        container.catalog.songs,
    ) { entries, songs ->
        val byId = songs.associateBy { it.id }
        val items = entries.mapNotNull { entry ->
            byId[entry.songId]?.let { QueueItem(entry, it) }
        }
        QueueUiState(
            items = items,
            totalDurationSec = items.sumOf { it.song.durationSec ?: 0 },
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QueueUiState(),
    )

    fun top(entryId: String) = scope.launch { container.queue.top(entryId) }
    fun moveUp(entryId: String) = scope.launch { container.queue.moveUp(entryId) }
    fun moveDown(entryId: String) = scope.launch { container.queue.moveDown(entryId) }
    fun remove(entryId: String) = scope.launch { container.queue.remove(entryId) }
    fun clear() = scope.launch { container.queue.clear() }
}
