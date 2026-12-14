package com.boai.baktv.ui.components

import com.boai.baktv.data.model.MediaSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityBadgeTest {

    @Test
    fun `24bit 音频显示 Hi-Res 专业标签`() {
        val badge = qualityBadge(MediaSpec(audioCodec = "FLAC", bitDepth = 24, sampleRateHz = 48000))
        assertEquals(QualityBadge("Hi-Res 24bit", QualityBadgeKind.HI_RES), badge)
    }

    @Test
    fun `高采样率也显示 Hi-Res`() {
        val badge = qualityBadge(MediaSpec(audioCodec = "FLAC", bitDepth = 16, sampleRateHz = 96000))
        assertEquals(QualityBadge("Hi-Res 96kHz", QualityBadgeKind.HI_RES), badge)
    }

    @Test
    fun `无损 16bit 显示编码标签，1080P 视频显示画质帧率标签`() {
        assertEquals(
            QualityBadge("FLAC", QualityBadgeKind.LOSSLESS),
            qualityBadge(MediaSpec(audioCodec = "FLAC", bitDepth = 16, sampleRateHz = 44100)),
        )
        assertEquals(
            QualityBadge("1080P 24fps", QualityBadgeKind.VIDEO),
            qualityBadge(MediaSpec(width = 1920, height = 1080, frameRate = 24f, audioCodec = "AAC", bitDepth = 16)),
        )
        assertNull(qualityBadge(MediaSpec(audioCodec = "AAC", bitDepth = 16, sampleRateHz = 44100)))
        assertNull(qualityBadge(null))
    }

    @Test
    fun `视频标签存在时紧凑规格不重复显示分辨率`() {
        val spec = MediaSpec(width = 1920, height = 1080, frameRate = 24f, audioCodec = "AAC", audioBitrateKbps = 192, bitDepth = 16)
        assertEquals("192kbps 16bit", formatMediaSpecCompact(spec, includeVideo = false))
        assertEquals("1080P 24fps · 192kbps 16bit", formatMediaSpecCompact(spec, includeVideo = true))
    }
}
