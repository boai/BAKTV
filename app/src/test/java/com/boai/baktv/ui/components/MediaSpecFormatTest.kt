package com.boai.baktv.ui.components

import com.boai.baktv.data.model.MediaSpec
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaSpecFormatTest {

    @Test
    fun `视频规格显示分辨率帧率与音频码率位深`() {
        val spec = MediaSpec(
            audioCodec = "AAC",
            audioBitrateKbps = 192,
            sampleRateHz = 48000,
            bitDepth = 24,
            channels = 2,
            videoCodec = "H.264",
            width = 1920,
            height = 1080,
            frameRate = 24f,
        )
        assertEquals("1080P 24fps · 192kbps 24bit", formatMediaSpecCompact(spec))
        assertEquals("H.264 1080P 24fps · AAC 192kbps 48kHz 24bit 2ch", formatMediaSpec(spec))
    }

    @Test
    fun `音频没有码率时显示采样率与位深`() {
        val spec = MediaSpec(audioCodec = "PCM 合成", sampleRateHz = 22050, bitDepth = 16, channels = 2)
        assertEquals("22.1kHz 16bit", formatMediaSpecCompact(spec))
    }

    @Test
    fun `分辨率与帧率格式化`() {
        assertEquals("4K", resolutionLabel(3840, 2160))
        assertEquals("1080P", resolutionLabel(1920, 1080))
        assertEquals("720P", resolutionLabel(1280, 720))
        assertEquals("23.976fps", formatFrameRate(23.976f))
        assertEquals("24fps", formatFrameRate(24.0f))
        assertEquals("44.1kHz", formatSampleRate(44100))
        assertEquals("48kHz", formatSampleRate(48000))
    }
}
