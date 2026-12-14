package com.boai.baktv.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VocalSuppressProcessorTest {

    private fun format() = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)

    private fun buffer(vararg samples: Short): ByteBuffer {
        val b = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { b.putShort(it) }
        b.flip()
        return b
    }

    @Test
    fun `未开启消音时原样透传`() {
        val p = VocalSuppressProcessor()
        p.configure(format())
        val input = buffer(1000, -1000, 2000, -2000)
        p.queueInput(input)
        val out = p.output
        val arr = ShortArray(out.remaining() / 2)
        out.asShortBuffer().get(arr)
        assertArrayEquals(shortArrayOf(1000, -1000, 2000, -2000), arr)
    }

    @Test
    fun `开启消音时削弱居中人声并保持左右输出为侧声道`() {
        val p = VocalSuppressProcessor()
        p.configure(format())
        p.suppressed = true
        val input = buffer(10000, 10000, 10000, 0)
        p.queueInput(input)
        val out = p.output
        val arr = ShortArray(out.remaining() / 2)
        out.asShortBuffer().get(arr)
        assertTrue(kotlin.math.abs(arr[0].toInt()) < 2000)
        assertTrue(arr[2].toInt() > 0)
        assertTrue(arr[3].toInt() < 0)
    }
}
