package com.boai.baktv.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvKeyboardLayoutTest {

    @Test
    fun `包含完整字母与数字且无重复`() {
        val keys = TvKeyboardLayout.rows.flatten()
        val expected = ('A'..'Z').map { it.toString() } + ('0'..'9').map { it.toString() }
        assertTrue("缺少按键：${expected - keys.toSet()}", keys.containsAll(expected))
        assertTrue(keys.contains(TvKeyboardLayout.BACKSPACE))
        assertTrue(keys.contains(TvKeyboardLayout.SPACE))
        assertTrue(keys.contains(TvKeyboardLayout.CONFIRM))
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `URL 符号键包含地址所需字符且不重复`() {
        val symbols = TvKeyboardLayout.SYMBOL_KEYS
        val required = listOf(":", "/", ".", "-", "_", "@")
        assertTrue("缺少符号：${required - symbols.toSet()}", symbols.containsAll(required))
        assertEquals(symbols.size, symbols.toSet().size)
        val all = TvKeyboardLayout.rows.flatten() + symbols
        assertEquals(symbols.size, symbols.distinct().size)
        assertTrue("符号不应与主键盘重复", symbols.none { it in TvKeyboardLayout.rows.flatten() })
        assertEquals(all.size, all.toSet().size)
    }
}
