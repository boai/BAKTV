package com.boai.baktv.data.local

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.codecLabel
import java.io.File

/** Android 媒体元数据读取：时长/内嵌标题/歌手；失败返回 null。 */
class AndroidMediaMetadataReader : MediaMetadataReader {
    override fun read(file: File): MediaInfo? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val durationSec = durationMs?.div(1000)?.toInt()?.takeIf { it > 0 }
            val bits = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
            }.getOrNull()
            val sampleRate = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
            }.getOrNull()
            val bitrate = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            }.getOrNull()
            val width = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            }.getOrNull()
            val height = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            }.getOrNull()
            val fps = runCatching {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            }.getOrNull()
            val extractorSpec = runCatching { extractSpec(file, durationSec, bits, sampleRate, bitrate, width, height, fps) }.getOrNull()
            MediaInfo(
                durationSec = durationSec,
                embeddedTitle = title?.trim()?.takeIf { it.isNotEmpty() },
                embeddedArtist = artist?.trim()?.takeIf { it.isNotEmpty() },
                spec = extractorSpec,
            )
        } finally {
            retriever.release()
        }
    }.getOrNull()

    private fun extractSpec(
        file: File,
        durationSec: Int?,
        bits: Int?,
        sampleRate: Int?,
        bitrate: Int?,
        width: Int?,
        height: Int?,
        fps: Float?,
    ): MediaSpec? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var audio: MediaFormat? = null
            var video: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/") && audio == null) audio = format
                if (mime.startsWith("video/") && video == null) video = format
            }
            if (audio == null && video == null) return null
            val aBitrate = audio?.let { f -> runCatching { f.getInteger(MediaFormat.KEY_BIT_RATE) }.getOrNull() }
                ?: bitrate
                ?: if (durationSec != null && durationSec > 0) {
                    ((file.length() * 8L) / durationSec / 1000L).toInt()
                } else null
            val aSampleRate = audio?.let { f -> runCatching { f.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrNull() } ?: sampleRate
            val aChannels = audio?.let { f -> runCatching { f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrNull() }
            val aCodec = audio?.let { codecLabel(it.getString(MediaFormat.KEY_MIME)) }
            val vWidth = video?.let { f -> runCatching { f.getInteger(MediaFormat.KEY_WIDTH) }.getOrNull() } ?: width
            val vHeight = video?.let { f -> runCatching { f.getInteger(MediaFormat.KEY_HEIGHT) }.getOrNull() } ?: height
            val vFps = video?.let { f ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= 29) f.getFloat(MediaFormat.KEY_FRAME_RATE)
                    else f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                }.getOrNull()
            } ?: fps
            val aBitDepth = bits ?: when (aCodec) {
                "AAC", "MP3", "Opus", "Vorbis", "PCM" -> 16
                else -> null
            }
            return MediaSpec(
                audioCodec = aCodec,
                audioBitrateKbps = aBitrate?.let { (it / 1000).takeIf { kbps -> kbps > 0 } },
                sampleRateHz = aSampleRate,
                bitDepth = aBitDepth,
                channels = aChannels,
                videoCodec = video?.let { codecLabel(it.getString(MediaFormat.KEY_MIME)) },
                width = vWidth,
                height = vHeight,
                frameRate = vFps?.takeIf { it > 0f },
            )
        } finally {
            runCatching { extractor.release() }
        }
    }
}
