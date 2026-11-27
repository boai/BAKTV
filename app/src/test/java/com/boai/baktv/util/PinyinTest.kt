package com.boai.baktv.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinyinTest {

    @Test
    fun `中文全拼与首字母`() {
        assertEquals("xxx", Pinyin.initials("小星星"))
        assertTrue(Pinyin.full("小星星").startsWith("xiaoxingxing"))
    }

    @Test
    fun `英文数字与标点`() {
        assertEquals("abc", Pinyin.initials("abc"))
        assertEquals("abc123", Pinyin.full("abc 123!"))
        assertEquals("ysys", Pinyin.initials("一闪 一闪！"))
    }
}
