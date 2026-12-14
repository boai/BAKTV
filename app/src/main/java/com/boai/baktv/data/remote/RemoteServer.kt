package com.boai.baktv.data.remote

import android.content.Context
import com.boai.baktv.data.catalog.CatalogRepository
import com.boai.baktv.data.ktv.KtvController
import com.boai.baktv.data.local.ImportRepository
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongCode
import com.boai.baktv.data.nas.NasConfig
import com.boai.baktv.data.nas.NasConfigFactory
import com.boai.baktv.data.nas.NasFolder
import com.boai.baktv.data.nas.NasRepository
import com.boai.baktv.data.nas.SftpLocation
import com.boai.baktv.data.online.OnlineQuery
import com.boai.baktv.data.online.OnlineSearchRepository
import com.boai.baktv.data.queue.QueueStore
import com.boai.baktv.data.search.SongIndex
import com.boai.baktv.data.settings.SettingsRepository
import com.boai.baktv.playback.PlayerController
import com.boai.baktv.util.NetworkUtils
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException

/**
 * 电视端局域网服务：手机扫码打开点歌台，搜索/点歌/切歌/切原伴唱/配置 NAS。
 *
 * 只监听局域网，所有接口都要求 URL 中的随机 token；不依赖公网/账号。
 */
