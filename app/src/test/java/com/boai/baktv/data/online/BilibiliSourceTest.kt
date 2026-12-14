package com.boai.baktv.data.online

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BilibiliSourceTest {

    private lateinit var server: MockWebServer
    private val sleeps = mutableListOf<Long>()

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun source(): BilibiliSource {
        val base = server.url("/").toString().trimEnd('/')
        return BilibiliSource(
            client = OkHttpClient(),
            baseUrl = base,
            suggestUrl = base,
            io = Dispatchers.Unconfined,
            sleep = { sleeps += it },
        )
    }

    private fun spiJson() = """{"code":0,"data":{"b_3":"B3TEST","b_4":"B4TEST"}}"""

    private fun searchJson(title: String = "晴天") =
        """{"code":0,"data":{"result":[{"type":"video","bvid":"BV1zZ4y1P78r","title":"<em class=\"keyword\">周杰伦</em>《晴天》KTV","author":"曾庆波","duration":"4:56","pic":"//i1.hdslb.com/a.jpg"}]}}"""

    @Test
    fun `拼音查询先经过联想转中文再搜索并带 cookie`() = runTest {
        server.enqueue(MockResponse().setBody(spiJson()))
        server.enqueue(MockResponse().setBody("""{"code":0,"result":{"tag":[{"value":"擎天柱"},{"value":"晴天"}]}}"""))
        server.enqueue(MockResponse().setBody(searchJson()))

        val result = source().search("qingtian")

        val outcome = result.getOrThrow()
        assertEquals("晴天 KTV", outcome.keyword)
        assertEquals(1, outcome.songs.size)
        assertEquals("bili:BV1zZ4y1P78r", outcome.songs[0].id)

        val spi = server.takeRequest()
        assertEquals("/x/frontend/finger/spi", spi.requestUrl?.encodedPath)
        val suggest = server.takeRequest()
        assertEquals("/main/suggest", suggest.requestUrl?.encodedPath)
        assertEquals("qingtian", suggest.requestUrl?.queryParameter("term"))
        val search = server.takeRequest()
        assertEquals("/x/web-interface/search/type", search.requestUrl?.encodedPath)
        assertEquals("video", search.requestUrl?.queryParameter("search_type"))
        assertEquals("晴天 KTV", search.requestUrl?.queryParameter("keyword"))
        assertTrue(search.getHeader("User-Agent")!!.contains("Mozilla"))
        assertTrue(search.getHeader("Cookie")!!.contains("buvid3=B3TEST"))
        assertEquals("https://search.bilibili.com/", search.getHeader("Referer"))
    }

    @Test
    fun `搜索遇到 412 时退避重试`() = runTest {
        server.enqueue(MockResponse().setBody(spiJson()))
        server.enqueue(MockResponse().setResponseCode(412).setBody("blocked"))
        server.enqueue(MockResponse().setBody(searchJson()))

        val result = source().search("晴天")

        assertTrue(result.isSuccess)
        assertEquals("晴天 KTV", result.getOrThrow().keyword)
        server.takeRequest() // spi
        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("/x/web-interface/search/type", first.requestUrl?.encodedPath)
        assertEquals("/x/web-interface/search/type", second.requestUrl?.encodedPath)
        assertEquals("晴天 KTV", second.requestUrl?.queryParameter("keyword"))
        assertTrue(sleeps.isNotEmpty())
    }

    @Test
    fun `412 重试后仍失败返回失败结果`() = runTest {
        server.enqueue(MockResponse().setBody(spiJson()))
        repeat(3) { server.enqueue(MockResponse().setResponseCode(412).setBody("blocked")) }

        val result = source().search("晴天")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("412"))
    }

    @Test
    fun `搜索响应业务错误码返回失败`() = runTest {
        server.enqueue(MockResponse().setBody(spiJson()))
        server.enqueue(MockResponse().setBody("""{"code":-400,"message":"请求错误"}"""))

        val result = source().search("晴天")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("请求错误"))
    }

    @Test
    fun `空白或点歌编号查询直接失败不发请求`() = runTest {
        val result = source().search("")
        assertTrue(result.isFailure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `resolve 依次查询 view 与 playurl 并补上媒体地址`() = runTest {
        server.enqueue(MockResponse().setBody("""{"code":0,"data":{"cid":1458856656,"duration":296}}"""))
        server.enqueue(MockResponse().setBody("""{"code":0,"data":{"quality":64,"durl":[{"url":"https://upos.bilivideo.com/v.mp4"}]}}"""))
        val song = Song(
            id = "bili:BV1zZ4y1P78r",
            title = "周杰伦《晴天》KTV",
            artist = "曾庆波",
            source = SongSource.ONLINE,
            kind = MediaKind.VIDEO,
            durationSec = null,
        )

        val resolved = source().resolve(song).getOrThrow()

        assertEquals("https://upos.bilivideo.com/v.mp4", resolved.mediaUrl)
        assertEquals(296, resolved.durationSec)
        assertEquals(song.id, resolved.id)
        assertEquals(song.title, resolved.title)
        val view = server.takeRequest()
        assertEquals("/x/web-interface/view", view.requestUrl?.encodedPath)
        assertEquals("BV1zZ4y1P78r", view.requestUrl?.queryParameter("bvid"))
        val play = server.takeRequest()
        assertEquals("/x/player/playurl", play.requestUrl?.encodedPath)
        assertEquals("BV1zZ4y1P78r", play.requestUrl?.queryParameter("bvid"))
        assertEquals("1458856656", play.requestUrl?.queryParameter("cid"))
        assertEquals("64", play.requestUrl?.queryParameter("qn"))
        assertEquals("https://www.bilibili.com/video/BV1zZ4y1P78r/", play.getHeader("Referer"))
    }

    @Test
    fun `resolve 遇到非 B 站 id 或拿不到播放流返回失败`() = runTest {
        val notBili = Song(id = "ia:abc", title = "x", artist = "y", source = SongSource.ONLINE)
        assertTrue(source().resolve(notBili).isFailure)

        server.enqueue(MockResponse().setBody("""{"code":0,"data":{"cid":1,"duration":10}}"""))
        server.enqueue(MockResponse().setBody("""{"code":0,"data":{"durl":[]}}"""))
        val bili = Song(id = "bili:BV1zZ4y1P78r", title = "x", artist = "y", source = SongSource.ONLINE, kind = MediaKind.VIDEO)
        val failure = source().resolve(bili)
        assertTrue(failure.isFailure)
        assertNotNull(failure.exceptionOrNull())
    }
}
