package com.boai.baktv.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpLocationTest {

    @Test
    fun `buildUrl 和 parse 能往返中文与空格路径`() {
        val url = SftpLocation.buildUrl("192.168.1.25", "/share/Data/Musics/新百娘子传奇 原声/MV")
        assertTrue(url.startsWith("sftp://192.168.1.25/share/Data/Musics/"))
        assertTrue(url.contains("%20"))
        val (host, path) = SftpLocation.parse(url)!!
        assertEquals("192.168.1.25", host)
        assertEquals("/share/Data/Musics/新百娘子传奇 原声/MV", path)
    }

    @Test
    fun `根目录与路径归一化处理`() {
        assertEquals("/", SftpLocation.normalizePath(""))
        assertEquals("/", SftpLocation.normalizePath("/"))
        assertEquals("/share/Musics/MV", SftpLocation.normalizePath("share//Musics/MV/"))
        assertEquals("sftp://nas/", SftpLocation.buildUrl("nas", "/"))
        assertEquals("sftp://nas/share", SftpLocation.buildUrl("nas", "/share/"))
        assertNull(SftpLocation.parse("http://nas/share"))
    }

    @Test
    fun `join 与 parentPath 逐级拼接`() {
        assertEquals("/share/Musics/MV", SftpLocation.join("/share/Musics", "MV"))
        assertEquals("/share", SftpLocation.join("/", "share"))
        assertEquals("/share/Musics", SftpLocation.parentPath("/share/Musics/MV"))
        assertEquals("/", SftpLocation.parentPath("/share"))
        assertNull(SftpLocation.parentPath("/"))
    }

    @Test
    fun `局域网 NAS 配置支持无 WebDAV 的地址与文件夹`() {
        val config = NasConfigFactory.createLocal(
            host = " 192.168.1.25 ",
            folderPath = "/share/CACHEDEV2_DATA/Data/Musics/MV",
            username = " boai ",
            password = "",
        ).getOrThrow()
        assertTrue(config.isSftp)
        assertTrue(config.configured)
        assertEquals("192.168.1.25", config.sftpHost)
        assertEquals("/share/CACHEDEV2_DATA/Data/Musics/MV", config.sftpPath)
        assertEquals("boai", config.username)
        assertEquals("192.168.1.25:/share/CACHEDEV2_DATA/Data/Musics/MV", config.displayHost())

        assertTrue(NasConfigFactory.createLocal("", "/share", "boai", "").isFailure)
        assertTrue(NasConfigFactory.createLocal("192.168.1.25", "", "boai", "").isFailure)
        assertTrue(NasConfigFactory.createLocal("192.168.1.25", "/share", "", "").isFailure)
    }

    @Test
    fun `NasFolder parentOf 支持 sftp 地址`() {
        assertEquals(
            "sftp://192.168.1.25/share/Musics",
            NasFolder.parentOf("sftp://192.168.1.25/share/Musics/MV"),
        )
        assertEquals(
            "sftp://192.168.1.25/",
            NasFolder.parentOf("sftp://192.168.1.25/share"),
        )
        assertNull(NasFolder.parentOf("sftp://192.168.1.25/"))
    }

    @Test
    fun `替换媒体扩展名为同名 lrc`() {
        val media = "sftp://192.168.1.25/share/Musics/500%E9%A6%96/0232.%E8%8E%AB%E5%8F%AB%E5%A7%90%E5%A7%90-%E9%A3%8E.mp3"
        val lrc = SftpLocation.siblingWithExtension(media, "lrc")
        assertEquals(
            "sftp://192.168.1.25/share/Musics/500%E9%A6%96/0232.%E8%8E%AB%E5%8F%AB%E5%A7%90%E5%A7%90-%E9%A3%8E.lrc",
            lrc,
        )
        assertEquals(
            "sftp://192.168.1.25/music/%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E6%99%B4%E5%A4%A9.lrc",
            SftpLocation.siblingWithExtension("sftp://192.168.1.25/music/周杰伦 - 晴天.flac", ".lrc"),
        )
        assertEquals(null, SftpLocation.siblingWithExtension("http://192.168.1.10/a.mp3", "lrc"))
        assertEquals(null, SftpLocation.siblingWithExtension("sftp://192.168.1.25/music/.mp3", "lrc"))
    }
}
