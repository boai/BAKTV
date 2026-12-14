package com.boai.baktv.data.remote

import android.content.Context
import com.boai.baktv.data.catalog.CatalogRepository
import com.boai.baktv.data.ktv.KtvController
import com.boai.baktv.data.local.ImportRepository
import com.boai.baktv.data.nas.NasRepository
import com.boai.baktv.data.online.OnlineSearchRepository
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.data.settings.SettingsRepository
import com.boai.baktv.playback.PlayerController
import com.boai.baktv.util.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RemoteServiceState(
    val running: Boolean = false,
    val url: String? = null,
    val token: String? = null,
    val error: String? = null,
)

/** 引用计数管理电视 Activity 生命周期：新旧 Activity 交叠时不误停服务。 */
internal class RemoteActivityGate(
    private val onStart: () -> Unit,
    private val onStop: () -> Unit,
) {
    private var active = 0

    @Synchronized
    fun attach() {
        active += 1
        if (active == 1) onStart()
    }

    @Synchronized
    fun detach() {
        if (active <= 0) return
        active -= 1
        if (active == 0) onStop()
    }
}

/** 管理电视端手机点歌服务：启动/停止，并把二维码地址暴露给界面。 */
class RemoteController(
    private val context: Context,
    private val catalog: CatalogRepository,
    private val queue: QueueStore,
    private val player: PlayerController,
    private val ktv: KtvController,
    private val nas: NasRepository,
    private val imports: ImportRepository,
    private val onlineSearch: OnlineSearchRepository,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RemoteServiceState())
    val state: StateFlow<RemoteServiceState> = _state.asStateFlow()

    private val gate = RemoteActivityGate(onStart = { start() }, onStop = { stop() })

    fun attachToActivity() = gate.attach()
    fun detachFromActivity() = gate.detach()

    private var server: RemoteServer? = null

    @Volatile
    private var starting = false

    @Volatile
    private var generation = 0

    fun start() {
        val request = synchronized(this) {
            if (server != null || starting) return
            starting = true
            ++generation
        }
        scope.launch {
            val result = runCatching {
                val created = RemoteServer(
                    context = context,
                    catalog = catalog,
                    queue = queue,
                    player = player,
                    ktv = ktv,
                    nas = nas,
                    imports = imports,
                    onlineSearch = onlineSearch,
                    settings = settings,
                    scope = scope,
                )
                created.start()
                created
            }
            synchronized(this@RemoteController) {
                if (request != generation) {
                    result.getOrNull()?.stop()
                    return@launch
                }
                starting = false
                result.onSuccess { created ->
                    server = created
                    _state.value = RemoteServiceState(
                        running = true,
                        url = created.url(NetworkUtils.lanIp()),
                        token = created.token,
                    )
                }.onFailure { error ->
                    _state.value = RemoteServiceState(error = "手机点歌服务启动失败：${error.message ?: "未知错误"}")
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        generation += 1
        starting = false
        runCatching { server?.stop() }
        server = null
        _state.value = RemoteServiceState()
    }

    fun refreshUrl() {
        val current = server ?: return
        _state.value = _state.value.copy(url = current.url(NetworkUtils.lanIp()))
    }
}
