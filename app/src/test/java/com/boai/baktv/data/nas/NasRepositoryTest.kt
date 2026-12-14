package com.boai.baktv.data.nas

import com.boai.baktv.data.settings.NasSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.URLEncoder

class NasRepositoryTest {

    private lateinit var server: MockWebServer

    private class FakeNasSettings : NasSettings {
        val config = MutableStateFlow(NasConfig())
        override val nasConfig: Flow<NasConfig> = config
        override suspend fun setNasConfig(config: NasConfig) {
            this.config.value = config
        }
    }

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun entry(href: String, name: String, dir: Boolean, size: Long = 0): String {
        val type = if (dir) "<d:collection/>" else ""
        return "<d:response><d:href>$href</d:href><d:propstat><d:prop>" +
            "<d:displayname>$name</d:displayname><d:resourcetype>$type</d:resourcetype>" +
            "<d:getcontentlength>$size</d:getcontentlength>" +
            "</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"
    }

    private fun multistatus(vararg entries: String) =
        MockResponse().setResponseCode(207)
            .setHeader("Content-Type", "application/xml; charset=utf-8")
            .setBody("""<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:">${entries.joinToString("")}</d:multistatus>""")

    @Test
    fun `扫描会递归进入子目录并配对同名 LRC`() = runTest {
        val subEncoded = URLEncoder.encode("子目录", "UTF-8")
        val rootResponse = multistatus(
            entry("/dav/", "dav", true),
            entry("/dav/$subEncoded/", "子目录", true),
            entry("/dav/%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E6%99%B4%E5%A4%A9.wav", "周杰伦 - 晴天.wav", false, 100),
            entry("/dav/%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E6%99%B4%E5%A4%A9.lrc", "周杰伦 - 晴天.lrc", false, 10),
        )
        val subResponse = multistatus(
            entry("/dav/$subEncoded/", "子目录", true),
            entry("/dav/$subEncoded/%E5%88%98%E5%BE%B7%E5%8D%8E%20-%20%E5%BF%98%E6%83%85%E6%B0%B4.wav", "刘德华 - 忘情水.wav", false, 200),
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return if (path.contains(subEncoded, ignoreCase = true)) subResponse else rootResponse
            }
        }
        val settings = FakeNasSettings()
        val config = NasConfig(baseUrl = server.url("/dav/").toString(), username = "u", password = "p")
        settings.config.value = config
        val repo = NasRepository(
            settings = settings,
            dav = WebDavClient(OkHttpClient()),
            json = Json { ignoreUnknownKeys = true },
            indexFile = File.createTempFile("nas-index", ".json").apply { delete() },
            io = Dispatchers.Unconfined,
        )

        val result = repo.scan(config)

        assertTrue(result.isSuccess)
        val titles = repo.songs.value.map { "${it.artist} - ${it.title}" }.toSet()
        assertEquals(setOf("周杰伦 - 晴天", "刘德华 - 忘情水"), titles)
        val sunny = repo.songs.value.first { it.title == "晴天" }
        assertTrue(sunny.lrcUrl!!.endsWith(".lrc"))
    }

    @Test
    fun `listFolders 能列出子目录并过滤文件与自身`() = runTest {
        val subEncoded = URLEncoder.encode("子目录", "UTF-8")
        val rootResponse = multistatus(
            entry("/music/", "music", true),
            entry("/music/MV/", "MV", true),
            entry("/music/$subEncoded/", "子目录", true),
            entry("/music/song.mp4", "song.mp4", false, 100),
            entry("/music/.hidden/", ".hidden", true),
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = rootResponse
        }
        val repo = NasRepository(
            settings = FakeNasSettings(),
            dav = WebDavClient(OkHttpClient()),
            json = Json { ignoreUnknownKeys = true },
            indexFile = File.createTempFile("nas-index", ".json").apply { delete() },
            io = Dispatchers.Unconfined,
        )

        val folders = repo.listFolders(
            baseUrl = server.url("/music/").toString(),
            username = "u",
            password = "p",
            folderUrl = server.url("/music/").toString(),
        ).getOrThrow()

        assertEquals(listOf("MV", "子目录"), folders.map { it.name })
        assertTrue(folders.all { it.isDirectory })
        val request = server.takeRequest()
        assertTrue(request.path!!.startsWith("/music/"))
        assertEquals("Basic " + java.util.Base64.getEncoder().encodeToString("u:p".toByteArray()), request.getHeader("Authorization"))
    }
}
