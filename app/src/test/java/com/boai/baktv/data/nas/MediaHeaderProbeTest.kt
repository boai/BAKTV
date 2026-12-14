package com.boai.baktv.data.nas

import com.boai.baktv.data.model.MediaSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaHeaderProbeTest {

    private fun readerOf(bytes: ByteArray) = ByteRangeReader { offset, length ->
        if (offset < 0 || offset >= bytes.size) {
            ByteArray(0)
        } else {
            val end = minOf(bytes.size.toLong(), offset + length).toInt()
            bytes.copyOfRange(offset.toInt(), end)
        }
    }

    private fun hex(value: String): ByteArray =
        value.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun putBe32(bytes: ByteArray, offset: Int, value: Long) {
        bytes[offset] = ((value ushr 24) and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        bytes[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 3] = (value and 0xFF).toByte()
    }

    private fun putLe32(bytes: ByteArray, offset: Int, value: Long) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        bytes[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun putLe16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    @Test
    fun `FLAC 读取 STREAMINFO 得到精确时长与规格`() {
        // 真实 NAS 文件头：2:21.6 的 16bit 44.1kHz 立体声 FLAC
        val head = hex(
            "664c61430000002212001200000245003c650ac442f0005f48d00437ee9f044853e498cc17268111c504040000258340",
        )
        val probed = MediaHeaderProbe.probe("刀郎-画皮.flac", 10_000_000L, readerOf(head))!!
        assertEquals(141, probed.durationSec)
        assertEquals(
            MediaSpec(audioCodec = "FLAC", sampleRateHz = 44100, bitDepth = 16, channels = 2),
            probed.spec,
        )
    }

    @Test
    fun `24bit 96kHz FLAC 得到 Hi-Res 规格并按秒取整`() {
        val bytes = ByteArray(42)
        "fLaC".toByteArray().copyInto(bytes, 0)
        bytes[7] = 34
        val d = 8
        // sampleRate = 96000, channels = 2, bits = 24, totalSamples = 96000 * 245
        val sr = 96000
        bytes[d + 10] = ((sr ushr 12) and 0xFF).toByte()
        bytes[d + 11] = ((sr ushr 4) and 0xFF).toByte()
        bytes[d + 12] = (((sr and 0x0F) shl 4) or ((2 - 1) shl 1) or ((24 - 1) ushr 4)).toByte()
        bytes[d + 13] = ((((24 - 1) and 0x0F) shl 4) or 0).toByte()
        putBe32(bytes, d + 14, 96_000L * 245L)
        val probed = MediaHeaderProbe.probe("hi-res.flac", bytes.size.toLong(), readerOf(bytes))!!
        assertEquals(245, probed.durationSec)
        assertEquals(
            MediaSpec(audioCodec = "FLAC", sampleRateHz = 96000, bitDepth = 24, channels = 2),
            probed.spec,
        )
    }

    @Test
    fun `FLAC 前有 ID3v2 标签时跳过标签再读取`() {
        val flac = hex(
            "664c61430000002212001200000245003c650ac442f0005f48d00437ee9f044853e498cc17268111c504040000258340",
        )
        val id3 = ByteArray(15)
        "ID3".toByteArray().copyInto(id3, 0)
        id3[3] = 3
        id3[9] = 5
        val bytes = id3 + flac
        val probed = MediaHeaderProbe.probe("tagged.flac", bytes.size.toLong(), readerOf(bytes))!!
        assertEquals(141, probed.durationSec)
    }

    @Test
    fun `MP3 读取 Xing 帧数得到时长与平均码率`() {
        val id3Size = 10
        val audioStart = 10 + id3Size
        val frameLen = 417
        val bytes = ByteArray(audioStart + frameLen * 2)
        "ID3".toByteArray().copyInto(bytes, 0)
        bytes[3] = 3
        bytes[9] = id3Size.toByte()
        // MPEG1 Layer3 128kbps 44.1kHz 立体声
        val frame = audioStart
        bytes[frame] = 0xFF.toByte()
        bytes[frame + 1] = 0xFB.toByte()
        bytes[frame + 2] = 0x90.toByte()
        bytes[frame + 3] = 0x00
        // Xing 位于 frame + 4 + 32
        val xing = frame + 36
        "Xing".toByteArray().copyInto(bytes, xing)
        putBe32(bytes, xing + 4, 1)
        putBe32(bytes, xing + 8, 2000)
        // 下一帧头，供连续帧校验
        val next = frame + frameLen
        bytes[next] = 0xFF.toByte()
        bytes[next + 1] = 0xFB.toByte()
        bytes[next + 2] = 0x90.toByte()
        bytes[next + 3] = 0x00
        val duration = 2000 * 1152 / 44100
        val fileSize = audioStart + 128_000L * duration / 8
        val probed = MediaHeaderProbe.probe("test.mp3", fileSize, readerOf(bytes))!!
        assertEquals(duration, probed.durationSec)
        assertEquals(
            MediaSpec(
                audioCodec = "MP3",
                audioBitrateKbps = 128,
                sampleRateHz = 44100,
                bitDepth = 16,
                channels = 2,
            ),
            probed.spec,
        )
    }

    @Test
    fun `MP3 无 Xing 头时按 CBR 码率与文件大小估算时长`() {
        val id3Size = 10
        val audioStart = 10 + id3Size
        val frameLen = 417
        val bytes = ByteArray(audioStart + frameLen)
        "ID3".toByteArray().copyInto(bytes, 0)
        bytes[3] = 3
        bytes[9] = id3Size.toByte()
        val frame = audioStart
        bytes[frame] = 0xFF.toByte()
        bytes[frame + 1] = 0xFB.toByte()
        bytes[frame + 2] = 0x90.toByte()
        bytes[frame + 3] = 0x00
        val fileSize = audioStart + 1_280_000L // 128kbps 下正好 80 秒
        val probed = MediaHeaderProbe.probe("cbr.mp3", fileSize, readerOf(bytes))!!
        assertEquals(80, probed.durationSec)
        assertEquals("MP3", probed.spec?.audioCodec)
        assertEquals(128, probed.spec?.audioBitrateKbps)
    }

    @Test
    fun `MP4 读取 moov mvhd 得到视频时长`() {
        val ftyp = ByteArray(32)
        putBe32(ftyp, 0, 32)
        "ftyp".toByteArray().copyInto(ftyp, 4)
        val mvhdBody = ByteArray(100)
        // version 0 flags 0, creation/modification 0, timescale = 1000, duration = 256410
        putBe32(mvhdBody, 12, 1000)
        putBe32(mvhdBody, 16, 256_410)
        val moovSize = 8 + 8 + mvhdBody.size
        val moovHeader = ByteArray(8)
        putBe32(moovHeader, 0, moovSize.toLong())
        "moov".toByteArray().copyInto(moovHeader, 4)
        val mvhdHeader = ByteArray(8)
        putBe32(mvhdHeader, 0, (8 + mvhdBody.size).toLong())
        "mvhd".toByteArray().copyInto(mvhdHeader, 4)
        val bytes = ftyp + moovHeader + mvhdHeader + mvhdBody
        val probed = MediaHeaderProbe.probe("mv.mp4", bytes.size.toLong() + 10_000_000L, readerOf(bytes))!!
        assertEquals(256, probed.durationSec)
        assertNull(probed.spec)
    }

    @Test
    fun `WAV 根据 data 大小与 byteRate 计算时长`() {
        val bytes = ByteArray(44)
        "RIFF".toByteArray().copyInto(bytes, 0)
        "WAVE".toByteArray().copyInto(bytes, 8)
        "fmt ".toByteArray().copyInto(bytes, 12)
        putLe32(bytes, 16, 16)
        putLe16(bytes, 20, 1)
        putLe16(bytes, 22, 2)
        putLe32(bytes, 24, 44100)
        putLe32(bytes, 28, 176_400)
        putLe16(bytes, 32, 4)
        putLe16(bytes, 34, 16)
        "data".toByteArray().copyInto(bytes, 36)
        putLe32(bytes, 40, 176_400L * 12)
        val probed = MediaHeaderProbe.probe("track.wav", 2_117_000L, readerOf(bytes))!!
        assertEquals(12, probed.durationSec)
        assertEquals(
            MediaSpec(
                audioCodec = "PCM",
                audioBitrateKbps = 1411,
                sampleRateHz = 44100,
                bitDepth = 16,
                channels = 2,
            ),
            probed.spec,
        )
    }

    @Test
    fun `未知格式或损坏文件返回 null`() {
        assertNull(MediaHeaderProbe.probe("song.ogg", 1000L, readerOf(ByteArray(100))))
        assertNull(MediaHeaderProbe.probe("broken.flac", 1000L, readerOf(ByteArray(10))))
        assertNull(MediaHeaderProbe.probe("broken.mp3", 1000L, readerOf(ByteArray(100))))
    }
}
