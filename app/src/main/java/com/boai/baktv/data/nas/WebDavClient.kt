package com.boai.baktv.data.nas

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 最小 WebDAV 客户端：PROPFIND 列目录 + GET 文本（LRC）。
 * 兼容群晖/QNAP/Nextcloud 等常见 http://host:port/path 地址。
 */
class WebDavClient(
    private val client: OkHttpClient,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun list(config: NasConfig, url: String = config.baseUrl): List<DavEntry> = withContext(io) {
        val body = PROPFIND_BODY.toRequestBody("application/xml; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .method("PROPFIND", body)
            .header("Depth", "1")
            .header("User-Agent", USER_AGENT)
            .apply { auth(config)?.let { header("Authorization", it) } }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw WebDavException(response.code, response.message.ifBlank { "WebDAV 请求失败" })
            }
            val text = response.body?.string().orEmpty()
            DavXml.parse(text, url)
        }
    }

    suspend fun getText(config: NasConfig, url: String, maxBytes: Long = 1_048_576L): String? =
        withContext(io) {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .apply { auth(config)?.let { header("Authorization", it) } }
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                if (body.contentLength() > maxBytes) return@withContext null
                val bytes = body.bytes()
                if (bytes.size > maxBytes) return@withContext null
                decodeText(bytes)
            }
        }

    fun auth(config: NasConfig): String? {
        if (config.username.isBlank()) return null
        return Credentials.basic(config.username, config.password, Charsets.UTF_8)
    }

    /**
     * 给 ExoPlayer 的 OkHttp 数据源使用：只对 NAS 主机附带 Basic Auth，
     * 避免把 NAS 密码发给在线曲库。
     */
    fun authenticatedClient(config: NasConfig): OkHttpClient {
        val host = config.baseUrl.substringAfter("://").substringBefore('/')
        if (config.username.isBlank()) return client
        return client.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request()
                if (request.url.host == host) {
                    chain.proceed(
                        request.newBuilder()
                            .header("Authorization", auth(config) ?: "")
                            .build(),
                    )
                } else {
                    chain.proceed(request)
                }
            }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val utf8 = String(bytes, Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) String(bytes, charset("GBK")) else utf8
    }

    companion object {
        const val USER_AGENT = "BAKTV/2.0 (Android)"

        private val PROPFIND_BODY = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<d:propfind xmlns:d=\"DAV:\"><d:prop>" +
            "<d:displayname/><d:resourcetype/><d:getcontentlength/><d:getcontenttype/>" +
            "</d:prop></d:propfind>"
    }
}

class WebDavException(val statusCode: Int, message: String) : Exception(message)
