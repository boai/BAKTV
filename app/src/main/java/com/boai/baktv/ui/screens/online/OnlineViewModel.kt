package com.boai.baktv.ui.screens.online

import com.boai.baktv.data.model.Song
import com.boai.baktv.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

data class OnlineUiState(
    val activeQuery: String = "",
    val results: List<Song> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val keyword: String? = null,
)

/** 电视「在线点歌」页的热门入口；打开页面默认加载第一个，立刻能看到联网 KTV 曲目。 */
object OnlineBrowse {
    const val DEFAULT_QUERY = "国语经典"
    val HOT_QUERIES: List<String> = listOf(
        "国语经典", "粤语经典", "周杰伦", "陈奕迅", "邓丽君",
        "Beyond", "儿歌", "刘若英", "王菲", "林俊杰",
    )
}

class OnlineViewModel(private val container: AppContainer) {

    private val _state = MutableStateFlow(OnlineUiState())
    val state: StateFlow<OnlineUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun loadDefault() {
        if (_state.value.activeQuery.isNotEmpty()) return
        search(OnlineBrowse.DEFAULT_QUERY)
    }

    fun search(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        job?.cancel()
        _state.value = OnlineUiState(activeQuery = trimmed, loading = true)
        job = container.scope.launch {
            try {
                val result = container.onlineSearch.search(trimmed)
                coroutineContext.ensureActive()
                result.onSuccess { outcome ->
                    _state.value = OnlineUiState(
                        activeQuery = trimmed,
                        results = outcome.songs,
                        keyword = outcome.keyword,
                    )
                }.onFailure { error ->
                    _state.value = OnlineUiState(
                        activeQuery = trimmed,
                        error = "在线搜索失败：${error.message ?: "网络错误"}",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}
