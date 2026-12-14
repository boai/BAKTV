package com.boai.baktv.data.online

/**
 * 在线搜索查询处理：
 * - 电视遥控器只有字母数字键盘，拼音输入先经在线联想转成中文；
 * - 用户未指定类型时自动补 “KTV”，让结果优先是卡拉OK/MV 而不是原曲或翻唱；
 * - 空白或纯数字点歌编号不触发在线请求（编号只查本地曲库）。
 */
object OnlineQuery {

    private val CJK = Regex("[\\u4e00-\\u9fff]")
    private val KTV_MARKERS = listOf(
        "ktv", "karaoke", "卡拉ok", "伴奏", "原唱", "伴唱", "mv", "演唱会", "翻唱", "现场", "纯音乐",
    )

    fun containsCjk(text: String): Boolean = CJK.containsMatchIn(text)

    fun shouldSearchOnline(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.all { it.isDigit() || it.isWhitespace() }) return false
        if (!containsCjk(trimmed) && trimmed.replace(Regex("\\s+"), "").length < 2) return false
        return true
    }

    /** 从联想候选里挑最像歌名/歌手的中文词：优先最短，长度相同取靠前的。 */
    fun pickSuggestion(candidates: List<String>): String? = candidates
        .map { it.trim() }
        .filter { it.isNotEmpty() && containsCjk(it) }
        .minByOrNull { it.length }

    /** 逐词把拼音/字母转为中文，已有中文或数字的词保持不变。 */
    suspend fun convertPinyin(
        query: String,
        suggest: suspend (String) -> List<String>,
    ): String {
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val converted = ArrayList<String>(tokens.size)
        for (token in tokens) {
            converted += when {
                containsCjk(token) || token.any(Char::isDigit) || token.length < 2 -> token
                else -> pickSuggestion(suggest(token.lowercase())) ?: token
            }
        }
        return converted.joinToString(" ")
    }

    fun withKtvSuffix(keyword: String): String {
        val trimmed = keyword.trim()
        val lower = trimmed.lowercase()
        return if (KTV_MARKERS.any { lower.contains(it) }) trimmed else "$trimmed KTV"
    }
}
