package com.boai.baktv.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

/**
 * 单音轨伴唱处理：对居中的人声做中置消除（L/R 各减去 0.85×中置），
 * 用于没有独立伴奏音轨的普通 MV/音频切换「原唱 / 伴唱（消音）」。
 */
class VocalSuppressProcessor : BaseAudioProcessor() {

    @Volatile
    var suppressed: Boolean = false

    private var pcm16Stereo: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        pcm16Stereo = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount == 2
        return inputAudioFormat
    }

    override fun isActive(): Boolean = true

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (!suppressed || !pcm16Stereo || remaining < 4) {
            val output = replaceOutputBuffer(remaining)
            if (remaining > 0) {
                val bytes = ByteArray(remaining)
                inputBuffer.get(bytes)
                output.put(bytes)
            }
            output.flip()
            return
        }
        val frames = remaining / 4
        val bytes = frames * 4
        val output = replaceOutputBuffer(bytes)
        for (i in 0 until frames) {
            val left = inputBuffer.getShort().toInt()
            val right = inputBuffer.getShort().toInt()
            val mid = (left + right) / 2
            val outLeft = (left - (mid * 0.85f).toInt()).coerceIn(-32768, 32767) * 6 / 5
            val outRight = (right - (mid * 0.85f).toInt()).coerceIn(-32768, 32767) * 6 / 5
            output.putShort(outLeft.coerceIn(-32768, 32767).toShort())
            output.putShort(outRight.coerceIn(-32768, 32767).toShort())
        }
        // 不是 2 字节对齐的尾巴直接忽略；PCM16 立体声输入不会出现半帧
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }
}
