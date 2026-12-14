package com.boai.baktv.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineMediaHeadersTest {

    @Test
    fun `B 站在线歌曲请求带上浏览器 UA 和视频 Referer`() {
        val headers = OnlineMediaHeaders.forRequest(
            "https://upos-sz-estghw.bilivideo.com/v.mp4?k=1",
            "bili:BV1zZ4y1P78r",
        )
        assertEquals(OnlineMediaHeaders.BROWSER_UA, headers["User-Agent"])
        assertEquals("https://www.bilibili.com/video/BV1zZ4y1P78r/", headers["Referer"])
    }

    @Test
    fun `非 B 站歌曲不附加在线请求头`() {
        assertTrue(OnlineMediaHeaders.forRequest("https://example.com/a.mp3", "ia:abc").isEmpty())
        assertTrue(OnlineMediaHeaders.forRequest("http://192.168.1.65:8099/a.mp4", null).isEmpty())
        assertTrue(OnlineMediaHeaders.forRequest("http://192.168.1.65:8099/a.mp4", "nas:123").isEmpty())
    }
}
