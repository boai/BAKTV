package com.boai.baktv.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NasFolderTest {

    @Test
    fun `parentOf 逐级向上并保留前导路径`() {
        assertEquals(
            "http://192.168.1.25:5005/music",
            NasFolder.parentOf("http://192.168.1.25:5005/music/MV"),
        )
        assertEquals(
            "http://192.168.1.25:5005/music",
            NasFolder.parentOf("http://192.168.1.25:5005/music/MV/"),
        )
        assertEquals(
            "http://192.168.1.25:5005",
            NasFolder.parentOf("http://192.168.1.25:5005/music"),
        )
        val encoded = NasFolder.parentOf("http://nas:5005/music/%E5%AD%90%E7%9B%AE%E5%BD%95")
        assertEquals("http://nas:5005/music", encoded)
        assertNull(NasFolder.parentOf("http://192.168.1.25:5005"))
        assertNull(NasFolder.parentOf("http://192.168.1.25:5005/"))
    }

    @Test
    fun `filterFolders 去掉自身、文件与隐藏目录并排序`() {
        val current = "http://nas:5005/music/"
        val entries = listOf(
            DavEntry("http://nas:5005/music/", "music", isDirectory = true),
            DavEntry("http://nas:5005/music/B", "B", isDirectory = true),
            DavEntry("http://nas:5005/music/a", "a", isDirectory = true),
            DavEntry("http://nas:5005/music/song.mp4", "song.mp4", isDirectory = false, size = 10),
            DavEntry("http://nas:5005/music/.hidden", ".hidden", isDirectory = true),
            DavEntry("http://nas:5005/music/@Recycle", "@Recycle", isDirectory = true),
            DavEntry("http://nas:5005/music/#recycle", "#recycle", isDirectory = true),
        )

        val folders = NasFolder.filterFolders(entries, current)

        assertEquals(listOf("a", "B"), folders.map { it.name })
        assertTrue(folders.all { it.isDirectory })
    }
}
