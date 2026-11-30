package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.catalog.CatalogStatus
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** 首页聚合状态：三层曲库、最新加入、继续欢唱与目录状态。 */
data class HomeUiState(
    val builtin: List<Song> = emptyList(),
    val online: List<Song> = emptyList(),
    val local: List<Song> = emptyList(),
    val newest: List<Song> = emptyList(),
    val continueSong: Song? = null,
    val continuePositionMs: Long = 0L,
    val queueCount: Int = 0,
    val catalogStatus: CatalogStatus = CatalogStatus(),
)

class HomeViewModel(private val container: AppContainer) {

    val state: StateFlow<HomeUiState> = combine(
        container.catalog.songs,
        container.queue.entries,
        container.catalog.status,
        container.settings.continueSongId,
        container.settings.continuePositionMs,
    ) { songs, queue, status, continueId, continuePosition ->
        val builtin = songs.filter { it.source == SongSource.BUILTIN }
        val online = songs
            .filter { it.source == SongSource.ONLINE }
            .sortedByDescending { it.addedAt ?: "" }
        HomeUiState(
            builtin = builtin,
            online = online,
            local = songs.filter { it.source == SongSource.LOCAL },
            newest = newestSongs(builtin, online),
            continueSong = songs.firstOrNull { it.id == continueId },
            continuePositionMs = continuePosition,
            queueCount = queue.size,
            catalogStatus = status,
        )
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )
}

/** 「最新加入」：在线曲目 + 带 addedAt 的内置曲目，按日期倒序取前 limit 首。 */
internal fun newestSongs(
    builtin: List<Song>,
    online: List<Song>,
    limit: Int = 20,
): List<Song> = (online + builtin.filter { !it.addedAt.isNullOrBlank() })
    .sortedByDescending { it.addedAt ?: "" }
    .take(limit)
