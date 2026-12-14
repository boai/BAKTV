package com.boai.baktv.data.local

import com.boai.baktv.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class ImportStatus(
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val message: String? = null,
    val error: String? = null,
)

/**
 * 在线链接导入：把直链音频/MV 下载到本机曲库（不走转码，不收录商业平台页面）。
 * 支持 mp3/m4a/flac/wav/mp4/mkv 等，单文件与总容量沿用本机曲库限制。
 */
class ImportRepository(
    private val client: OkHttpClient,
    private val library: LocalLibraryRepository,
    private val scope: CoroutineScope,
    private val cacheDir: File,
) {

    private val _status = MutableStateFlow(ImportStatus())
    val status: StateFlow<ImportStatus> = _status.asStateFlow()

    fun import(url: String, title: String? = null, artist: String? = null) {
        if (_status.value.downloading) return
        scope.launch {
            _status.value = ImportStatus(downloading = true, message = "正在连接…")
            val result = try {
                Result.success(download(url, title, artist))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            result.onSuccess { song ->
                _status.value = ImportStatus(message = "已导入：${song.title} · ${song.artist}")
            }.onFailure { error ->
                _status.value = ImportStatus(error = "导入失败：${error.message ?: "未知错误"}")
            }
        }
    }

    private suspend fun download(url: String, title: String?, artist: String?): Song = withContext(Dispatchers.IO) {
        require(url.startsWith("http://") || url.startsWith("https://")) { "只支持 http/https 直链" }
        cacheDir.mkdirs()
        val temp = File.createTempFile("import-", ".part", cacheDir)
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BAKTV/2.0 (Android)")
                .build()
            val downloadClient = client.newBuilder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                val body = response.body ?: throw IllegalStateException("响应为空")
                val total = body.contentLength()
                if (total > UploadValidator.MAX_FILE_BYTES) throw IllegalArgumentException("文件超过 500MB")
                val contentType = body.contentType()?.toString()?.lowercase().orEmpty()
                val fileName = resolveFileName(url, contentType, title, artist)
                require(LocalMediaFormats.allowed(fileName)) { "链接不是支持的音视频格式（$contentType）" }
                body.byteStream().use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            copied += read
                            if (copied > UploadValidator.MAX_FILE_BYTES) throw IllegalArgumentException("文件超过 500MB")
                            output.write(buffer, 0, read)
                            if (total > 0) {
                                _status.value = ImportStatus(
                                    downloading = true,
                                    progress = (copied.toFloat() / total).coerceIn(0f, 1f),
                                    message = "正在下载 ${copied / 1024 / 1024} / ${total / 1024 / 1024} MB",
                                )
                            }
                        }
                    }
                }
                if (temp.length() <= 0L) throw IllegalStateException("下载内容为空")
                _status.value = ImportStatus(downloading = true, progress = 1f, message = "正在整理曲目信息…")
                library.addUpload(temp, fileName, title, artist, null)
            }
        } catch (e: CancellationException) {
            temp.delete()
            throw e
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    private fun resolveFileName(url: String, contentType: String, title: String?, artist: String?): String {
        val fromUrl = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val decoded = runCatching { java.net.URLDecoder.decode(fromUrl, "UTF-8") }.getOrDefault(fromUrl)
        val base = when {
            !title.isNullOrBlank() -> buildString {
                if (!artist.isNullOrBlank()) append(artist).append(" - ")
                append(title)
            }
            else -> decoded.substringBeforeLast('.').ifBlank { "在线导入" }
        }
        val extension = when {
            decoded.contains('.') && LocalMediaFormats.allowed(decoded) -> LocalMediaFormats.extension(decoded)
            contentType.contains("mpeg") -> "mp3"
            contentType.contains("mp4") -> "mp4"
            contentType.contains("flac") -> "flac"
            contentType.contains("ogg") -> "ogg"
            contentType.contains("webm") -> "webm"
            contentType.contains("matroska") -> "mkv"
            contentType.contains("wav") -> "wav"
            else -> "mp3"
        }
        val safe = base.replace(Regex("""[\\/:*?"<>|]"""), "_").take(80).ifBlank { "在线导入" }
        return "$safe.$extension"
    }
}
