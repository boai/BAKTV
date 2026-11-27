package com.boai.baktv.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.net.URLEncoder
import java.nio.file.Files

class UploadServerTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private class FakeReader : MediaMetadataReader {
        override fun read(file: File): MediaInfo = MediaInfo(3, null, null)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    @Test
    fun `令牌校验、上传中文元数据、列表与删除`() {
        val dir = Files.createTempDirectory("baktv-upload").toFile()
        val library = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        runBlocking { library.load() }

        val preferredPort = ServerSocket(0).use { it.localPort }
        val server = UploadServer(library, null, preferredPort, token = "TEST")
        val port = server.start()
        val client = OkHttpClient()
        val base = "http://127.0.0.1:$port"

        try {
            client.newCall(Request.Builder().url("$base/u/BAD").build()).execute().use {
                assertEquals(403, it.code)
            }
            client.newCall(Request.Builder().url("$base/u/TEST").build()).execute().use {
                assertEquals(200, it.code)
                assertTrue(it.body?.string()?.contains("BAKTV") == true)
            }

            val lrcText = "[00:00.00]测试第一行\n"
            val lrcBase64 = java.util.Base64.getEncoder()
                .encodeToString(lrcText.toByteArray(charset("GBK")))
            val meta = "mediaName=${encode("测试歌手 - 测试曲.wav")}" +
                "&title=${encode("测试曲")}" +
                "&artist=${encode("测试歌手")}" +
                "&lrcName=${encode("测试曲.lrc")}" +
                "&lrcBase64=${encode(lrcBase64)}"
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("meta", meta)
                .addFormDataPart(
                    "media",
                    "测试歌手 - 测试曲.wav",
                    byteArrayOf(0, 1, 2, 3).toRequestBody("audio/wav".toMediaType()),
                )
                .build()

            val uploadJson = client.newCall(
                Request.Builder().url("$base/u/TEST/upload").post(multipart).build(),
            ).execute().use { response ->
                assertEquals(200, response.code)
                JSONObject(response.body!!.string())
            }
            assertEquals("测试曲", uploadJson.getString("title"))
            assertEquals("测试歌手", uploadJson.getString("artist"))
            assertEquals(1, library.songs.value.size)
            assertEquals("[00:00.00]测试第一行", library.songs.value.first().lrc)

            val listJson = client.newCall(
                Request.Builder().url("$base/u/TEST/list").build(),
            ).execute().use { response ->
                assertEquals(200, response.code)
                JSONObject(response.body!!.string())
            }
            assertEquals(1, listJson.getJSONArray("songs").length())

            val deleteBody = FormBody.Builder().add("id", uploadJson.getString("id")).build()
            client.newCall(
                Request.Builder().url("$base/u/TEST/delete").post(deleteBody).build(),
            ).execute().use { response ->
                assertEquals(200, response.code)
            }
            assertTrue(library.songs.value.isEmpty())
        } finally {
            server.stop()
        }
    }
}
