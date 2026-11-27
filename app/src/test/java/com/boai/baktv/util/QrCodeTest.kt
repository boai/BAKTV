package com.boai.baktv.util

import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeTest {

    @Test
    fun `生成二维码矩阵`() {
        val matrix = QrCode.matrix("http://192.168.1.2:8686/u/ABCD", size = 256)
        assertTrue(matrix.width > 0)
        assertTrue(matrix.height > 0)
    }
}
