package com.boai.baktv.data.model

import kotlinx.serialization.Serializable

/** 歌曲/视频的技术规格（专业参数展示用）。 */
@Serializable
data class MediaSpec(
    val audioCodec: String? = null,
    val audioBitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channels: Int? = null,
    val videoCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Float? = null,
)

fun codecLabel(mime: String?): String? {
    val value = mime?.lowercase() ?: return null
    return when {
        value.contains("avc") -> "H.264"
        value.contains("hevc") || value.contains("h265") -> "H.265"
        value.contains("vp9") -> "VP9"
        value.contains("av01") -> "AV1"
        value.contains("mp4a") -> "AAC"
        value.contains("mpeg") && value.startsWith("audio/") -> "MP3"
        value.contains("flac") -> "FLAC"
        value.contains("opus") -> "Opus"
        value.contains("vorbis") -> "Vorbis"
        value.contains("raw") && value.startsWith("audio/") -> "PCM"
        value.contains("alac") -> "ALAC"
        else -> null
    }
}
