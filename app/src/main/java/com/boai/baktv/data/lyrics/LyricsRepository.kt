package com.boai.baktv.data.lyrics

import com.boai.baktv.data.model.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
 * 成功结果写入本地 JSON 缓存，离线时复用。
 */
class LyricsRepository(
    private val client: OkHttpClient,
    private val json: Json,
    private val cacheFile: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    private val mutex = Mutex()
    private var loaded = false
    private val cache = mutableMapOf<String, String>()

    suspend fun fetch(song: Song): String? {
        val title = song.title
        val artist = song.artist
        val key = cacheKey(title, artist)
        val cached = withContext(io) {
            mutex.withLock {
                ensureCacheLoaded()
                cache[key]
            }
        }
        if (!cached.isNullOrBlank()) return cached

        val result = runCatching { fetchById(song.lrclibId) }.getOrNull()
            ?: runCatching { search(title, artist) }.getOrNull()
        if (!result.isNullOrBlank()) {
            withContext(io) {
                mutex.withLock {
                    cache[key] = result
                    writeCache()
                }
            }
        }
        return result
    }

    suspend fun search(title: String, artist: String): String? = withContext(io) {
        val url = buildString {
            append("https://lrclib.net/api/search?track_name=")
            append(encode(title))
            append("&artist_name=")
            append(encode(artist))
        }
        val tracks = requestTracks(url) ?: return@withContext null
        LyricsMatcher.pick(tracks, title, artist)
    }

    private suspend fun fetchById(id: Long?): String? {
        if (id == null) return null
        return withContext(io) {
            val request = Request.Builder()
                .url("https://lrclib.net/api/get/$id")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val text = response.body?.string() ?: return@withContext null
                val track = runCatching { json.decodeFromString<LrclibTrack>(text) }.getOrNull()
                    ?: return@withContext null
                track.syncedLyrics ?: track.plainLyrics
            }
        }
    }

    private fun requestTracks(url: String): List<LrclibTrack>? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string() ?: return null
            json.decodeFromString<List<LrclibTrack>>(text)
        }
    }.getOrNull()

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

    private fun cacheKey(title: String, artist: String): String =
        "${title.trim().lowercase()}|${artist.trim().lowercase()}"

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val USER_AGENT = "BAKTV/1.0 (Android TV)"
    }
}
