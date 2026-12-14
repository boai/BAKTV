package com.boai.baktv.data.nas

import com.boai.baktv.data.model.MediaSpec

/** 按偏移读取文件字节；返回实际读到的内容（可能短于请求），失败返回 null。 */
fun interface ByteRangeReader {
    fun read(offset: Long, length: Int): ByteArray?
}

/** 只读文件头/结构块解析出的媒体信息，避免为获取时长下载整个 NAS 文件。 */
data class ProbedMedia(
    val durationSec: Int? = null,
    val spec: MediaSpec? = null,
)

/**
 * 通过少量字节解析 NAS 媒体时长与基础规格。
 * 支持 FLAC、MP3、M4A/MP4/MOV、WAV；其余格式或不认识的文件返回 null。
 */
object MediaHeaderProbe {

    fun probe(
        fileName: String,
        fileSize: Long,
        reader: ByteRangeReader,
    ): ProbedMedia? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return runCatching {
            when (ext) {
                "flac" -> probeFlac(reader)
                "mp3" -> probeMp3(fileSize, reader)
                "m4a", "mp4", "mov" -> probeMp4(fileSize, reader)
                "wav" -> probeWav(reader)
                else -> null
            }
        }.getOrNull()?.let { probed ->
            val duration = probed.durationSec?.takeIf { it > 0 }
            val spec = probed.spec?.takeIf {
                it.audioCodec != null || it.videoCodec != null
            }
            if (duration == null && spec == null) null else ProbedMedia(duration, spec)
        }
    }

    private fun probeFlac(reader: ByteRangeReader): ProbedMedia? {
        var head = reader.read(0, 64) ?: return null
        val id3Size = id3v2Size(head)
        if (id3Size > 0) {
            head = reader.read(id3Size.toLong(), 64) ?: return null
        }
        if (head.size < 42 || !matches(head, 0, "fLaC")) return null
        val blockType = head[4].toInt() and 0x7F
        if (blockType != 0) return null
        val blockLength = ((head[5].toInt() and 0xFF) shl 16) or
            ((head[6].toInt() and 0xFF) shl 8) or
            (head[7].toInt() and 0xFF)
        if (blockLength < 34) return null
        val d = 8
        val sampleRate = ((head[d + 10].toInt() and 0xFF) shl 12) or
            ((head[d + 11].toInt() and 0xFF) shl 4) or
            ((head[d + 12].toInt() and 0xFF) ushr 4)
        val channels = ((head[d + 12].toInt() ushr 1) and 0x07) + 1
        val bitDepth = (((head[d + 12].toInt() and 0x01) shl 4) or
            ((head[d + 13].toInt() and 0xFF) ushr 4)) + 1
        val totalSamples = ((head[d + 13].toLong() and 0x0FL) shl 32) or
            ((head[d + 14].toLong() and 0xFFL) shl 24) or
            ((head[d + 15].toLong() and 0xFFL) shl 16) or
            ((head[d + 16].toLong() and 0xFFL) shl 8) or
            (head[d + 17].toLong() and 0xFFL)
        if (sampleRate <= 0 || totalSamples <= 0L) return null
        val durationSec = (totalSamples / sampleRate).toInt()
        val spec = MediaSpec(
            audioCodec = "FLAC",
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            channels = channels,
        )
        return ProbedMedia(durationSec, spec)
    }

    private fun probeMp3(fileSize: Long, reader: ByteRangeReader): ProbedMedia? {
        // 一次读 32KB 覆盖常见大小的 ID3v2 标签（含封面）与首个 MPEG 帧
        val head = reader.read(0, 32 * 1024) ?: return null
        val id3 = id3v2Size(head).takeIf { it > 0 } ?: 0
        val audioStart = id3.toLong()
        if (fileSize > 0L && audioStart >= fileSize) return null
        val window: ByteArray
        val base: Int
        if (id3 == 0 || id3 + 1024 <= head.size) {
            window = head
            base = id3
        } else {
            window = reader.read(audioStart, 1024) ?: return null
            base = 0
        }
        val frameOffset = findMpegFrame(window, base)
        if (frameOffset < 0) return null
        val header = parseMpegHeader(window, frameOffset) ?: return null

        // Xing / Info（VBR 或带 LAME 帧数信息）与 VBRI 帧数
        val sideInfo = when {
            header.layer == 3 && header.version == 1 -> if (header.channels == 1) 17 else 32
            header.layer == 3 -> if (header.channels == 1) 9 else 17
            else -> 0
        }
        var frames: Long = 0L
        val xingOffset = frameOffset + 4 + sideInfo
        if (xingOffset + 8 <= window.size) {
            val tag = ascii(window, xingOffset, 4)
            if (tag == "Xing" || tag == "Info") {
                val flags = be32(window, xingOffset + 4)
                if ((flags and 1L) != 0L && xingOffset + 12 <= window.size) {
                    frames = be32(window, xingOffset + 8).coerceAtLeast(0L)
                }
            }
        }
        if (frames <= 0L) {
            val vbriOffset = frameOffset + 36
            if (vbriOffset + 18 <= window.size && ascii(window, vbriOffset, 4) == "VBRI") {
                frames = be32(window, vbriOffset + 14).coerceAtLeast(0L)
            }
        }
        val bitrateKbps = header.bitrateKbps
        val durationSec = when {
            frames > 0L -> (frames * header.samplesPerFrame / header.sampleRate).toInt()
            fileSize > audioStart && bitrateKbps > 0 -> {
                val audioBytes = fileSize - audioStart
                ((audioBytes * 8L) / (bitrateKbps * 1000L)).toInt()
            }
            else -> return null
        }
        if (durationSec <= 0) return null
        val avgBitrate = if (fileSize > audioStart) {
            val kbps = ((fileSize - audioStart) * 8L / durationSec / 1000L).toInt()
            if (kbps > 0) kbps else bitrateKbps
        } else {
            bitrateKbps
        }
        val spec = MediaSpec(
            audioCodec = "MP3",
            audioBitrateKbps = avgBitrate,
            sampleRateHz = header.sampleRate,
            bitDepth = 16,
            channels = header.channels,
        )
        return ProbedMedia(durationSec, spec)
    }

    private data class MpegHeader(
        val version: Int,
        val layer: Int,
        val bitrateKbps: Int,
        val sampleRate: Int,
        val channels: Int,
        val samplesPerFrame: Int,
        val frameLength: Int,
    )

    private fun findMpegFrame(bytes: ByteArray, start: Int): Int {
        var i = start.coerceAtLeast(0)
        val limit = bytes.size - 4
        while (i <= limit) {
            if ((bytes[i].toInt() and 0xFF) == 0xFF && (bytes[i + 1].toInt() and 0xE0) == 0xE0) {
                val header = parseMpegHeader(bytes, i)
                if (header != null) {
                    val next = i + header.frameLength
                    if (header.frameLength <= 0 || next + 4 > bytes.size ||
                        parseMpegHeader(bytes, next) != null
                    ) {
                        return i
                    }
                }
            }
            i += 1
        }
        return -1
    }

    private fun parseMpegHeader(bytes: ByteArray, offset: Int): MpegHeader? {
        if (offset < 0 || offset + 4 > bytes.size) return null
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        val b2 = bytes[offset + 2].toInt() and 0xFF
        val b3 = bytes[offset + 3].toInt() and 0xFF
        if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) return null
        val version = when ((b1 ushr 3) and 0x03) {
            3 -> 1
            2 -> 2
            0 -> 25
            else -> return null
        }
        val layer = when ((b1 ushr 1) and 0x03) {
            3 -> 1
            2 -> 2
            1 -> 3
            else -> return null
        }
        val bitrateIndex = (b2 ushr 4) and 0x0F
        val sampleIndex = (b2 ushr 2) and 0x03
        if (bitrateIndex == 0 || bitrateIndex == 15 || sampleIndex == 3) return null
        val bitrate = bitrateFor(version, layer, bitrateIndex) ?: return null
        val sampleRate = sampleRateFor(version, sampleIndex) ?: return null
        val padding = (b2 ushr 1) and 0x01
        val channels = if (((b3 ushr 6) and 0x03) == 3) 1 else 2
        val samplesPerFrame = when (layer) {
            1 -> 384
            2 -> 1152
            else -> if (version == 1) 1152 else 576
        }
        val frameLength = when (layer) {
            1 -> (12 * bitrate * 1000 / sampleRate + padding) * 4
            2 -> 144 * bitrate * 1000 / sampleRate + padding
            else -> (if (version == 1) 144 else 72) * bitrate * 1000 / sampleRate + padding
        }
        if (frameLength <= 0) return null
        return MpegHeader(version, layer, bitrate, sampleRate, channels, samplesPerFrame, frameLength)
    }

    private fun bitrateFor(version: Int, layer: Int, index: Int): Int? {
        val mpeg1 = version == 1
        val table = when {
            mpeg1 && layer == 1 -> intArrayOf(0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448)
            mpeg1 && layer == 2 -> intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384)
            mpeg1 && layer == 3 -> intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
            layer == 1 -> intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256)
            else -> intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)
        }
        return table[index].takeIf { it > 0 }
    }

    private fun sampleRateFor(version: Int, index: Int): Int? {
        val table = when (version) {
            1 -> intArrayOf(44100, 48000, 32000)
            2 -> intArrayOf(22050, 24000, 16000)
            else -> intArrayOf(11025, 12000, 8000)
        }
        return table.getOrNull(index)
    }

    private fun probeMp4(fileSize: Long, reader: ByteRangeReader): ProbedMedia? {
        var pos = 0L
        var guard = 0
        while ((fileSize <= 0L || pos + 8 <= fileSize) && guard++ < 256) {
            val hdr = reader.read(pos, 16) ?: return null
            if (hdr.size < 8) return null
            var size = be32(hdr, 0)
            val type = ascii(hdr, 4, 4)
            var headerLen = 8L
            if (size == 1L) {
                if (hdr.size < 16) return null
                size = be64(hdr, 8)
                headerLen = 16L
            } else if (size == 0L) {
                if (fileSize <= pos) return null
                size = fileSize - pos
            }
            if (size < headerLen) return null
            if (type == "moov") {
                val payload = reader.read(pos + headerLen, 2048) ?: return null
                return ProbedMedia(parseMvhd(payload))
            }
            pos += size
        }
        return null
    }

    private fun parseMvhd(payload: ByteArray): Int? {
        var offset = 0
        while (offset + 8 <= payload.size) {
            var atomSize = be32(payload, offset)
            val type = ascii(payload, offset + 4, 4)
            var headerLen = 8
            if (atomSize == 1L) {
                if (offset + 16 > payload.size) return null
                atomSize = be64(payload, offset + 8)
                headerLen = 16
            } else if (atomSize == 0L) {
                atomSize = payload.size - offset.toLong()
            }
            if (atomSize < headerLen) return null
            if (type == "mvhd") {
                val body = offset + headerLen
                if (body + 20 > payload.size) return null
                val version = payload[body].toInt() and 0xFF
                return if (version == 1) {
                    if (body + 32 > payload.size) return null
                    val timescale = be32(payload, body + 20)
                    val duration = be64(payload, body + 24)
                    if (timescale > 0L && duration > 0L) (duration / timescale).toInt() else null
                } else {
                    val timescale = be32(payload, body + 12)
                    val duration = be32(payload, body + 16)
                    if (timescale > 0L && duration > 0L) (duration / timescale).toInt() else null
                }
            }
            if (atomSize > payload.size - offset) return null
            offset += atomSize.toInt()
        }
        return null
    }

    private fun probeWav(reader: ByteRangeReader): ProbedMedia? {
        val head = reader.read(0, 4096) ?: return null
        if (head.size < 12 || !matches(head, 0, "RIFF") || !matches(head, 8, "WAVE")) return null
        var pos = 12
        var sampleRate = 0
        var channels = 0
        var bits = 0
        var byteRate = 0L
        var dataSize = 0L
        while (pos + 8 <= head.size) {
            val id = ascii(head, pos, 4)
            val size = le32(head, pos + 4)
            if (id == "fmt " && pos + 24 <= head.size) {
                channels = le16(head, pos + 10)
                sampleRate = le32(head, pos + 12).toInt()
                byteRate = le32(head, pos + 16)
                bits = le16(head, pos + 22)
            } else if (id == "data") {
                dataSize = size
                break
            }
            if (size < 0L || size > head.size.toLong()) break
            pos += 8 + size.toInt()
        }
        if (sampleRate <= 0 || byteRate <= 0L || dataSize <= 0L) return null
        val durationSec = (dataSize / byteRate).toInt()
        val spec = MediaSpec(
            audioCodec = "PCM",
            audioBitrateKbps = (byteRate * 8L / 1000L).toInt().takeIf { it > 0 },
            sampleRateHz = sampleRate,
            bitDepth = bits.takeIf { it > 0 },
            channels = channels.takeIf { it > 0 },
        )
        return ProbedMedia(durationSec, spec)
    }

    /** ID3v2 标签总长度（含头/尾）；不是 ID3v2 时返回 -1。 */
    private fun id3v2Size(head: ByteArray): Int {
        if (head.size < 10 || !matches(head, 0, "ID3")) return -1
        val b6 = head[6].toInt() and 0x7F
        val b7 = head[7].toInt() and 0x7F
        val b8 = head[8].toInt() and 0x7F
        val b9 = head[9].toInt() and 0x7F
        val size = (b6 shl 21) or (b7 shl 14) or (b8 shl 7) or b9
        val footer = if ((head[5].toInt() and 0x10) != 0) 10 else 0
        return 10 + size + footer
    }

    private fun matches(bytes: ByteArray, offset: Int, text: String): Boolean {
        if (offset + text.length > bytes.size) return false
        for (i in text.indices) {
            if ((bytes[offset + i].toInt() and 0xFF) != text[i].code) return false
        }
        return true
    }

    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String {
        if (offset < 0 || offset + length > bytes.size) return ""
        val chars = CharArray(length)
        for (i in 0 until length) chars[i] = (bytes[offset + i].toInt() and 0xFF).toChar()
        return String(chars)
    }

    private fun be32(bytes: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 4 > bytes.size) return 0L
        return ((bytes[offset].toLong() and 0xFFL) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 3].toLong() and 0xFFL)
    }

    private fun be64(bytes: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 8 > bytes.size) return 0L
        var value = 0L
        for (i in 0 until 8) {
            value = (value shl 8) or (bytes[offset + i].toLong() and 0xFFL)
        }
        return value
    }

    private fun le16(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 2 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun le32(bytes: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 4 > bytes.size) return 0L
        return (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
    }
}
