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
            if (text.isEmpty()) return@forEach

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
