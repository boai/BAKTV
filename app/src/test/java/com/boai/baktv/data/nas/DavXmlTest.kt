package com.boai.baktv.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DavXmlTest {

    @Test
    fun `解析目录与媒体`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/music/</d:href>
                <d:propstat><d:prop><d:displayname>music</d:displayname><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>/music/%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E6%99%B4%E5%A4%A9.mp4</d:href>
                <d:propstat><d:prop><d:displayname>周杰伦 - 晴天.mp4</d:displayname><d:resourcetype/><d:getcontentlength>123</d:getcontentlength></d:prop></d:propstat>
              </d:response>
            </d:multistatus>
        """.trimIndent()
        val entries = DavXml.parse(xml, "http://nas:5005/music/")
        assertEquals(2, entries.size)
        assertTrue(entries[0].isDirectory)
        assertEquals("music", entries[0].name)
        assertFalse(entries[1].isDirectory)
        assertEquals("周杰伦 - 晴天.mp4", entries[1].name)
        assertEquals(123L, entries[1].size)
        assertTrue(entries[1].url.contains("%E6%99%B4%E5%A4%A9") || entries[1].url.contains("晴天"))
    }

    @Test
    fun `命名空间前缀不影响解析`() {
        val xml = """
            <D:multistatus xmlns:D="DAV:">
              <D:response><D:href>/m/a.mp3</D:href><D:propstat><D:prop>
              <D:resourcetype/><D:getcontentlength>9</D:getcontentlength>
              </D:prop></D:propstat></D:response>
            </D:multistatus>
        """.trimIndent()
        val entries = DavXml.parse(xml, "http://nas/m/")
        assertEquals(1, entries.size)
        assertEquals("a.mp3", entries[0].name)
    }
}
