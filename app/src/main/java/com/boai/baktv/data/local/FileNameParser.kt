package com.boai.baktv.data.local

/** 从文件名解析出的标题/歌手。 */
data class ParsedName(val title: String, val artist: String)

/**
 * 常见命名解析：
 * - “歌手 - 歌名” / “歌名 - 歌手”：按两段长度猜（较长的一段更像歌名）；
 * - 前导序号（01 / 01. / 01 -）先剥掉；
 * - 三段及以上：第一段作歌手，其余合并为歌名；
 * - 无法判断时歌手记为“未知”。
 */
object FileNameParser {

    private val indexPrefix = Regex("""^\s*\d{1,2}[\s._-]+""")
    private val separator = Regex("""\s+[-–—]\s+""")

    fun parse(fileName: String): ParsedName {
        val base = fileName.substringBeforeLast('.', fileName).trim()
        val cleaned = base.replace(indexPrefix, "").trim()
        val parts = cleaned.split(separator)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return when {
            parts.size >= 3 -> ParsedName(
                title = parts.drop(1).joinToString(" - "),
                artist = parts.first(),
            )
            parts.size == 2 -> {
                val (first, second) = parts
                if (first.length > second.length) {
                    ParsedName(title = second, artist = first)
                } else {
                    ParsedName(title = first, artist = second)
                }
            }
            else -> ParsedName(
                title = cleaned.ifBlank { "未知" },
                artist = "未知",
            )
        }
    }
}
