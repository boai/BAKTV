package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class HttpCatalogRemoteTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun body(version: Int): String = json.encodeToString(
        Catalog(
            version = version,
            songs = listOf(
                Song(
                    id = "o-$version",
                    title = "在线 $version",
                    artist = "测试",
                    source = SongSource.ONLINE,
                )
            ),
        )
    )

    @Test
    fun `多个镜像时选择版本最高的响应`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body(1)))
        server.enqueue(MockResponse().setResponseCode(200).setBody(body(5)))
        server.start()
        try {
            val remote = HttpCatalogRemote(OkHttpClient(), json)
            val result = remote.fetchBest(
                listOf(server.url("/a").toString(), server.url("/b").toString())
            )
            assertEquals(5, result.version)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `全部失败时抛出异常`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(500))
        server.start()
        try {
            val remote = HttpCatalogRemote(OkHttpClient(), json)
            assertThrows(IOException::class.java) {
                kotlinx.coroutines.runBlocking {
                    remote.fetchBest(listOf(server.url("/fail").toString()))
                }
            }
        } finally {
            server.shutdown()
        }
    }
}
