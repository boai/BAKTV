package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog
import com.boai.baktv.data.model.CatalogMerger
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.settings.CatalogSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 目录状态，供设置页/首页展示。 */
data class CatalogStatus(
    val version: Int = 0,
    val updatedAt: String? = null,
    val count: Int = 0,
    val lastCheckAt: Long = 0L,
    val isUpdating: Boolean = false,
    val error: String? = null,
)

/** 播放控制器只需要按 id 查歌。 */
interface SongLookup {
    fun findById(id: String): Song?
}

/**
 * 曲库仓库：合并本地/内置/在线三层；在线目录优先读缓存，首次启动用 assets 种子。
 * 拉取失败保留缓存并暴露错误；自动检查关闭时不请求网络。
 */
class CatalogRepository(
    private val builtin: List<Song>,
    private val localSongs: StateFlow<List<Song>>,
    private val nasSongs: StateFlow<List<Song>> = MutableStateFlow(emptyList()),
    private val discoveredOnline: StateFlow<List<Song>> = MutableStateFlow(emptyList()),
    private val remote: CatalogRemote,
    private val cache: CatalogCache,
    private val settings: CatalogSettings,
    private val seed: Catalog?,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SongLookup {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _status = MutableStateFlow(CatalogStatus())
    val status: StateFlow<CatalogStatus> = _status.asStateFlow()

    private var online: Catalog = Catalog()
    private var lastCheckAt: Long = 0L
    private var observing = false
    private val mutex = Mutex()

    suspend fun load() = withContext(io) {
        mutex.withLock {
            online = cache.read() ?: seed ?: Catalog()
            lastCheckAt = settings.lastCatalogCheckAt.first()
            recompute()
            _status.update { it.copy(lastCheckAt = lastCheckAt) }
            startObserving()
        }
        Unit
    }

    private fun startObserving() {
        if (observing) return
        observing = true
        scope.launch {
            localSongs.collect { recompute() }
        }
        scope.launch {
            nasSongs.collect { recompute() }
        }
        scope.launch {
            discoveredOnline.collect { recompute() }
        }
    }

    private fun recompute() {
        val merged = CatalogMerger.merge(
            listOf(localSongs.value, nasSongs.value, builtin, online.songs, discoveredOnline.value),
        )
        _songs.value = merged
        _status.update {
            it.copy(
                version = online.version,
                updatedAt = online.updatedAt,
                count = merged.size,
                lastCheckAt = lastCheckAt,
            )
        }
    }

    suspend fun refresh(force: Boolean = false): Result<Unit> = withContext(io) {
        if (!force && !settings.autoCheck.first()) {
            return@withContext Result.success(Unit)
        }
        mutex.withLock {
            _status.update { it.copy(isUpdating = true, error = null) }
            val override = settings.catalogUrlOverride.first()?.takeIf { it.isNotBlank() }
            val urls = override?.let { listOf(it) } ?: CatalogConfig.DEFAULT_URLS

            val result = runCatching { remote.fetchBest(urls) }
            result.onSuccess { fetched ->
                if (fetched.version > online.version) {
                    online = fetched
                    cache.write(fetched)
                }
                lastCheckAt = System.currentTimeMillis()
                settings.setLastCatalogCheckAt(lastCheckAt)
                recompute()
                _status.update { it.copy(isUpdating = false, error = null, lastCheckAt = lastCheckAt) }
            }.onFailure { error ->
                _status.update {
                    it.copy(
                        isUpdating = false,
                        error = "无法获取在线曲库：${error.message ?: "网络错误"}",
                    )
                }
            }
            result.map { }
        }
    }

    suspend fun refreshIfStale() {
        if (!settings.autoCheck.first()) return
        val last = settings.lastCatalogCheckAt.first()
        val fresh = System.currentTimeMillis() - last < CatalogConfig.CHECK_INTERVAL_MS && online.version > 0
        if (!fresh) refresh(force = false)
    }

    override fun findById(id: String): Song? =
        _songs.value.firstOrNull { it.id == id }
            ?: discoveredOnline.value.firstOrNull { it.id == id }
}
