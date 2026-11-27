package com.boai.baktv.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadValidatorTest {

    @Test
    fun `扩展名与路径安全`() {
        assertTrue(UploadValidator.allowed("a.mp3"))
        assertTrue(UploadValidator.allowed("VIDEO.MP4"))
        assertTrue(UploadValidator.allowed("歌词.lrc"))
        assertFalse(UploadValidator.allowed("a.exe"))
        assertFalse(UploadValidator.allowed("../a.mp3"))
        assertFalse(UploadValidator.allowed("a/b.mp3"))
        assertEquals("a.mp3", UploadValidator.safeStoredName("../../a.mp3"))
    }
}
