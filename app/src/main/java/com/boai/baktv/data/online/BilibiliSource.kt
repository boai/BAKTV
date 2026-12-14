package com.boai.baktv.data.online

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * B 站公开接口在线点歌源（参考 Online-KTV 的「在线歌库搜索 + 点播时取播放地址」模式）：
 * - 搜索：拼音先走站内联想转中文，再搜 KTV 视频；
 * - 限流 412：带上一次获取的 buvid Cookie，并按次数退避重试；
 * - 点播：按需查询视频 cid 与 playurl，拿到当前有效的 mp4 流地址。
 */
class BilibiliSource(
    private val client: OkHttpClient,
    baseUrl: String = "https://api.bilibili.com",
    suggestUrl: String = "https://s.search.bilibili.com",
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) : OnlineMusicSource {

    private val apiBase: HttpUrl = baseUrl.trimEnd('/').toHttpUrl()
    private val suggestBase: HttpUrl = suggestUrl.trimEnd('/').toHttpUrl()

    @Volatile
    private var cookie: String? = null
    private val cookieMutex = Mutex()
    private val suggestCache = ConcurrentHashMap<String, List<String>>()

    override suspend fun search(query: String): Result<OnlineSearchResult> = withContext(io) {
        try {
            val trimmed = query.trim()
            require(OnlineQuery.shouldSearchOnline(trimmed)) { "请输入歌名或拼音" }
            ensureCookie()
            val converted = OnlineQuery.convertPinyin(trimmed) { term -> suggestions(term) }
            val keyword = OnlineQuery.withKtvSuffix(converted)
            val url = apiBase.newBuilder()
                .addPathSegments("x/web-interface/search/type")
                .addQueryParameter("search_type", "video")
                .addQueryParameter("keyword", keyword)
                .addQueryParameter("page", "1")
                .build()
            val body = fetchWithRetry(url, referer = "https://search.bilibili.com/")
            val code = runCatching { JSONObject(body).optInt("code", -1) }.getOrDefault(-1)
            if (code != 0) {
                val message = runCatching {
                    JSONObject(body).optString("message").ifBlank { "错误码 $code" }
                }.getOrDefault("错误码 $code")
                throw IOException("B站搜索失败：$message")
            }
            Result.success(OnlineSearchResult(keyword, BilibiliParser.parseSearch(body)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    override suspend fun resolve(song: Song): Result<Song> = withContext(io) {
        try {
            val bvid = BilibiliParser.bvidOf(song.id)
                ?: throw IllegalArgumentException("不是 B 站在线视频：${song.id}")
            val viewUrl = apiBase.newBuilder()
                .addPathSegments("x/web-interface/view")
                .addQueryParameter("bvid", bvid)
                .build()
            val viewBody = fetchWithRetry(viewUrl, referer = "https://www.bilibili.com/")
            val cid = BilibiliParser.parseViewCid(viewBody)
                ?: throw IOException("无法获取视频信息（缺少 cid）")
            val duration = BilibiliParser.parseViewDuration(viewBody)
            val playUrl = apiBase.newBuilder()
                .addPathSegments("x/player/playurl")
                .addQueryParameter("bvid", bvid)
                .addQueryParameter("cid", cid.toString())
                .addQueryParameter("qn", "64")
                .addQueryParameter("fnval", "1")
                .addQueryParameter("fourk", "0")
                .build()
            val playBody = fetchWithRetry(playUrl, referer = "https://www.bilibili.com/video/$bvid/")
            val mediaUrl = BilibiliParser.parsePlayUrl(playBody)
                ?: throw IOException("没有可播放的视频流")
            Result.success(
                song.copy(
                    mediaUrl = mediaUrl,
                    durationSec = song.durationSec ?: duration,
                    kind = MediaKind.VIDEO,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private suspend fun ensureCookie() {
        if (!cookie.isNullOrBlank()) return
        cookieMutex.withLock {
            if (!cookie.isNullOrBlank()) return
            val url = apiBase.newBuilder().addPathSegments("x/frontend/finger/spi").build()
            runCatching {
                val request = requestBuilder(url, "https://www.bilibili.com/", includeCookie = false).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val data = JSONObject(response.body?.string().orEmpty()).optJSONObject("data") ?: return@use
                    val b3 = data.optString("b_3").trim()
                    val b4 = data.optString("b_4").trim()
                    if (b3.isNotEmpty()) {
                        cookie = buildString {
                            append("buvid3=").append(b3)
                            if (b4.isNotEmpty()) append("; buvid4=").append(b4)
                        }
                    }
                }
            }
        }
    }

    private suspend fun suggestions(term: String): List<String> {
        suggestCache[term]?.let { return it }
        val url = suggestBase.newBuilder()
            .addPathSegments("main/suggest")
            .addQueryParameter("term", term)
            .build()
        val result = runCatching {
            val request = requestBuilder(url, "https://search.bilibili.com/").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                BilibiliParser.parseSuggest(response.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
        if (result.isNotEmpty()) suggestCache[term] = result
        return result
    }

    private suspend fun fetchWithRetry(url: HttpUrl, referer: String, maxAttempts: Int = 3): String {
        var lastCode = 0
        for (attempt in 0 until maxAttempts) {
            val request = requestBuilder(url, referer).build()
            val response = client.newCall(request).execute()
            response.use { resp ->
                if (resp.isSuccessful) return resp.body?.string().orEmpty()
                lastCode = resp.code
            }
            if (lastCode == 412 || lastCode == 429) {
                if (attempt == maxAttempts - 1) {
                    throw IOException("B站接口被限流（HTTP $lastCode），请稍后重试")
                }
                sleep(350L * (attempt + 1))
            } else {
                throw IOException("B站接口请求失败（HTTP $lastCode）")
            }
        }
        throw IOException("B站接口请求失败（HTTP $lastCode）")
    }

    private fun requestBuilder(
        url: HttpUrl,
        referer: String,
        includeCookie: Boolean = true,
    ): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", OnlineMediaHeaders.BROWSER_UA)
            .header("Referer", referer)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
        if (includeCookie) cookie?.let { builder.header("Cookie", it) }
        return builder
    }
}
