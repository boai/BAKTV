package com.boai.baktv.data.lyrics

/** 歌词内容：优先带时间轴（扫光同步），没有时间戳时回退为纯文本。 */
data class Lyrics(
    val timed: List<LrcLine> = emptyList(),
    val plain: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = timed.isEmpty() && plain.isEmpty()
}

private val metadataLine = Regex("""^\s*\[[A-Za-z]+:.*]\s*$""")

/** 解析 LRC；没有时间戳时按行提取纯文本歌词。 */
fun parseLyrics(text: String?): Lyrics {
    if (text.isNullOrBlank()) return Lyrics()
    val timed = LrcParser.parse(text)
    if (timed.isNotEmpty()) return Lyrics(timed = timed)
    val plain = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !metadataLine.matches(it) }
        .toList()
    return Lyrics(plain = plain)
}
