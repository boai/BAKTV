package com.boai.baktv.ui.screens.browse

import com.boai.baktv.data.browse.ArtistGroup
import com.boai.baktv.data.browse.artistGroups
import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrowseUiState(
    val songs: List<Song> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
)

/** 歌手/语种/分类/收藏页共用：曲库 + 歌手分组 + 收藏。 */
class BrowseViewModel(private val container: AppContainer) {

    private val base = container.catalog.songs.map { songs ->
        BrowseUiState(songs = songs, artists = artistGroups(songs))
    }

    val state: StateFlow<BrowseUiState> = combine(
        base,
        container.favorites.ids,
    ) { state, favorites ->
        state.copy(favoriteIds = favorites)
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowseUiState(),
    )

    fun toggleFavorite(songId: String) {
        container.scope.launch { container.favorites.toggle(songId) }
    }
}
