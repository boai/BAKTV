package com.boai.baktv.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Base64
import kotlin.math.abs

/**
 * 酷狗歌词兜底源：LRCLIB 只有纯文本歌词或没有结果时，用官方同步 LRC 补上时间轴，
 * 避免纯文本歌词只能靠估算时间轴导致和演唱进度对不齐。
 */
class KugouLyricsSource(
    private val client: OkHttpClient,
    private val searchBase: String = "http://mobilecdn.kugou.com",
    private val lyricSearchBase: String = "https://krcs.kugou.com",
    private val lyricDownloadBase: String = "https://lyrics.kugou.com",
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    private data class SongCandidate(
        val song: String,
        val singer: String,
        val filename: String,
        val hash: String,
        val durationSec: Int,
    )

    suspend fun syncedLyrics(title: String, artist: String, durationSec: Int?): String? =
        withContext(io) {
            for ((qTitle, qArtist) in LyricsQuery.queries(title, artist)) {
                val keyword = listOfNotNull(qTitle, qArtist)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                val candidates = attempt { search(keyword) } ?: continue
                val picked = pickCandidate(candidates, title, artist, durationSec) ?: continue
                val lrc = attempt { fetchLyrics(picked) } ?: continue
                if (LrcParser.parse(lrc).isNotEmpty()) return@withContext lrc
            }
            null
        }

    private suspend fun search(keyword: String): List<SongCandidate> {
        val url = searchBase.toHttpUrl().newBuilder()
            .addPathSegments("api/v3/search/song")
            .addQueryParameter("format", "json")
            .addQueryParameter("keyword", keyword)
            .addQueryParameter("page", "1")
            .addQueryParameter("pagesize", "8")
            .addQueryParameter("showtype", "1")
            .build()
        val body = getText(url) ?: return emptyList()
        val info = JSONObject(body).optJSONObject("data")?.optJSONArray("info") ?: return emptyList()
        return buildList {
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                val filename = item.optString("filename").trim()
                val hash = item.optString("hash").trim()
                if (hash.isEmpty()) continue
                val song = item.optString("songname").trim().ifEmpty {
                    filename.substringAfter(" - ", filename).trim()
                }
                val singer = item.optString("singername").trim().ifEmpty {
                    filename.substringBefore(" - ", "").trim()
                }
                add(SongCandidate(song, singer, filename, hash, item.optInt("duration", 0)))
            }
        }
    }

    private fun pickCandidate(
        candidates: List<SongCandidate>,
        title: String,
        artist: String,
        durationSec: Int?,
    ): SongCandidate? {
        val wantedTitle = LyricsQuery.normalize(LyricsQuery.cleanTitle(title))
        val wantedCore = LyricsQuery.normalize(LyricsQuery.coreTitle(title))
        val wantedArtists = LyricsQuery.artistTokens(artist)
        val expected = durationSec?.takeIf { it > 0 }
        var best: SongCandidate? = null
        var bestScore = Int.MIN_VALUE
        for (candidate in candidates) {
            val candidateTitle = LyricsQuery.normalize(LyricsQuery.cleanTitle(candidate.song))
            val titleScore = when {
                candidateTitle.isEmpty() -> 0
                candidateTitle == wantedTitle -> 100
                wantedCore.isNotEmpty() && candidateTitle == wantedCore -> 92
                wantedTitle.isNotEmpty() &&
                    (candidateTitle.contains(wantedTitle) || wantedTitle.contains(candidateTitle)) -> 55
                wantedCore.isNotEmpty() &&
                    (candidateTitle.contains(wantedCore) || wantedCore.contains(candidateTitle)) -> 48
                else -> 0
            }
            if (titleScore <= 0) continue
            var score = titleScore
            if (wantedArtists.isNotEmpty()) {
                val candidateArtists = LyricsQuery.artistTokens(candidate.singer)
                if (wantedArtists.intersect(candidateArtists).isNotEmpty()) {
                    score += if (
                        candidateArtists.containsAll(wantedArtists) || wantedArtists.containsAll(candidateArtists)
                    ) {
                        40
                    } else {
                        25
                    }
                }
            }
            if (expected != null && candidate.durationSec > 0) {
                val diff = abs(candidate.durationSec - expected)
                score += when {
                    diff <= 2 -> 80
                    diff <= 4 -> 55
                    diff <= 8 -> 35
                    diff <= 15 -> 15
                    else -> 0
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return best
    }

    private suspend fun fetchLyrics(candidate: SongCandidate): String? {
        val searchUrl = lyricSearchBase.toHttpUrl().newBuilder()
            .addPathSegments("search")
            .addQueryParameter("ver", "1")
            .addQueryParameter("man", "yes")
            .addQueryParameter("client", "mobi")
            .addQueryParameter("keyword", candidate.filename)
            .addQueryParameter("duration", candidate.durationSec.toString())
            .addQueryParameter("hash", candidate.hash)
            .build()
        val searchBody = getText(searchUrl) ?: return null
        val list = JSONObject(searchBody).optJSONArray("candidates") ?: return null
        var bestId: String? = null
        var bestKey: String? = null
        var bestDiff = Long.MAX_VALUE
        val expectedMs = candidate.durationSec * 1000L
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            val key = item.optString("accesskey").trim()
            if (id.isEmpty() || key.isEmpty()) continue
            val durationMs = item.optLong("duration", 0L)
            val diff = if (expectedMs > 0L && durationMs > 0L) abs(durationMs - expectedMs) else 0L
            if (diff < bestDiff) {
                bestDiff = diff
                bestId = id
                bestKey = key
            }
        }
        val id = bestId ?: return null
        val key = bestKey ?: return null
        val downloadUrl = lyricDownloadBase.toHttpUrl().newBuilder()
            .addPathSegments("download")
            .addQueryParameter("ver", "1")
            .addQueryParameter("client", "pc")
            .addQueryParameter("id", id)
            .addQueryParameter("accesskey", key)
            .addQueryParameter("fmt", "lrc")
            .addQueryParameter("charset", "utf8")
            .build()
        val downloadBody = getText(downloadUrl) ?: return null
        val content = JSONObject(downloadBody).optString("content").trim()
        if (content.isEmpty()) return null
        return runCatching {
            val text = String(Base64.getMimeDecoder().decode(content), Charsets.UTF_8)
                .removePrefix("﻿")
                .trim()
            text.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private suspend fun getText(url: HttpUrl): String? = attempt {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "BAKTV/1.0 (Android TV)")
            .build()
        client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}
