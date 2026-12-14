package com.boai.baktv.data.nas

import com.boai.baktv.data.local.LocalMediaFormats
import com.boai.baktv.data.model.LicenseInfo
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import com.boai.baktv.data.settings.NasSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong

@Serializable
data class NasIndex(
    val baseUrl: String,
    val scannedAt: String,
    val songs: List<Song>,
)

data class NasStatus(
    val scanning: Boolean = false,
    val directories: Int = 0,
    val found: Int = 0,
    val scannedAt: String? = null,
    val error: String? = null,
)

/**
 * NAS WebDAV 曲库：递归扫描媒体与同名 LRC，缓存索引到本地 JSON。
 *
 * 索引只在扫描时写盘；播放时媒体直接从 NAS 流式读取，不复制文件，避免电视存储被占满。
 */
class NasRepository(
    private val settings: NasSettings,
    private val dav: WebDavClient,
    private val json: Json,
    private val indexFile: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val sftp: SftpNasClient? = null,
) {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _status = MutableStateFlow(NasStatus())
    val status: StateFlow<NasStatus> = _status.asStateFlow()

    private val mutex = Mutex()
    private val scanToken = AtomicLong(0)
    @Volatile
    private var config: NasConfig = NasConfig()
    private val lyricsCache = mutableMapOf<String, String>()

    suspend fun load() = withContext(io) {
        mutex.withLock {
            config = settings.nasConfig.first()
            if (!config.configured) {
                _songs.value = emptyList()
                _status.value = NasStatus()
                return@withLock
            }
            val index = readIndex()
            if (index != null && index.baseUrl.trimEnd('/') == config.baseUrl.trimEnd('/')) {
                _songs.value = index.songs
                _status.value = NasStatus(
                    found = index.songs.size,
                    scannedAt = index.scannedAt,
                )
            }
        }
    }

    suspend fun testConnection(target: NasConfig): Result<Int> = runCatching {
        val root = target.baseUrl.trimEnd('/') + "/"
        val entries = dav.list(target, root)
        entries.count { !it.isDirectory && LocalMediaFormats.allowed(it.name) }
    }

    /** 浏览局域网 NAS（SFTP）上的文件夹，供配置页面选择曲库目录。 */
    suspend fun listLocalFolders(
        host: String,
        username: String,
        password: String,
        folderPath: String,
    ): Result<List<DavEntry>> = withContext(io) {
        runCatching {
            val client = sftp ?: error("未初始化局域网 NAS 连接")
            val path = folderPath.trim().ifEmpty { "/" }
            val config = NasConfigFactory.createLocal(host, path, username, password).getOrThrow()
            val entries = client.list(config, config.baseUrl)
            NasFolder.filterFolders(entries, config.baseUrl)
        }
    }

    /** 播放器按 sftp:// 地址取文件时，确认主机与当前配置一致并返回连接配置。 */
    fun sftpPlaybackConfig(url: String): NasConfig? {
        val cfg = config
        if (!cfg.isSftp || !cfg.configured) return null
        val requested = SftpLocation.parse(url) ?: return null
        val required = SftpLocation.parse(cfg.baseUrl) ?: return null
        if (requested.first != required.first) return null
        return cfg
    }

    /** 浏览 NAS 上的文件夹（只返回子目录），供配置页面选择曲库目录。 */
    suspend fun listFolders(
        baseUrl: String,
        username: String,
        password: String,
        folderUrl: String,
    ): Result<List<DavEntry>> = withContext(io) {
        runCatching {
            val config = NasConfigFactory.create(baseUrl, username, password).getOrThrow()
            val target = folderUrl.trim().ifEmpty { config.baseUrl }
            val requestUrl = if (target.endsWith("/")) target else "$target/"
            NasFolder.filterFolders(dav.list(config, requestUrl), target)
        }
    }

    suspend fun saveConfig(target: NasConfig) = withContext(io) {
        // 切换目录时让正在进行的旧扫描尽快退出，避免先扫完旧目录才轮到新目录。
        scanToken.incrementAndGet()
        settings.setNasConfig(target)
        config = target
    }

    suspend fun scan(target: NasConfig? = null): Result<Int> = withContext(io) {
        val cfg = target ?: settings.nasConfig.first()
        if (!cfg.configured) {
            _status.value = NasStatus(error = "还没有配置 NAS 地址")
            return@withContext Result.failure(IllegalArgumentException("还没有配置 NAS 地址"))
        }
        mutex.withLock {
            val token = scanToken.incrementAndGet()
            config = cfg
            _status.value = NasStatus(scanning = true)
            val previous = _songs.value.associateBy { it.id }
            val now = Instant.now().toString()
            val found = LinkedHashMap<String, Song>()
            val queue = ArrayDeque<String>()
            val visited = HashSet<String>()
            val root = cfg.baseUrl.trimEnd('/') + "/"
            queue.add(root)
            var dirs = 0
            try {
                while (queue.isNotEmpty() && dirs < MAX_DIRECTORIES && found.size < MAX_SONGS) {
                    currentCoroutineContext().ensureActive()
                    if (scanToken.get() != token) {
                        _status.value = NasStatus(scanning = false)
                        return@withLock Result.success(found.size)
                    }
                    val dir = queue.removeFirst()
                    if (!visited.add(dir)) continue
                    dirs += 1
                    _status.value = NasStatus(scanning = true, directories = dirs, found = found.size)
                    val entries = try {
                        listEntries(cfg, dir)
                    } catch (e: Exception) {
                        // 单个目录无权限/被锁时跳过，不中断整次扫描。
                        if (dir == root) throw e
                        continue
                    }
                    if (scanToken.get() != token) {
                        _status.value = NasStatus(scanning = false)
                        return@withLock Result.success(found.size)
                    }
                    val byName = entries.associateBy { it.name.lowercase() }
                    entries.forEach { entry ->
                        if (entry.isDirectory) {
                            if (shouldScanDir(entry.name)) queue.add(entry.url)
                        } else {
                            if (!shouldScanFile(entry.name)) return@forEach
                            if (!LocalMediaFormats.allowed(entry.name)) return@forEach
                            val parsed = KtvFileName.parse(entry.name)
                            val id = "nas:" + sha1(entry.url).take(16)
                            val base = entry.name.substringBeforeLast('.').lowercase()
                            val lrc = byName["$base.lrc"]
                            found[id] = Song(
                                id = id,
                                title = parsed.title,
                                artist = parsed.artist,
                                durationSec = null,
                                kind = LocalMediaFormats.kindFor(entry.name),
                                mediaUrl = entry.url,
                                lrcUrl = lrc?.url,
                                source = SongSource.NAS,
                                addedAt = previous[id]?.addedAt ?: now,
                                remotePath = entry.url,
                                tags = listOf("NAS"),
                                license = LicenseInfo("个人 NAS 曲库"),
                            )
                        }
                    }
                }
                if (scanToken.get() != token) {
                    _status.value = NasStatus(scanning = false)
                    return@withLock Result.success(found.size)
                }
                val ordered = found.values.sortedWith(
                    compareBy<Song> { it.artist }.thenBy { it.title },
                )
                writeIndex(NasIndex(cfg.baseUrl, now, ordered))
                _songs.value = ordered
                _status.value = NasStatus(
                    scanning = false,
                    directories = dirs,
                    found = ordered.size,
                    scannedAt = now,
                )
                Result.success(ordered.size)
            } catch (e: CancellationException) {
                _status.value = _status.value.copy(scanning = false)
                throw e
            } catch (e: Exception) {
                _status.value = _status.value.copy(scanning = false, error = e.message ?: "扫描失败")
                Result.failure(e)
            }
        }
    }

    suspend fun lyricsFor(song: Song): String? {
        val url = song.lrcUrl ?: return null
        lyricsCache[song.id]?.let { return it }
        val current = config
        val text = if (current.isSftp) {
            sftp?.readText(current, url)
        } else {
            dav.getText(current, url)
        } ?: return null
        lyricsCache[song.id] = text
        return text
    }

    private suspend fun listEntries(target: NasConfig, dir: String): List<DavEntry> =
        if (target.isSftp) {
            (sftp ?: error("未初始化局域网 NAS 连接")).list(target, dir)
        } else {
            dav.list(target, dir)
        }

    /** 只对 NAS 主机返回 Basic Auth，供播放器数据源使用。 */
    fun authHeaderFor(url: String): String? {
        val cfg = config
        if (!cfg.configured || cfg.isSftp) return null
        val target = url.toHttpUrlOrNull() ?: return null
        val base = cfg.baseUrl.toHttpUrlOrNull() ?: return null
        val sameOrigin = target.scheme == base.scheme &&
            target.host == base.host &&
            target.port == base.port
        return if (sameOrigin) dav.auth(cfg) else null
    }

    fun clear() {
        scanToken.incrementAndGet()
        _songs.value = emptyList()
        _status.value = NasStatus()
        runCatching { indexFile.delete() }
    }

    private fun readIndex(): NasIndex? = runCatching {
        if (!indexFile.exists()) return null
        json.decodeFromString<NasIndex>(indexFile.readText())
    }.getOrNull()

    private fun writeIndex(index: NasIndex) {
        runCatching {
            indexFile.absoluteFile.parentFile?.mkdirs()
            val temp = File(indexFile.absoluteFile.parentFile, "${indexFile.name}.tmp")
            temp.writeText(json.encodeToString(index))
            runCatching {
                Files.move(temp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            }.recoverCatching {
                Files.move(temp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        }
    }

    private fun shouldScanDir(name: String): Boolean {
        val lower = name.lowercase()
        return !lower.startsWith(".") &&
            lower !in IGNORED_DIRS &&
            !lower.contains("recycle") &&
            !lower.contains("@eadir")
    }

    private fun shouldScanFile(name: String): Boolean {
        if (name.startsWith(".") || name.startsWith("._")) return false
        val lower = name.lowercase()
        return lower !in IGNORED_FILES
    }

    private fun sha1(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_DIRECTORIES = 4000
        private const val MAX_SONGS = 30000
        private val IGNORED_DIRS = setOf(
            "@eadir", "#recycle", "#snapshot", "system volume information", "lost+found",
            "thumbnails", ".ds_store", "node_modules", "#recyclebin",
        )
        private val IGNORED_FILES = setOf("thumbs.db", "desktop.ini")
    }
}
