package com.boai.baktv.data.nas

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.InputStream

/**
 * 局域网 NAS 的 SSH/SFTP 直连（不需要 WebDAV）。
 * 地址直接使用 NAS 的局域网 IP/主机名；认证优先使用应用私有目录里的密钥文件，
 * 若配置了密码也会用密码认证。
 */
class SftpNasClient(
    private val keyFile: File? = null,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val timeoutMs: Int = 12_000,
) {

    class RangeStream(
        val input: InputStream,
        private val channel: ChannelSftp,
        private val session: Session,
    ) : Closeable {
        override fun close() {
            runCatching { input.close() }
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    suspend fun list(config: NasConfig, folderUrl: String): List<DavEntry> = withContext(io) {
        val (host, path) = SftpLocation.parse(folderUrl)
            ?: throw IllegalArgumentException("无效的 NAS 地址：$folderUrl")
        withChannel(config, host) { channel ->
            val listing = channel.ls(path.ifEmpty { "/" })
            buildList {
                for (item in listing) {
                    val name = item.filename
                    if (name == "." || name == "..") continue
                    val fullPath = SftpLocation.join(path, name)
                    add(
                        DavEntry(
                            url = SftpLocation.buildUrl(host, fullPath),
                            name = name,
                            isDirectory = item.attrs.isDir,
                            size = item.attrs.size,
                        ),
                    )
                }
            }
        }
    }

    suspend fun readText(config: NasConfig, fileUrl: String, maxBytes: Long = 1_048_576L): String? =
        withContext(io) {
            val (host, path) = SftpLocation.parse(fileUrl) ?: return@withContext null
            runCatching {
                withChannel(config, host) { channel ->
                    channel.get(path).use { stream -> readLimited(stream, maxBytes) }
                }
            }.getOrNull()?.let(::decodeText)
        }

    /** 把文本写到 NAS 指定路径（覆盖写入），用于把在线搜索的歌词备份为同名 .lrc。 */
    suspend fun writeText(config: NasConfig, fileUrl: String, text: String): Boolean = withContext(io) {
        val (host, path) = SftpLocation.parse(fileUrl) ?: return@withContext false
        runCatching {
            withChannel(config, host) { channel ->
                val bytes = text.toByteArray(Charsets.UTF_8)
                channel.put(java.io.ByteArrayInputStream(bytes), path, ChannelSftp.OVERWRITE)
                true
            }
        }.getOrDefault(false)
    }

    fun openRange(config: NasConfig, fileUrl: String, offset: Long): RangeStream {
        val (host, path) = SftpLocation.parse(fileUrl)
            ?: throw IllegalArgumentException("无效的 NAS 文件地址：$fileUrl")
        val session = newSession(config, host)
        try {
            session.connect(timeoutMs)
            val channel = session.openChannel("sftp") as ChannelSftp
            channel.connect(timeoutMs)
            val input = channel.get(path, null, offset.coerceAtLeast(0L))
            return RangeStream(input, channel, session)
        } catch (e: Exception) {
            runCatching { session.disconnect() }
            throw e
        }
    }

    /** 复用同一条 SFTP 连接按偏移读取文件片段（扫描时补全时长/规格，避免为每个文件重新握手）。 */
    class FileReader internal constructor(private val channel: ChannelSftp) {
        fun read(fileUrl: String, offset: Long, length: Int): ByteArray? {
            if (offset < 0L || length <= 0) return null
            val (_, path) = SftpLocation.parse(fileUrl) ?: return null
            return runCatching {
                channel.get(path, null, offset).use { stream -> readUpTo(stream, length) }
            }.getOrNull()
        }

        fun size(fileUrl: String): Long? {
            val (_, path) = SftpLocation.parse(fileUrl) ?: return null
            return runCatching { channel.lstat(path).size }.getOrNull()
        }
    }

    suspend fun <T> withReader(config: NasConfig, block: suspend (FileReader) -> T): T = withContext(io) {
        val (host, _) = SftpLocation.parse(config.baseUrl)
            ?: throw IllegalArgumentException("无效的 NAS 地址：${config.baseUrl}")
        val session = newSession(config, host)
        try {
            session.connect(timeoutMs)
            val channel = session.openChannel("sftp") as ChannelSftp
            channel.connect(timeoutMs)
            try {
                block(FileReader(channel))
            } finally {
                runCatching { channel.disconnect() }
            }
        } finally {
            runCatching { session.disconnect() }
        }
    }

    private fun <T> withChannel(config: NasConfig, host: String, block: (ChannelSftp) -> T): T {
        val session = newSession(config, host)
        try {
            session.connect(timeoutMs)
            val channel = session.openChannel("sftp") as ChannelSftp
            channel.connect(timeoutMs)
            return try {
                block(channel)
            } finally {
                runCatching { channel.disconnect() }
            }
        } finally {
            runCatching { session.disconnect() }
        }
    }

    private fun newSession(config: NasConfig, host: String): Session {
        val user = config.username.trim()
        require(user.isNotEmpty()) { "缺少 NAS 用户名" }
        val jsch = JSch()
        val key = keyFile
        if (key != null && key.isFile && key.length() > 0L) {
            jsch.addIdentity(key.absolutePath)
        }
        val session = jsch.getSession(user, host, 22)
        session.setConfig("StrictHostKeyChecking", "no")
        session.setConfig("PreferredAuthentications", "publickey,password,keyboard-interactive")
        if (config.password.isNotBlank()) session.setPassword(config.password)
        return session
    }

    private fun readLimited(stream: InputStream, maxBytes: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val utf8 = String(bytes, Charsets.UTF_8)
        return if (utf8.contains('�')) String(bytes, charset("GBK")) else utf8
    }
}

private fun readUpTo(stream: InputStream, length: Int): ByteArray {
    val buffer = ByteArray(length)
    var total = 0
    while (total < length) {
        val read = stream.read(buffer, total, length - total)
        if (read < 0) break
        total += read
    }
    return if (total == length) buffer else buffer.copyOf(total)
}
