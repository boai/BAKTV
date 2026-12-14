package com.boai.baktv.data.online

import com.boai.baktv.data.model.LicenseInfo
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import org.json.JSONArray
import org.json.JSONObject

/** 解析 B 站公开搜索/视频/播放地址接口的响应。纯函数，方便单测。 */
object BilibiliParser {

    const val PROVIDER_PREFIX = "bili:"
    private val TAG = Regex("<[^>]*>")

    /** B 站搜索结果里常见的现场互动/翻唱教学类噪声，不适合当成 KTV 曲目。 */
    private val NOISE_TITLE_MARKERS = listOf(
        "一个人去ktv", "学简谱", "吉他谱", "钢琴谱", "扒带", "自己在家做midi",
        "控台", "唱不上去", "破音", "第一次听朋友唱",
    )

    /** 合辑/排行榜/教程类视频不是单首 KTV 伴奏，过滤掉。 */
    private val COMPILATION_TITLE_MARKERS = listOf(
        "合集", "大全", "排行榜", "教程", "速成", "指南", "串烧", "精选集", "分p", "点唱最多",
    )

    /** 单首 KTV 曲目一般不超过 15 分钟；更长的基本都是合辑/直播回放。 */
    private const val MAX_TRACK_DURATION_SEC = 15 * 60

    fun songId(bvid: String): String = "$PROVIDER_PREFIX$bvid"

    fun bvidOf(songId: String?): String? {
        if (songId == null || !songId.startsWith(PROVIDER_PREFIX)) return null
        return songId.removePrefix(PROVIDER_PREFIX).takeIf { it.isNotBlank() }
    }

    fun parseDuration(text: String?): Int? {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) return null
        val parts = value.split(":")
        if (parts.any { it.isEmpty() || !it.all(Char::isDigit) }) return null
        var seconds = 0L
        for (part in parts) seconds = seconds * 60 + part.toLong()
        if (seconds <= 0L || seconds > Int.MAX_VALUE) return null
        return seconds.toInt()
    }

    fun stripHtml(text: String): String = text
        .replace(TAG, "")
        .replace("&nbsp;", " ")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()

    fun parseSearch(json: String): List<Song> = runCatching {
        val root = JSONObject(json)
        if (root.optInt("code", -1) != 0) return emptyList()
        val result = root.optJSONObject("data")?.optJSONArray("result") ?: return emptyList()
        val songs = LinkedHashMap<String, Song>()
        for (i in 0 until result.length()) {
            val item = result.optJSONObject(i) ?: continue
            val type = item.optString("type")
            if (type.isNotEmpty() && type != "video") continue
            val bvid = item.optString("bvid").trim()
            if (bvid.isEmpty() || songs.containsKey(bvid)) continue
            val title = stripHtml(item.optString("title"))
            if (title.isEmpty()) continue
            val lowerTitle = title.lowercase()
            if (NOISE_TITLE_MARKERS.any { lowerTitle.contains(it) }) continue
            if (COMPILATION_TITLE_MARKERS.any { lowerTitle.contains(it) }) continue
            val duration = parseDuration(item.optString("duration"))
            if (duration == null || duration > MAX_TRACK_DURATION_SEC) continue
            val author = item.optString("author").trim().ifBlank { "B站" }
            val pic = item.optString("pic").trim().let { raw ->
                when {
                    raw.startsWith("//") -> "https:$raw"
                    raw.startsWith("http://") || raw.startsWith("https://") -> raw
                    else -> null
                }
            }
            songs[bvid] = Song(
                id = songId(bvid),
                title = title,
                artist = author,
                durationSec = duration,
                kind = MediaKind.VIDEO,
                mediaUrl = null,
                coverUrl = pic,
                license = LicenseInfo("在线视频 · 哔哩哔哩", "https://www.bilibili.com"),
                source = SongSource.ONLINE,
                sourceUrl = "https://www.bilibili.com/video/$bvid/",
                tags = listOf("在线", "B站"),
            )
        }
        songs.values.toList()
    }.getOrDefault(emptyList())

    fun parseViewCid(json: String): Long? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("code", -1) != 0) return null
        val data = root.optJSONObject("data") ?: return null
        val cid = data.optLong("cid", 0L)
        if (cid > 0L) return cid
        val pages: JSONArray? = data.optJSONArray("pages")
        pages?.optJSONObject(0)?.optLong("cid", 0L)?.takeIf { it > 0L }
    }.getOrNull()

    fun parseViewDuration(json: String): Int? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("code", -1) != 0) return null
        root.optJSONObject("data")?.optInt("duration", 0)?.takeIf { it > 0 }
    }.getOrNull()

    fun parsePlayUrl(json: String): String? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("code", -1) != 0) return null
        val durl = root.optJSONObject("data")?.optJSONArray("durl") ?: return null
        durl.optJSONObject(0)?.optString("url")?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun parseSuggest(json: String): List<String> = runCatching {
        val root = JSONObject(json)
        val tags = root.optJSONObject("result")?.optJSONArray("tag") ?: return emptyList()
        buildList {
            for (i in 0 until tags.length()) {
                val tag = tags.optJSONObject(i) ?: continue
                val value = tag.optString("value").ifBlank { tag.optString("term") }.trim()
                if (value.isNotEmpty() && value !in this) add(value)
            }
        }
    }.getOrDefault(emptyList())
}
