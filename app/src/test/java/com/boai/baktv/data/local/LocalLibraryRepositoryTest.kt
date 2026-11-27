package com.boai.baktv.data.local

import com.boai.baktv.data.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LocalLibraryRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private class FakeReader(private val info: MediaInfo? = MediaInfo(120, null, null)) : MediaMetadataReader {
        override fun read(file: File): MediaInfo? = info
    }

    private fun tempDir(): File = Files.createTempDirectory("baktv-local").toFile()

    private fun tempMedia(ext: String): File =
        File.createTempFile("upload", ext).apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

    @Test
    fun `上传后可重载、删除清理文件`() = runTest {
        val dir = tempDir()
        val repo = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        val media = tempMedia(".mp3")

        val song = repo.addUpload(
            mediaTemp = media,
            originalName = "周杰伦 - 晴天.mp3",
            title = null,
            artist = null,
            lrcText = "[00:00.00]测试歌词",
            lrcName = "晴天.lrc",
        )

        assertEquals("晴天", song.title)
        assertEquals("周杰伦", song.artist)
        assertEquals(MediaKind.AUDIO, song.kind)
        assertEquals("[00:00.00]测试歌词", song.lrc)
        assertEquals(120, song.durationSec)
        assertFalse("临时文件应被移走", media.exists())
        val stored = File(dir, File(song.localPath!!).name)
        assertTrue(stored.exists())
        assertTrue(repo.totalBytes() > 0)

        val reloaded = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        reloaded.load()
        assertEquals(1, reloaded.songs.value.size)
        assertEquals("晴天", reloaded.songs.value.first().title)

        reloaded.delete(song.id)
        assertFalse(stored.exists())
        assertTrue(reloaded.songs.value.isEmpty())
    }

    @Test
    fun `显式标题歌手优先且视频识别为 MV`() = runTest {
        val dir = tempDir()
        val repo = LocalLibraryRepository(dir, FakeReader(MediaInfo(300, "内嵌标题", "内嵌歌手")), json, Dispatchers.Unconfined)
        val song = repo.addUpload(
            mediaTemp = tempMedia(".mp4"),
            originalName = "whatever.mp4",
            title = "我的 MV",
            artist = "我的歌手",
            lrcText = null,
            lrcName = null,
        )
        assertEquals("我的 MV", song.title)
        assertEquals("我的歌手", song.artist)
        assertEquals(MediaKind.VIDEO, song.kind)
    }

    @Test
    fun `加载时清理缺失文件`() = runTest {
        val dir = tempDir()
        val repo = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        val song = repo.addUpload(tempMedia(".mp3"), "A - B.mp3", null, null, null, null)
        File(dir, File(song.localPath!!).name).delete()

        val reloaded = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        reloaded.load()
        assertTrue(reloaded.songs.value.isEmpty())
    }

    @Test
    fun `不支持扩展名会拒绝`() = runTest {
        val dir = tempDir()
        val repo = LocalLibraryRepository(dir, FakeReader(), json, Dispatchers.Unconfined)
        val bad = tempMedia(".exe")
        var failed = false
        try {
            repo.addUpload(bad, "bad.exe", null, null, null, null)
        } catch (e: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }
}