class RemoteServer(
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
    private val requestedPort: Int = 8787,
    val token: String = newToken(),
) {

    private var server: NanoHTTPD? = null
    private var discovery: DiscoveryResponder? = null
    private var actualPort: Int? = null

    val port: Int get() = actualPort ?: requestedPort

    private val indexer = SongIndex()
    private var indexedSongs: List<Song>? = null
    private var indexed: List<com.boai.baktv.data.search.IndexedSong> = emptyList()

    fun start(): Int {
        server?.let { return port }
        var lastError: Exception? = null
        for (candidate in requestedPort until requestedPort + 11) {
            var impl: Impl? = null
            try {
                impl = Impl(candidate)
                impl.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true)
                server = impl
                actualPort = candidate
                discovery = DiscoveryResponder(candidate, token, NetworkUtils.lanIp()).also { it.start() }
                return candidate
            } catch (e: Exception) {
                lastError = e
                runCatching { impl?.stop() }
            }
        }
        throw IllegalStateException("无法启动手机点歌服务（端口 $requestedPort–${requestedPort + 10} 均被占用）", lastError)
    }

    fun stop() {
        runCatching { discovery?.stop() }
        discovery = null
        runCatching { server?.stop() }
        server = null
        actualPort = null
    }

    fun url(ip: String? = NetworkUtils.lanIp()): String = "http://${ip ?: "127.0.0.1"}:$port/r/$token/"

    private inner class Impl(port: Int) : NanoHTTPD(port) {

        override fun serve(session: IHTTPSession): Response {
            val parts = session.uri.trim('/').split('/').filter { it.isNotEmpty() }
            if (parts.size < 2 || parts[0] != "r" || parts[1] != token) {
                return text(Response.Status.FORBIDDEN, "无效访问令牌")
            }
            val action = parts.drop(2).joinToString("/")
            if (action.isEmpty() && !session.uri.endsWith("/")) {
                return NanoHTTPD.newFixedLengthResponse(Response.Status.REDIRECT, "text/plain", "")
                    .apply { addHeader("Location", session.uri + "/") }
            }
            return runCatching { route(session, action) }.getOrElse { error ->
                json(Response.Status.INTERNAL_ERROR, JSONObject().put("ok", false).put("error", error.message ?: "服务异常"))
            }
        }

        private fun route(session: IHTTPSession, action: String): Response {
            if (session.method == Method.GET && (action.isEmpty() || action == "index.html")) {
                return html()
            }
            if (session.method == Method.GET && action == "app.js") {
                return asset("remote/app.js", "application/javascript; charset=utf-8")
            }
            return when (action) {
                "api/state" -> json(Response.Status.OK, stateJson())
                "api/search" -> json(Response.Status.OK, searchJson(session.parameters["q"]?.firstOrNull().orEmpty()))
                "api/online-search" -> json(
                    Response.Status.OK,
                    onlineSearchJson(session.parameters["q"]?.firstOrNull().orEmpty()),
                )
                "api/library" -> json(Response.Status.OK, libraryJson(session.parameters["filter"]?.firstOrNull().orEmpty()))
                "api/queue" -> { requirePost(session); queueAction(session) }
                "api/queue/action" -> { requirePost(session); queueEdit(session) }
                "api/player" -> { requirePost(session); playerAction(session) }
                "api/nas" -> { requirePost(session); updateNas(session) }
                "api/nas/folders" -> { requirePost(session); nasFolders(session) }
                "api/nas/scan" -> { requirePost(session); scanNas() }
                "api/import" -> { requirePost(session); importUrl(session) }
                "api/catalog/refresh" -> { requirePost(session); refreshCatalog() }
                else -> text(Response.Status.NOT_FOUND, "未找到：$action")
            }
        }

        private fun requirePost(session: IHTTPSession) {
            if (session.method != Method.POST) throw IllegalArgumentException("需要 POST")
        }

        private fun html(): Response = asset(
            "remote/index.html",
            "text/html; charset=utf-8",
            fallback = "<h1>BAKTV</h1><p>手机页面资源缺失</p>",
        )

        private fun asset(name: String, mime: String, fallback: String = ""): Response {
            val text = runCatching {
                context.assets.open(name).bufferedReader().use { it.readText() }
            }.getOrElse { fallback }
            val bytes = text.toByteArray(Charsets.UTF_8)
            return NanoHTTPD.newFixedLengthResponse(
                Response.Status.OK,
                mime,
                ByteArrayInputStream(bytes),
                bytes.size.toLong(),
            ).apply { addHeader("Cache-Control", "no-store") }
        }

        private fun stateJson(): JSONObject {
            val state = player.uiState.value
            val queueEntries = queue.entries.value
            val songsById = catalog.songs.value.associateBy { it.id } +
                onlineSearch.songs.value.associateBy { it.id }
            val now = JSONObject()
            state.song?.let { song -> now.put("song", songJson(song)) }
            now.put("status", state.status.name)
            now.put("positionMs", state.positionMs)
            now.put("durationMs", state.durationMs)
            now.put("melodyEnabled", state.melodyEnabled)
            now.put("audioTracks", JSONArray(state.audioTracks))
            now.put("audioTrackIndex", state.audioTrackIndex)
            now.put("autoNext", state.autoNextRemainingSec ?: JSONObject.NULL)
            now.put("error", state.error ?: JSONObject.NULL)

            val queueJson = JSONArray()
            queueEntries.forEach { entry ->
                val song = songsById[entry.songId] ?: return@forEach
                queueJson.put(
                    JSONObject()
                        .put("entryId", entry.id)
                        .put("song", songJson(song)),
                )
            }
            val all = catalog.songs.value
            val counts = JSONObject()
                .put("all", all.size)
                .put("nas", all.count { it.source == com.boai.baktv.data.model.SongSource.NAS })
                .put("local", all.count { it.source == com.boai.baktv.data.model.SongSource.LOCAL })
                .put("online", all.count { it.source == com.boai.baktv.data.model.SongSource.ONLINE })
                .put("builtin", all.count { it.source == com.boai.baktv.data.model.SongSource.BUILTIN })
                .put("queue", queueEntries.size)
            val nasStatus = nas.status.value
            return JSONObject()
                .put("ok", true)
                .put("now", now)
                .put("queue", queueJson)
                .put("counts", counts)
                .put("nas", JSONObject()
                    .put("scanning", nasStatus.scanning)
                    .put("directories", nasStatus.directories)
                    .put("found", nasStatus.found)
                    .put("probing", nasStatus.probing)
                    .put("probeDone", nasStatus.probeDone)
                    .put("probeTotal", nasStatus.probeTotal)
                    .put("scannedAt", nasStatus.scannedAt ?: JSONObject.NULL)
                    .put("error", nasStatus.error ?: JSONObject.NULL))
                .put("catalog", JSONObject()
                    .put("updating", catalog.status.value.isUpdating)
                    .put("count", catalog.status.value.count)
                    .put("error", catalog.status.value.error ?: JSONObject.NULL))
                .put("import", JSONObject()
                    .put("downloading", imports.status.value.downloading)
                    .put("progress", imports.status.value.progress)
                    .put("message", imports.status.value.message ?: JSONObject.NULL)
                    .put("error", imports.status.value.error ?: JSONObject.NULL))
                .put("server", JSONObject()
                    .put("port", port)
                    .put("token", token))
        }

        @Synchronized
        private fun searchJson(query: String): JSONObject {
            val songs = catalog.songs.value
            if (indexedSongs !== songs) {
                indexedSongs = songs
                indexed = indexer.index(songs)
            }
            val result = if (query.isBlank()) songs.take(80) else indexer.search(indexed, query).take(80)
            val array = JSONArray()
            result.forEach { array.put(songJson(it)) }
            return JSONObject().put("ok", true).put("songs", array).put("total", result.size)
        }

        private fun onlineSearchJson(query: String): JSONObject {
            val trimmed = query.trim()
            if (!OnlineQuery.shouldSearchOnline(trimmed)) {
                return JSONObject().put("ok", true).put("songs", JSONArray()).put("keyword", "")
            }
            val result = runBlocking {
                withTimeoutOrNull(10_000L) { onlineSearch.search(trimmed) }
                    ?: Result.failure(java.util.concurrent.TimeoutException("在线搜索超时"))
            }
            return result.fold(
                onSuccess = { outcome ->
                    val array = JSONArray()
                    outcome.songs.forEach { array.put(songJson(it)) }
                    JSONObject().put("ok", true).put("songs", array).put("keyword", outcome.keyword)
                },
                onFailure = { error ->
                    JSONObject()
                        .put("ok", true)
                        .put("songs", JSONArray())
                        .put("keyword", "")
                        .put("error", "在线搜索失败：${error.message ?: "网络错误"}")
                },
            )
        }

        private fun libraryJson(filter: String): JSONObject {
            val songs = catalog.songs.value.filter {
                when (filter) {
                    "nas" -> it.source == com.boai.baktv.data.model.SongSource.NAS
                    "local" -> it.source == com.boai.baktv.data.model.SongSource.LOCAL
                    "online" -> it.source == com.boai.baktv.data.model.SongSource.ONLINE
                    "favorite" -> false
                    else -> true
                }
            }.take(200)
            val array = JSONArray()
            songs.forEach { array.put(songJson(it)) }
            return JSONObject().put("ok", true).put("songs", array).put("total", songs.size)
        }

        private fun queueAction(session: IHTTPSession): Response {
            val body = bodyJson(session)
            val songId = body.optString("songId")
            val song = catalog.findById(songId)
                ?: return json(Response.Status.BAD_REQUEST, JSONObject().put("ok", false).put("error", "歌曲不存在"))
            ktv.enqueue(song)
            return json(Response.Status.OK, JSONObject().put("ok", true).put("queued", song.title))
        }

        private fun queueEdit(session: IHTTPSession): Response {
            val body = bodyJson(session)
            val entryId = body.optString("entryId")
            when (body.optString("action")) {
                "top" -> ktv.top(entryId)
                "up" -> ktv.moveUp(entryId)
                "down" -> ktv.moveDown(entryId)
                "remove" -> ktv.remove(entryId)
                "clear" -> ktv.clear()
                "play" -> {
                    val entry = queue.entries.value.firstOrNull { it.id == entryId }
                    val song = entry?.let { e -> catalog.findById(e.songId) }
                    if (song != null) ktv.playFromQueue(entryId, song)
                }
                else -> return json(Response.Status.BAD_REQUEST, JSONObject().put("ok", false).put("error", "未知操作"))
            }
            return json(Response.Status.OK, JSONObject().put("ok", true))
        }

        private fun playerAction(session: IHTTPSession): Response {
            val body = bodyJson(session)
            when (body.optString("action")) {
                "toggle" -> player.togglePlayPause()
                "next" -> player.next()
                "restart" -> player.restart()
                "melody" -> player.toggleMelody()
                "stop" -> player.stop()
                "seek" -> player.uiState.value.let { _ ->
                    // 预留：手机拖进度（Media3 seek 在引擎层，后续接 controller.seekTo）。
                }
                else -> return json(Response.Status.BAD_REQUEST, JSONObject().put("ok", false).put("error", "未知操作"))
            }
            return json(Response.Status.OK, JSONObject().put("ok", true))
        }

        private fun updateNas(session: IHTTPSession): Response {
            val body = bodyJson(session)
            val address = body.optString("address").trim().ifBlank { body.optString("host").trim() }
            val folder = body.optString("folder").trim()
            val username = body.optString("username")
            val password = body.optString("password")
            val autoScan = body.optBoolean("autoScan", true)
            val config = if (address.isNotEmpty() || folder.isNotEmpty()) {
                NasConfigFactory.createLocal(address, folder, username, password, autoScan).getOrElse { error ->
                    return json(
                        Response.Status.BAD_REQUEST,
                        JSONObject().put("ok", false).put("error", error.message ?: "NAS 配置无效"),
                    )
                }
            } else {
                val legacy = NasConfig(
                    baseUrl = body.optString("baseUrl").trim().trimEnd('/'),
                    username = username,
                    password = password,
                    autoScan = autoScan,
                )
                if (!legacy.configured) {
                    return json(
                        Response.Status.BAD_REQUEST,
                        JSONObject().put("ok", false).put("error", "请输入 NAS 局域网地址和文件夹"),
                    )
                }
                legacy
            }
            scope.launch {
                nas.saveConfig(config)
                nas.scan(config)
            }
            return json(Response.Status.OK, JSONObject().put("ok", true).put("message", "已保存，正在后台扫描"))
        }

        private fun nasFolders(session: IHTTPSession): Response {
            val body = bodyJson(session)
            val address = body.optString("address").trim().ifBlank { body.optString("host").trim() }
            val username = body.optString("username")
            val password = body.optString("password")
            val folder = body.optString("folder").trim().ifBlank { body.optString("url").trim() }.ifBlank { "/" }
            val result = runBlocking {
                withTimeoutOrNull(12_000L) { nas.listLocalFolders(address, username, password, folder) }
                    ?: Result.failure(java.util.concurrent.TimeoutException("读取超时"))
            }
            return result.fold(
                onSuccess = { entries ->
                    val config = NasConfigFactory.createLocal(address, folder, username, password).getOrNull()
                    val currentPath = config?.sftpPath ?: SftpLocation.normalizePath(folder)
                    val host = config?.sftpHost ?: address
                    val folders = JSONArray()
                    entries.forEach { entry ->
                        val path = SftpLocation.parse(entry.url)?.second
                            ?: SftpLocation.join(currentPath, entry.name)
                        folders.put(JSONObject().put("name", entry.name).put("path", path))
                    }
                    json(
                        Response.Status.OK,
                        JSONObject()
                            .put("ok", true)
                            .put("host", host)
                            .put("current", currentPath)
                            .put("parent", SftpLocation.parentPath(currentPath) ?: JSONObject.NULL)
                            .put("folders", folders),
                    )
                },
                onFailure = { error ->
                    json(
                        Response.Status.OK,
                        JSONObject().put("ok", false).put("error", "读取文件夹失败：${error.message ?: "网络错误"}"),
                    )
                },
            )
        }

        private fun scanNas(): Response {
            val config = runBlocking { settings.nasConfig.first() }
            if (!config.configured) {
                return json(Response.Status.BAD_REQUEST, JSONObject().put("ok", false).put("error", "请先配置 NAS"))
            }
            scope.launch { nas.scan(config) }
            return json(Response.Status.OK, JSONObject().put("ok", true).put("message", "开始扫描"))
        }

        private fun importUrl(session: IHTTPSession): Response {
            val body = bodyJson(session)
            val url = body.optString("url").trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return json(Response.Status.BAD_REQUEST, JSONObject().put("ok", false).put("error", "请输入 http/https 直链"))
            }
            imports.import(url, body.optString("title").takeIf { it.isNotBlank() }, body.optString("artist").takeIf { it.isNotBlank() })
            return json(Response.Status.OK, JSONObject().put("ok", true).put("message", "开始下载导入"))
        }

        private fun refreshCatalog(): Response {
            scope.launch { catalog.refresh(force = true) }
            return json(Response.Status.OK, JSONObject().put("ok", true))
        }

        private fun bodyJson(session: IHTTPSession): JSONObject {
            val files = HashMap<String, String>()
            session.parseBody(files)
            val raw = files["postData"].orEmpty()
            return if (raw.isBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        }

        private fun songJson(song: Song): JSONObject = JSONObject()
            .put("id", song.id)
            .put("code", SongCode.of(song.id))
            .put("title", song.title)
            .put("artist", song.artist)
            .put("album", song.album ?: JSONObject.NULL)
            .put("source", song.source.name)
            .put("kind", song.kind.name)
            .put("durationSec", song.durationSec ?: JSONObject.NULL)
            .put("language", song.language ?: JSONObject.NULL)

        private fun json(status: Response.Status, body: JSONObject): Response = NanoHTTPD.newFixedLengthResponse(
            status,
            "application/json; charset=utf-8",
            body.toString(),
        )

        private fun text(status: Response.Status, value: String): Response = NanoHTTPD.newFixedLengthResponse(
            status,
            "text/plain; charset=utf-8",
            value,
        )
    }

    private class DiscoveryResponder(
        private val port: Int,
        private val token: String,
        private val ip: String?,
    ) {
        private var socket: DatagramSocket? = null
        private var thread: Thread? = null
        @Volatile private var running = false

        fun start() {
            running = true
            val sock = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(DISCOVERY_PORT))
                    soTimeout = 1_000
                }
            }.getOrNull() ?: return
            socket = sock
            thread = Thread({
                val buffer = ByteArray(512)
                while (running) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        sock.receive(packet)
                        val message = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        if (message != "BAKTV_DISCOVER") continue
                        val reply = JSONObject()
                            .put("name", "BAKTV")
                            .put("port", port)
                            .put("token", token)
                            .put("ip", ip.orEmpty())
                            .toString()
                        val bytes = reply.toByteArray(Charsets.UTF_8)
                        sock.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
                    } catch (_: SocketTimeoutException) {
                    } catch (_: Exception) {
                        if (!running) break
                    }
                }
            }, "baktv-discovery").also { it.isDaemon = true; it.start() }
        }

        fun stop() {
            running = false
            runCatching { socket?.close() }
            socket = null
            thread = null
        }
    }

    companion object {
        const val DISCOVERY_PORT = 8799

        fun newToken(): String {
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            return buildString { repeat(6) { append(alphabet.random()) } }
        }
    }
}
