package com.boai.baktv.data.local

import com.boai.baktv.data.lyrics.LyricsRepository
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder

/**
 * 局域网上传服务：电视上开一个 HTTP 服务，手机/电脑打开上传页。
 * 只接受带随机 token 的路径；进程内运行，离开设置页由 UI 停止。
 */
class UploadServer(
    private val library: LocalLibraryRepository,
    private val lyrics: LyricsRepository?,
    private val requestedPort: Int = 8686,
    val token: String = newToken(),
) {

    private var server: NanoHTTPD? = null
    private var actualPort: Int? = null

    val port: Int get() = actualPort ?: requestedPort

    /** 尝试 8686–8696，返回实际端口；全部占用则抛异常。 */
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
                return candidate
            } catch (e: Exception) {
                lastError = e
                runCatching { impl?.stop() }
            }
        }
        throw IllegalStateException(
            "无法启动上传服务（端口 $requestedPort–${requestedPort + 10} 均被占用）",
            lastError,
        )
    }

    fun stop() {
        runCatching { server?.stop() }
        server = null
        actualPort = null
    }

    fun url(ip: String): String = "http://$ip:$port/u/$token"

    private inner class Impl(port: Int) : NanoHTTPD(port) {
        override fun serve(session: IHTTPSession): Response {
            val parts = session.uri.trim('/').split('/').filter { it.isNotEmpty() }
            if (parts.size < 2 || parts[0] != "u" || parts[1] != token) {
                return error(Response.Status.FORBIDDEN, "无效令牌")
            }
            val action = parts.getOrNull(2)
            return when {
                session.method == Method.GET && action == null -> html()
                session.method == Method.GET && action == "list" -> list()
                session.method == Method.POST && action == "upload" -> upload(session)
                session.method == Method.POST && action == "delete" -> delete(session)
                else -> error(Response.Status.NOT_FOUND, "未找到")
            }
        }

        private fun html(): Response = NanoHTTPD.newFixedLengthResponse(
            Response.Status.OK,
            "text/html; charset=utf-8",
            UploadPage.html(token),
        )

        private fun json(status: Response.Status, body: JSONObject): Response =
            NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", body.toString())

        private fun error(status: Response.Status, message: String): Response =
            json(status, JSONObject().put("ok", false).put("error", message))

        private fun list(): Response {
            val songs = JSONArray()
            library.songs.value.forEach { song ->
                songs.put(
                    JSONObject()
                        .put("id", song.id)
                        .put("title", song.title)
                        .put("artist", song.artist)
                        .put("kind", song.kind.name),
                )
            }
            return json(Response.Status.OK, JSONObject().put("ok", true).put("songs", songs))
        }

        private fun upload(session: IHTTPSession): Response {
            val files = HashMap<String, String>()
            return try {
                val declaredLength = session.headers["content-length"]?.toLongOrNull()
                if (declaredLength != null && declaredLength > UploadValidator.MAX_FILE_BYTES + 1_048_576L) {
                    return error(Response.Status.PAYLOAD_TOO_LARGE, "请求体超过 500MB 限制")
                }
                session.parseBody(files)
                val mediaPath = files["media"]
                if (mediaPath.isNullOrBlank()) return error(Response.Status.BAD_REQUEST, "缺少媒体文件")

                val meta = parseMeta(session.parameters["meta"]?.firstOrNull())
                val mediaName = meta["mediaName"]
                    ?: session.parameters["mediaName"]?.firstOrNull()?.trim().orEmpty()
                if (mediaName.isBlank() || !UploadValidator.allowed(mediaName)) {
                    cleanup(files)
                    return error(Response.Status.BAD_REQUEST, "文件名不合法或类型不支持")
                }

                val mediaFile = File(mediaPath)
                if (!mediaFile.exists() || mediaFile.length() <= 0L) {
                    cleanup(files)
                    return error(Response.Status.BAD_REQUEST, "媒体文件为空")
                }
                if (mediaFile.length() > UploadValidator.MAX_FILE_BYTES) {
                    cleanup(files)
                    return error(Response.Status.BAD_REQUEST, "单个文件超过 500MB")
                }
                if (library.totalBytes() + mediaFile.length() > UploadValidator.MAX_TOTAL_BYTES) {
                    cleanup(files)
                    return error(Response.Status.BAD_REQUEST, "本地曲库已达到 4GB 上限")
                }

                val title = meta["title"]?.takeIf { it.isNotBlank() }
                    ?: session.parameters["title"]?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                val artist = meta["artist"]?.takeIf { it.isNotBlank() }
                    ?: session.parameters["artist"]?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                val lrcName = meta["lrcName"]?.takeIf { it.isNotBlank() }
                    ?: session.parameters["lrcName"]?.firstOrNull()
                var lrcText = (
                    meta["lrcBase64"]?.takeIf { it.isNotBlank() }?.let { decodeLrcBase64(it) }
                        ?: files["lrc"]?.let { path -> decodeLrcFile(File(path)) }
                    )?.takeIf { it.isNotBlank() }

                val lyricsRepository = lyrics
                if (lrcText == null && lyricsRepository != null) {
                    val parsed = FileNameParser.parse(mediaName)
                    lrcText = runCatching {
                        runBlocking {
                            withTimeoutOrNull(8_000L) {
                                lyricsRepository.search(title ?: parsed.title, artist ?: parsed.artist)
                            }
                        }
                    }.getOrNull()
                }

                val song = runBlocking {
                    library.addUpload(mediaFile, mediaName, title, artist, lrcText, lrcName)
                }
                cleanup(files)
                json(
                    Response.Status.OK,
                    JSONObject()
                        .put("ok", true)
                        .put("id", song.id)
                        .put("title", song.title)
                        .put("artist", song.artist),
                )
            } catch (e: IllegalArgumentException) {
                cleanup(files)
                error(Response.Status.BAD_REQUEST, e.message ?: "上传被拒绝")
            } catch (e: Exception) {
                cleanup(files)
                error(Response.Status.INTERNAL_ERROR, e.message ?: "上传失败")
            }
        }

        private fun delete(session: IHTTPSession): Response {
            return try {
                val files = HashMap<String, String>()
                session.parseBody(files)
                cleanup(files)
                val id = session.parameters["id"]?.firstOrNull()
                if (id.isNullOrBlank()) return error(Response.Status.BAD_REQUEST, "缺少歌曲 id")
                runBlocking { library.delete(id) }
                json(Response.Status.OK, JSONObject().put("ok", true))
            } catch (e: Exception) {
                error(Response.Status.INTERNAL_ERROR, e.message ?: "删除失败")
            }
        }

        private fun decodeLrcFile(file: File): String? = runCatching {
            decodeLrcBytes(file.readBytes())
        }.getOrNull()

        private fun decodeLrcBase64(value: String): String? = runCatching {
            decodeLrcBytes(java.util.Base64.getDecoder().decode(value))
        }.getOrNull()

        private fun decodeLrcBytes(bytes: ByteArray): String? {
            if (bytes.isEmpty()) return null
            val utf8 = String(bytes, Charsets.UTF_8)
            return if (utf8.contains('�')) String(bytes, charset("GBK")) else utf8
        }

        /** meta 为纯 ASCII 的 URL 编码 UTF-8，避开 multipart 表单字段的字符集差异。 */
        private fun parseMeta(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.split('&').mapNotNull { part ->
                val index = part.indexOf('=')
                if (index <= 0) return@mapNotNull null
                val key = URLDecoder.decode(part.substring(0, index), "UTF-8")
                val value = URLDecoder.decode(part.substring(index + 1), "UTF-8")
                key to value
            }.toMap()
        }

        private fun cleanup(files: Map<String, String>) {
            files.values.forEach { path -> runCatching { File(path).delete() } }
        }
    }

    companion object {
        fun newToken(): String {
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            return buildString {
                repeat(4) { append(alphabet.random()) }
            }
        }
    }
}
