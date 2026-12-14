package com.boai.baktv.ui.screens.settings

import com.boai.baktv.data.catalog.CatalogStatus
import com.boai.baktv.data.local.UploadServer
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.nas.NasConfig
import com.boai.baktv.data.nas.NasStatus
import com.boai.baktv.data.remote.RemoteServiceState
import com.boai.baktv.di.AppContainer
import com.boai.baktv.util.NetworkUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UploadUiState(
    val running: Boolean = false,
    val url: String? = null,
    val error: String? = null,
)

data class SettingsUiState(
    val catalogStatus: CatalogStatus = CatalogStatus(),
    val localSongs: List<Song> = emptyList(),
    val localBytes: Long = 0L,
    val autoCheck: Boolean = true,
    val defaultMelody: Boolean = true,
    val upload: UploadUiState = UploadUiState(),
    val catalogUrlOverride: String? = null,
    val nasStatus: NasStatus = NasStatus(),
    val nasConfig: NasConfig = NasConfig(),
    val remote: RemoteServiceState = RemoteServiceState(),
) {
    val localCount: Int get() = localSongs.size
}

class SettingsViewModel(private val container: AppContainer) {

    private val upload = MutableStateFlow(UploadUiState())
    private var server: UploadServer? = null

    val state: StateFlow<SettingsUiState> = combine(
        combine(
            container.catalog.status,
            container.localLibrary.songs,
            container.settings.autoCheck,
            container.settings.defaultMelody,
            upload,
        ) { status, localSongs, autoCheck, defaultMelody, uploadState ->
            SettingsUiState(
                catalogStatus = status,
                localSongs = localSongs,
                localBytes = container.localLibrary.totalBytes(),
                autoCheck = autoCheck,
                defaultMelody = defaultMelody,
                upload = uploadState,
            )
        },
        container.settings.catalogUrlOverride,
        container.nas.status,
        container.settings.nasConfig,
        container.remote.state,
    ) { base, overrideUrl, nasStatus, nasConfig, remote ->
        base.copy(
            catalogUrlOverride = overrideUrl,
            nasStatus = nasStatus,
            nasConfig = nasConfig,
            remote = remote,
        )
    }.stateIn(
        scope = container.scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun clearCatalogUrlOverride() {
        container.scope.launch { container.settings.setCatalogUrlOverride(null) }
    }

    fun refreshCatalog() {
        container.scope.launch { container.catalog.refresh(force = true) }
    }

    fun toggleAutoCheck() {
        container.scope.launch {
            val current = container.settings.autoCheck.first()
            container.settings.setAutoCheck(!current)
        }
    }

    fun toggleDefaultMelody() {
        container.scope.launch {
            val current = container.settings.defaultMelody.first()
            container.settings.setDefaultMelody(!current)
        }
    }

    @Synchronized
    fun startUploadServer() {
        if (server != null) return
        val ip = NetworkUtils.lanIp()
        if (ip == null) {
            upload.update { it.copy(error = "未检测到局域网 IP，请先连接 Wi-Fi") }
            return
        }
        runCatching {
            val newServer = container.newUploadServer()
            newServer.start()
            server = newServer
            upload.value = UploadUiState(running = true, url = newServer.url(ip))
        }.onFailure { error ->
            upload.value = UploadUiState(
                error = "上传服务启动失败：${error.message ?: "未知错误"}",
            )
        }
    }

    @Synchronized
    fun stopUploadServer() {
        runCatching { server?.stop() }
        server = null
        upload.value = UploadUiState()
    }

    fun scanNas() {
        container.scope.launch { container.nas.scan() }
    }

    fun toggleNasAutoScan() {
        container.scope.launch {
            val current = container.settings.nasConfig.first()
            container.settings.setNasConfig(current.copy(autoScan = !current.autoScan))
        }
    }

    fun clearNas() {
        container.scope.launch {
            container.nas.clear()
            container.settings.setNasConfig(NasConfig())
        }
    }

    fun startRemote() = container.remote.start()

    fun stopRemote() = container.remote.stop()

    fun clearLocal() {
        container.scope.launch { container.localLibrary.clear() }
    }

    fun deleteLocal(id: String) {
        container.scope.launch { container.localLibrary.delete(id) }
    }
}
