package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.browse.ArtistGroup
import com.boai.baktv.data.browse.CategoryKey
import com.boai.baktv.data.browse.artistGroups
import com.boai.baktv.data.browse.songsForCategory
import com.boai.baktv.data.catalog.CatalogStatus
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 首页聚合状态：分类计数、最新加入、歌手、收藏、继续欢唱与目录状态。 */
data class HomeUiState(
    val builtin: List<Song> = emptyList(),
    val online: List<Song> = emptyList(),
    val local: List<Song> = emptyList(),
    val allSongs: List<Song> = emptyList(),
    val newest: List<Song> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
    val continueSong: Song? = null,
    val continuePositionMs: Long = 0L,
    val queueCount: Int = 0,
    val catalogStatus: CatalogStatus = CatalogStatus(),
)

class HomeViewModel(private val container: AppContainer) {

    private val base = combine(
        container.catalog.songs,
        container.queue.entries,
        container.catalog.status,
        container.settings.continueSongId,
        container.settings.continuePositionMs,
    ) { songs, queue, status, continueId, continuePosition ->
        HomeUiState(
            builtin = songs.filter { it.source == SongSource.BUILTIN },
            online = songs.filter { it.source == SongSource.ONLINE },
            local = songs.filter { it.source == SongSource.LOCAL },
            allSongs = songs,
            newest = songsForCategory(songs, CategoryKey.Newest).take(20),
            artists = artistGroups(songs),
            continueSong = songs.firstOrNull { it.id == continueId },
            continuePositionMs = continuePosition,
            queueCount = queue.size,
            catalogStatus = status,
        )
    }

    val state: StateFlow<HomeUiState> = combine(
        base,
        container.favorites.ids,
    ) { state, favorites ->
        state.copy(favoriteIds = favorites)
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun toggleFavorite(songId: String) {
        container.scope.launch { container.favorites.toggle(songId) }
    }
}

/** 「最新加入」：在线曲目 + 带 addedAt 的内置曲目，按日期倒序取前 limit 首。 */
internal fun newestSongs(
    builtin: List<Song>,
    online: List<Song>,
    limit: Int = 20,
): List<Song> = (online + builtin.filter { !it.addedAt.isNullOrBlank() })
    .sortedByDescending { it.addedAt ?: "" }
    .take(limit)
