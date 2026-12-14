package com.boai.baktv.data.lyrics

/**
 * 标准 LRC 解析器：
 * - 支持 [mm:ss.xx]/[mm:ss.xxx] 与一行多时间戳；
 * - 支持 [offset:±ms]（全局偏移，单位毫秒）；
 * - 忽略 [ar:]/[ti:] 等元数据与空行；
 * - 输出按开始时间升序。
 */
object LrcParser {

    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    fun parse(lrc: String): List<LrcLine> {
        if (lrc.isBlank()) return emptyList()
        val offsetMs = offsetTag.find(lrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val result = mutableListOf<LrcLine>()

        lrc.lineSequence().forEach { raw ->
            val matches = timeTag.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val text = raw.replace(timeTag, "").trim()
            if (text.isEmpty() || isNoiseLine(text)) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    0 -> 0L
                    1 -> fraction.toLong() * 100
                    2 -> fraction.toLong() * 10
                    else -> fraction.take(3).padEnd(3, '0').toLong()
                }
                val start = minutes * 60_000 + seconds * 1_000 + millis + offsetMs
                if (start >= 0) result += LrcLine(start, text)
            }
        }
        return result.sortedBy { it.startMs }
    }

    /** 去掉版权提示/引流等噪声行，保留其余 LRC 文本（写回 NAS 前清洗用）。 */
    fun stripNoiseLines(lrc: String): String {
        if (lrc.isBlank()) return lrc
        val kept = lrc.lineSequence().filterNot { line ->
            val text = line.replace(timeTag, "").trim()
            text.isNotEmpty() && isNoiseLine(text)
        }.toList()
        return kept.joinToString("\n")
    }

    /** 过滤酷狗等平台歌词末尾的版权提示/引流噪声行。 */
    fun isNoiseLine(text: String): Boolean {
        val value = text.trim()
        if (value.isEmpty()) return true
        if (value.contains("未经") &&
            (value.contains("不得翻唱") || value.contains("不得使用") || value.contains("禁止翻唱") ||
                value.contains("不得用于"))
        ) return true
        if (value.startsWith("本歌曲来自") || value.startsWith("歌曲来自")) return true
        return false
    }

    /**
     * 估算一行歌词实际唱完所需时长：按有效字数估算（约 0.32 秒/字），
     * 且不超过与下一行的时间差，避免间奏/长空档时扫光拖到一半还没走完。
     */
    fun estimatedLineDuration(line: LrcLine, nextStartMs: Long?): Long {
        val chars = line.text.count { it.isLetterOrDigit() }.coerceAtLeast(2)
        val estimated = (chars * 320L + 600L).coerceAtLeast(1_200L)
        val gap = nextStartMs?.let { (it - line.startMs).coerceAtLeast(1L) }
        return if (gap != null) minOf(gap, estimated) else estimated
    }

    /** 当前行扫光进度 0..1。 */
    fun lineProgress(lines: List<LrcLine>, index: Int, positionMs: Long): Float {
        val line = lines.getOrNull(index) ?: return 0f
        val nextStart = lines.getOrNull(index + 1)?.startMs
        val duration = estimatedLineDuration(line, nextStart)
        return ((positionMs - line.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * 纯文本歌词没有时间戳时，按曲目时长与每行字数估算时间轴，
     * 让演唱页仍按「几行大字 + 自动滚动」的方式逐行显示。
     */
    fun estimateTimings(lines: List<String>, durationSec: Int?): List<LrcLine> {
        val cleaned = lines.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return emptyList()
        val weights = cleaned.map { line ->
            line.count { !it.isWhitespace() }.coerceAtLeast(2) + 1
        }
        val totalWeight = weights.sum().coerceAtLeast(1)
        val durationMs = durationSec?.let { it * 1_000L }?.takeIf { it >= 15_000L }
        if (durationMs == null) {
            var cursor = 0L
            return cleaned.mapIndexed { index, text ->
                val line = LrcLine(cursor, text)
                cursor += (weights[index] * 360L).coerceIn(2_000L, 8_000L)
                line
            }
        }
        val startMs = (durationMs * 8L / 100L).coerceIn(2_000L, 12_000L)
        val outroMs = (durationMs * 6L / 100L).coerceAtLeast(3_000L)
        val available = (durationMs - startMs - outroMs).coerceAtLeast(durationMs / 2)
        var cursor = startMs
        return cleaned.mapIndexed { index, text ->
            val line = LrcLine(cursor, text)
            val share = (available * weights[index] / totalWeight).coerceAtLeast(500L)
            cursor += share
            line
        }
    }

    /** 返回当前时间对应的行下标；早于第一行返回 -1。 */
    fun currentIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }
}
