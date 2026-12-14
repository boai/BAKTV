package com.boai.baktv.data.online

/**
 * 在线视频播放请求头。B 站 CDN 只接受浏览器 UA + 站内 Referer，
 * 用默认的 BAKTV UA 会直接 403；这里只在播放 B 站歌曲时附加，不影响 NAS/本地。
 */
object OnlineMediaHeaders {

    const val BROWSER_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    fun forRequest(url: String, songId: String?): Map<String, String> {
        val bvid = BilibiliParser.bvidOf(songId) ?: return emptyMap()
        return mapOf(
            "User-Agent" to BROWSER_UA,
            "Referer" to "https://www.bilibili.com/video/$bvid/",
        )
    }
}
