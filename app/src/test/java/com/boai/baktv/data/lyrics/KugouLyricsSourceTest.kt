package com.boai.baktv.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class KugouLyricsSourceTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun source() = KugouLyricsSource(
        client = OkHttpClient(),
        searchBase = server.url("/").toString(),
        lyricSearchBase = server.url("/").toString(),
        lyricDownloadBase = server.url("/").toString(),
        io = Dispatchers.Unconfined,
    )

    private fun searchJson(vararg items: String) =
        """{"status":1,"data":{"info":[${items.joinToString(",")}]}}"""

    private fun item(song: String, singer: String, hash: String, duration: Int) =
        """{"filename":"$singer - $song","singername":"$singer","songname":"$song","hash":"$hash","duration":$duration}"""

    @Test
    fun `按歌名歌手时长选中正确版本并解码同步歌词`() = runTest {
        val lrc = "﻿[ar:欣宝儿]\r\n[00:22.55]还没等到高山上的雪融化\r\n[00:26.53]我就等不及要出发"
        val encoded = Base64.getEncoder().encodeToString(lrc.toByteArray(Charsets.UTF_8))
        val requests = mutableListOf<RecordedRequest>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return when (request.requestUrl?.encodedPath) {
                    "/api/v3/search/song" -> MockResponse().setBody(
                        searchJson(
                            item("我是你的格桑花 (DJ版)", "欣宝儿", "dj", 212),
                            item("我是你的格桑花", "欣宝儿", "h1", 312),
                        ),
                    )
                    "/search" -> MockResponse().setBody(
                        """{"candidates":[{"id":"1","accesskey":"key","duration":312000}]}""",
                    )
                    "/download" -> MockResponse().setBody("""{"status":200,"content":"$encoded"}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val result = source().syncedLyrics("我是你的格桑花", "欣宝儿", 312)

        assertNotNull(result)
        assertTrue(result!!.contains("[00:22.55]还没等到高山上的雪融化"))
        assertEquals(3, requests.size)
        assertEquals("我是你的格桑花 欣宝儿", requests[0].requestUrl?.queryParameter("keyword"))
        assertEquals("h1", requests[1].requestUrl?.queryParameter("hash"))
        assertEquals("key", requests[2].requestUrl?.queryParameter("accesskey"))
    }

    @Test
    fun `歌名不匹配时不继续请求歌词`() = runTest {
        val paths = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                paths += request.requestUrl?.encodedPath.orEmpty()
                return MockResponse().setBody(
                    searchJson(item("别的歌", "别的歌手", "other", 312)),
                )
            }
        }

        val result = source().syncedLyrics("我是你的格桑花", "欣宝儿", 312)

        assertNull(result)
        assertTrue(paths.isNotEmpty())
        assertTrue(paths.all { it == "/api/v3/search/song" })
    }

    @Test
    fun `下载内容没有时间戳时返回 null`() = runTest {
        val encoded = Base64.getEncoder().encodeToString("纯文本歌词".toByteArray(Charsets.UTF_8))
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl?.encodedPath) {
                "/api/v3/search/song" -> MockResponse().setBody(
                    searchJson(item("我是你的格桑花", "欣宝儿", "h1", 312)),
                )
                "/search" -> MockResponse().setBody(
                    """{"candidates":[{"id":"1","accesskey":"key","duration":312000}]}""",
                )
                "/download" -> MockResponse().setBody("""{"status":200,"content":"$encoded"}""")
                else -> MockResponse().setResponseCode(404)
            }
        }

        assertNull(source().syncedLyrics("我是你的格桑花", "欣宝儿", 312))
    }
}
