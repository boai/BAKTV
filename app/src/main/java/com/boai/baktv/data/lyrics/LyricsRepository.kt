package com.boai.baktv.data.lyrics

import com.boai.baktv.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * LRCLIB 歌词查询：免密钥、同步歌词优先。
 * 查询前先清洗 NAS 文件名里的序号/音质标签，按歌名+歌手别名+时长挑选最匹配的版本；
 * 成功结果写入本地 JSON 缓存，离线时复用。
 */
class LyricsRepository(
    private val client: OkHttpClient,
    private val json: Json,
    private val cacheFile: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val kugou: KugouLyricsSource? = KugouLyricsSource(client),
) {

    private val mutex = Mutex()
    private var loaded = false
    private val cache = mutableMapOf<String, String>()

    suspend fun fetch(song: Song): String? {
        val key = cacheKey(song)
        val cached = withContext(io) {
            mutex.withLock {
                ensureCacheLoaded()
                cache[key]
            }
        }
        if (!cached.isNullOrBlank() && isSynced(cached)) return cached

        val online = attempt {
            fetchOnline(song.title, song.artist, song.durationSec, song.lrclibId)
        }?.takeIf { it.isNotBlank() }
        val result = online ?: cached
        if (!result.isNullOrBlank() && result != cached) {
            withContext(io) {
                mutex.withLock {
                    cache[key] = result
                    writeCache()
                }
            }
        }
        return result
    }

    suspend fun search(title: String, artist: String): String? =
        fetchOnline(title, artist, null, null)

    private fun isSynced(text: String): Boolean = LrcParser.parse(text).isNotEmpty()

    /**
     * LRCLIB 与酷狗并行查询：任意一方先返回同步歌词就直接采用并取消另一方，
     * 避免 LRCLIB 较慢时迟迟等不到歌词；LRCLIB 纯文本作为最后兜底。
     */
    private suspend fun fetchOnline(
        title: String,
        artist: String?,
        durationSec: Int?,
        lrclibId: Long?,
    ): String? = coroutineScope {
        val lrclibDeferred = async {
            attempt {
                fetchById(lrclibId) ?: searchBest(title, artist.orEmpty(), durationSec)
            }?.takeIf { it.isNotBlank() }
        }
        val kugouDeferred = async {
            attempt {
                kugou?.syncedLyrics(title, artist.orEmpty(), durationSec)
            }?.takeIf { it.isNotBlank() }
        }
        val results = Channel<Pair<Boolean, String?>>(Channel.UNLIMITED)
        lrclibDeferred.invokeOnCompletion {
            results.trySend(true to lrclibDeferred.getCompletedOrNull())
        }
        kugouDeferred.invokeOnCompletion {
            results.trySend(false to kugouDeferred.getCompletedOrNull())
        }
        var synced: String? = null
        var plainFallback: String? = null
        try {
            for (i in 0 until 2) {
                val (fromLrclib, text) = results.receive()
                if (text.isNullOrBlank()) continue
                if (fromLrclib && !isSynced(text)) {
                    if (plainFallback == null) plainFallback = text
                    continue
                }
                synced = text
                break
            }
        } finally {
            results.close()
            lrclibDeferred.cancel()
            kugouDeferred.cancel()
        }
        synced ?: plainFallback
    }

    private fun <T> kotlinx.coroutines.Deferred<T>.getCompletedOrNull(): T? =
        if (isCompleted && !isCancelled) runCatching { getCompleted() }.getOrNull() else null

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    private suspend fun searchBest(title: String, artist: String, durationSec: Int?): String? =
        withContext(io) {
            var plainFallback: String? = null
            for ((qTitle, qArtist) in LyricsQuery.queries(title, artist)) {
                val tracks = requestTracks(searchUrl(qTitle, qArtist)) ?: continue
                val picked = LyricsMatcher.pick(tracks, qTitle, qArtist.orEmpty(), durationSec) ?: continue
                if (LrcParser.parse(picked).isNotEmpty()) return@withContext picked
                if (plainFallback == null) plainFallback = picked
            }
            if (plainFallback == null) {
                val fallbackText = listOfNotNull(
                    LyricsQuery.cleanTitle(title),
                    LyricsQuery.primaryArtist(artist),
                ).filter { it.isNotBlank() }.joinToString(" ")
                if (fallbackText.isNotBlank()) {
                    val tracks = requestTracks(
                        "https://lrclib.net/api/search?q=${encode(fallbackText)}",
                    )
                    if (tracks != null) {
                        val picked = LyricsMatcher.pick(tracks, title, artist, durationSec)
                        if (picked != null) return@withContext picked
                    }
                }
            }
            plainFallback
        }

    private fun searchUrl(title: String, artist: String?): String = buildString {
        append("https://lrclib.net/api/search?track_name=")
        append(encode(title))
        if (!artist.isNullOrBlank()) {
            append("&artist_name=")
            append(encode(artist))
        }
    }

    private suspend fun fetchById(id: Long?): String? {
        if (id == null) return null
        return withContext(io) {
            val request = Request.Builder()
                .url("https://lrclib.net/api/get/$id")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) return@withContext null
                val text = response.body?.string() ?: return@withContext null
                val track = runCatching { json.decodeFromString<LrclibTrack>(text) }.getOrNull()
                    ?: return@withContext null
                track.syncedLyrics?.takeIf { it.isNotBlank() }
                    ?: track.plainLyrics?.takeIf { it.isNotBlank() }
            }
        }
    }

    private suspend fun requestTracks(url: String): List<LrclibTrack>? = attempt {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) return@attempt null
            val text = response.body?.string() ?: return@attempt null
            json.decodeFromString<List<LrclibTrack>>(text)
        }
    }

    private fun ensureCacheLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            if (cacheFile.exists()) {
                cache.putAll(json.decodeFromString<Map<String, String>>(cacheFile.readText()))
            }
        }
    }

    private fun writeCache() {
        runCatching {
            val parent = cacheFile.absoluteFile.parentFile ?: return@runCatching
            parent.mkdirs()
            val temp = File(parent, "${cacheFile.name}.tmp")
            temp.writeText(json.encodeToString(cache.toMap()))
            runCatching {
                Files.move(
                    temp.toPath(),
                    cacheFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }.recoverCatching {
                Files.move(temp.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        }
    }

    private fun cacheKey(song: Song): String {
        val title = LyricsQuery.cleanTitle(song.title).trim().lowercase()
        val artist = LyricsQuery.cleanArtist(song.artist).trim().lowercase()
        return "$title|$artist|${song.durationSec ?: 0}"
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val USER_AGENT = "BAKTV/1.0 (Android TV)"
    }
}
