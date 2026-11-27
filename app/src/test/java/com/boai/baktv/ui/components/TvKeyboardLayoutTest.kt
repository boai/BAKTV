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
}
