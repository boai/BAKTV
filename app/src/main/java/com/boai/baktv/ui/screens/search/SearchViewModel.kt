package com.boai.baktv.ui.screens.search

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.online.OnlineQuery
import com.boai.baktv.data.search.IndexedSong
import com.boai.baktv.data.search.SongIndex
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<Song> = emptyList(),
    val filter: SongSource? = null,
    val onlineLoading: Boolean = false,
    val onlineError: String? = null,
    val onlineKeyword: String? = null,
    val onlineCount: Int = 0,
)

private data class OnlineUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val keyword: String? = null,
    val songs: List<Song> = emptyList(),
)

/** 合并本地结果与在线搜索结果：按 id 去重，本地在前，再按来源筛选。 */
internal fun mergeSearchResults(
    local: List<Song>,
    online: List<Song>,
    filter: SongSource?,
): List<Song> {
    val merged = (local + online).distinctBy { it.id }
    return if (filter == null) merged else merged.filter { it.source == filter }
}

class SearchViewModel(private val container: AppContainer) {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow<SongSource?>(null)
    private val online = MutableStateFlow(OnlineUiState())
    private val indexer = SongIndex()

    private var cachedSongs: List<Song>? = null
    private var cachedIndex: List<IndexedSong> = emptyList()

    init {
        container.scope.launch {
            query.collectLatest { raw ->
                delay(ONLINE_DEBOUNCE_MS)
                searchOnline(raw)
            }
        }
    }

    private suspend fun searchOnline(raw: String) {
        val trimmed = raw.trim()
        if (!OnlineQuery.shouldSearchOnline(trimmed)) {
            online.value = OnlineUiState()
            return
        }
        online.value = OnlineUiState(loading = true)
        container.onlineSearch.search(trimmed)
            .onSuccess { outcome ->
                online.value = OnlineUiState(keyword = outcome.keyword, songs = outcome.songs)
            }
            .onFailure { error ->
                online.value = OnlineUiState(error = "在线搜索失败：${error.message ?: "网络错误"}")
            }
    }

    val state: StateFlow<SearchUiState> = combine(
        container.catalog.songs,
        query,
        filter,
        online,
    ) { songs, rawQuery, sourceFilter, onlineState ->
        if (cachedSongs !== songs) {
            cachedSongs = songs
            cachedIndex = indexer.index(songs)
        }
        val results = if (rawQuery.isBlank()) {
            if (sourceFilter == null) songs else songs.filter { it.source == sourceFilter }
        } else {
            val local = indexer.search(cachedIndex, rawQuery)
            mergeSearchResults(local, onlineState.songs, sourceFilter)
        }
        SearchUiState(
            query = rawQuery,
            results = results,
            filter = sourceFilter,
            onlineLoading = onlineState.loading,
            onlineError = onlineState.error,
            onlineKeyword = onlineState.keyword,
            onlineCount = onlineState.songs.size,
        )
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

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFilter(source: SongSource?) {
        filter.value = source
    }

    companion object {
        const val ONLINE_DEBOUNCE_MS = 400L
    }
}
