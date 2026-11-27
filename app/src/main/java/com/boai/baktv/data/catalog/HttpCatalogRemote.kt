package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * 依次尝试多个镜像地址，返回版本最高且非空的目录。
 * 全部失败时抛出最后一个异常，由调用方保留缓存。
 */
class HttpCatalogRemote(
    private val client: OkHttpClient,
    private val json: Json,
) : CatalogRemote {

    override suspend fun fetchBest(urls: List<String>): Catalog = withContext(Dispatchers.IO) {
        var best: Catalog? = null
        var lastError: Throwable? = null

        for (url in urls) {
            runCatching { fetch(url) }
                .onSuccess { catalog ->
                    if (catalog.songs.isNotEmpty() && (best == null || catalog.version > best!!.version)) {
                        best = catalog
                    }
                }
                .onFailure { lastError = it }
        }

        best ?: throw (lastError ?: IOException("没有可用的曲库地址"))
    }

    private fun fetch(url: String): Catalog {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", CatalogConfig.USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} @ $url")
            }
            val text = response.body?.string() ?: throw IOException("空响应 @ $url")
            return json.decodeFromString<Catalog>(text)
        }
    }
}
