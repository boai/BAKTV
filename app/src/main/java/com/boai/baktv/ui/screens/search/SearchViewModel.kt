package com.boai.baktv.ui.screens.search

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.search.IndexedSong
import com.boai.baktv.data.search.SongIndex
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val results: List<Song> = emptyList(),
    val filter: SongSource? = null,
)

class SearchViewModel(private val container: AppContainer) {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow<SongSource?>(null)
    private val indexer = SongIndex()

    private var cachedSongs: List<Song>? = null
    private var cachedIndex: List<IndexedSong> = emptyList()

    val state: StateFlow<SearchUiState> = combine(
        container.catalog.songs,
        query,
        filter,
    ) { songs, rawQuery, sourceFilter ->
        if (cachedSongs !== songs) {
            cachedSongs = songs
            cachedIndex = indexer.index(songs)
        }
        var results = if (rawQuery.isBlank()) songs else indexer.search(cachedIndex, rawQuery)
        if (sourceFilter != null) results = results.filter { it.source == sourceFilter }
        SearchUiState(query = rawQuery, results = results, filter = sourceFilter)
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun append(text: String) {
        if (text.isNotEmpty()) query.value += text
    }

    fun backspace() {
        query.value = query.value.dropLast(1)
    }

    fun clear() {
        query.value = ""
    }

    fun setFilter(source: SongSource?) {
        filter.value = source
    }
}
