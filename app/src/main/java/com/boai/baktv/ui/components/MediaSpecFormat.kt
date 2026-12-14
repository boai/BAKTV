package com.boai.baktv.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.MediaSpec
import com.boai.baktv.data.model.Song
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** 播放中识别到的规格，按 songId 缓存后列表也能显示专业参数。 */
val LocalMediaSpecs = compositionLocalOf { emptyMap<String, MediaSpec>() }

val SYNTH_MEDIA_SPEC = MediaSpec(
    audioCodec = "PCM 合成",
    sampleRateHz = 22050,
    bitDepth = 16,
    channels = 2,
)

fun Song.effectiveSpec(cache: Map<String, MediaSpec> = emptyMap()): MediaSpec? =
    cache[id] ?: spec ?: if (kind == MediaKind.SYNTH) SYNTH_MEDIA_SPEC else null

fun resolutionLabel(width: Int?, height: Int?): String? {
    val w = width ?: return null
    val h = height ?: return null
    if (w <= 0 || h <= 0) return null
    val longSide = max(w, h)
    return when {
        longSide >= 3800 -> "4K"
        longSide >= 2500 -> "2K"
        longSide >= 1900 -> "1080P"
        longSide >= 1260 -> "720P"
        else -> "${w}x${h}"
    }
}

fun formatFrameRate(fps: Float): String {
    val rounded = fps.roundToInt()
    if (abs(fps - rounded) < 0.01f) return "${rounded}fps"
    val text = "%.3f".format(fps).trimEnd('0').trimEnd('.')
    return "${text}fps"
}

fun formatSampleRate(hz: Int): String {
    val khz = hz / 1000.0
    return if (abs(khz - khz.roundToInt()) < 0.05) "${khz.roundToInt()}kHz"
    else "%.1fkHz".format(khz)
}

/** 列表里的紧凑规格：1080P 24fps · 192kbps 16bit / 192kbps 24bit。 */
fun formatMediaSpecCompact(spec: MediaSpec): String {
    val parts = mutableListOf<String>()
    val video = listOfNotNull(
        resolutionLabel(spec.width, spec.height),
        spec.frameRate?.takeIf { it > 0.1f }?.let(::formatFrameRate),
    ).joinToString(" ")
    if (video.isNotEmpty()) parts += video
    val audio = buildList {
        val kbps = spec.audioBitrateKbps?.takeIf { it > 0 }
        if (kbps != null) add("${kbps}kbps")
        else spec.sampleRateHz?.takeIf { it > 0 }?.let { add(formatSampleRate(it)) }
        spec.bitDepth?.takeIf { it > 0 }?.let { add("${it}bit") }
    }
    if (audio.isNotEmpty()) parts += audio.joinToString(" ")
    if (parts.isEmpty()) {
        spec.videoCodec?.let { parts += it }
        spec.audioCodec?.let { parts += it }
    }
    return parts.joinToString(" · ")
}

/** 演唱页/播放条的完整规格：H.264 1080P 24fps · AAC 192kbps 48kHz 16bit 2ch。 */
fun formatMediaSpec(spec: MediaSpec): String {
    val parts = mutableListOf<String>()
    val video = listOfNotNull(
        spec.videoCodec,
        resolutionLabel(spec.width, spec.height),
        spec.frameRate?.takeIf { it > 0.1f }?.let(::formatFrameRate),
    ).joinToString(" ")
    if (video.isNotEmpty()) parts += video
    val audio = listOfNotNull(
        spec.audioCodec,
        spec.audioBitrateKbps?.takeIf { it > 0 }?.let { "${it}kbps" },
        spec.sampleRateHz?.takeIf { it > 0 }?.let(::formatSampleRate),
        spec.bitDepth?.takeIf { it > 0 }?.let { "${it}bit" },
        spec.channels?.takeIf { it > 0 }?.let { "${it}ch" },
    ).joinToString(" ")
    if (audio.isNotEmpty()) parts += audio
    return parts.joinToString(" · ")
}

enum class QualityBadgeKind { HI_RES, LOSSLESS, VIDEO }

/** 徽章等级：金标（24bit Hi-Res / 高帧率）、银标（30fps 档）、铜标（24/25fps 档）。 */
enum class QualityBadgeTier { GOLD, SILVER, BRONZE }

data class QualityBadge(
    val text: String,
    val kind: QualityBadgeKind,
    val tier: QualityBadgeTier? = null,
)

/** 按帧率划分金银铜标：≥50fps 金标，≥28fps 银标，其余铜标。 */
fun frameRateTier(fps: Float?): QualityBadgeTier = when {
    fps == null || fps <= 0.1f -> QualityBadgeTier.SILVER
    fps >= 50f -> QualityBadgeTier.GOLD
    fps >= 28f -> QualityBadgeTier.SILVER
    else -> QualityBadgeTier.BRONZE
}

/** 给高音质/高画质歌曲生成专业标签：Hi-Res 金标 / FLAC 无损 / 1080P 帧率金银铜标。 */
fun qualityBadge(spec: MediaSpec?): QualityBadge? {
    spec ?: return null
    val bits = spec.bitDepth ?: 0
    val sample = spec.sampleRateHz ?: 0
    val codec = spec.audioCodec.orEmpty()
    if (bits >= 24 || sample >= 88200) {
        val detail = when {
            bits >= 24 && sample >= 88200 -> "${bits}bit ${formatSampleRate(sample)}"
            bits >= 24 -> "${bits}bit"
            else -> formatSampleRate(sample)
        }
        return QualityBadge("Hi-Res $detail", QualityBadgeKind.HI_RES, QualityBadgeTier.GOLD)
    }
    if (codec in setOf("FLAC", "ALAC", "PCM", "DSD")) {
        return QualityBadge(codec, QualityBadgeKind.LOSSLESS)
    }
    val res = resolutionLabel(spec.width, spec.height)
    val longSide = max(spec.width ?: 0, spec.height ?: 0)
    if (res != null && longSide >= 1280) {
        val fpsValue = spec.frameRate?.takeIf { it > 0.1f }
        val fps = fpsValue?.let(::formatFrameRate)
        return QualityBadge(
            text = listOfNotNull(res, fps).joinToString(" "),
            kind = QualityBadgeKind.VIDEO,
            tier = frameRateTier(fpsValue),
        )
    }
    return null
}

fun formatMediaSpecCompact(spec: MediaSpec, includeVideo: Boolean): String {
    if (includeVideo) return formatMediaSpecCompact(spec)
    val audio = buildList {
        val kbps = spec.audioBitrateKbps?.takeIf { it > 0 }
        if (kbps != null) add("${kbps}kbps")
        else spec.sampleRateHz?.takeIf { it > 0 }?.let { add(formatSampleRate(it)) }
        spec.bitDepth?.takeIf { it > 0 }?.let { add("${it}bit") }
    }
    return audio.joinToString(" ")
}
