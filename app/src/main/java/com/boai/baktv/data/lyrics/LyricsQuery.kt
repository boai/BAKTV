package com.boai.baktv.data.lyrics

/**
 * LRCLIB 搜索前的歌名/歌手清洗与查询候选。
 * NAS 曲库常见「0217.歌手-歌名【十倍音质】」这类噪声标签，直接搜索通常无结果。
 */
object LyricsQuery {

    private val leadingIndex = Regex("""^\s*\d{1,4}[\s._-]+""")
    private val noiseBracket = Regex(
        """[\[【(（]\s*(?:十倍音质|无损|高音质|高品质|发烧|母带|环绕声?|3D环绕|Hi-?Res|DSD|24bit|32bit|FLAC|WAV|APE|MP3|320k|KTV|MV|高清|超清|1080P|720P|4K|原唱|伴唱|伴奏|纯伴奏|现场版?|国语|粤语|经典|怀旧|完整版|卡拉OK|官方版|自制KTV|导唱)[^\]】)）]*[\]】)）]""",
        RegexOption.IGNORE_CASE,
    )
    private val tailNoise = Regex(
        """[\s._-]+(?:十倍音质|无损|高音质|Hi-?Res|DSD|KTV|MV|1080P|720P|4K|高清|超清|原唱|伴唱|伴奏|完整版|卡拉OK)$""",
        RegexOption.IGNORE_CASE,
    )
    private val allBrackets = Regex("""[\[【(（][^\]】)）]*[\]】)）]""")
    private val whitespace = Regex("""\s+""")
    private val artistSeparator = Regex("""[()（）\[\]【】&、/,_，+]+|(?i)\s+(?:feat\.?|ft\.?|vs\.?|x)\s+""")
    private val normalizeChars = Regex("""[\s\p{Punct}，。！？、；：（）《》“”‘’·—…]+""")
    private val invalidArtists = setOf("", "未知", "unknown", "群星", "various artists")

    fun cleanTitle(title: String): String {
        var value = title.trim().replace(noiseBracket, " ")
        repeat(2) { value = value.replace(tailNoise, "").trim() }
        value = value.replace(whitespace, " ").trim()
        return value.ifBlank { title.trim() }
    }

    /** 去掉所有括号内容后的核心歌名（例如去掉 (Live)、(DJ版) 等版本说明）。 */
    fun coreTitle(title: String): String {
        val cleaned = cleanTitle(title)
        val stripped = cleaned.replace(allBrackets, " ").replace(whitespace, " ").trim()
        return stripped.ifBlank { cleaned }
    }

    fun cleanArtist(artist: String): String =
        artist.trim().replace(leadingIndex, "").trim()

    /** 把「邓寓君(等什么君)」「张碧晨&毛不易」拆成用于匹配的歌手别名集合。 */
    fun artistTokens(artist: String): Set<String> {
        val cleaned = cleanArtist(artist)
        if (cleaned.lowercase() in invalidArtists) return emptySet()
        return cleaned.split(artistSeparator)
            .map { normalize(it) }
            .filter { it.isNotEmpty() && it !in invalidArtists && !it.all(Char::isDigit) }
            .toSet()
    }

    fun primaryArtist(artist: String): String? {
        val cleaned = cleanArtist(artist)
        if (cleaned.lowercase() in invalidArtists) return null
        return cleaned.split(artistSeparator)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && it.lowercase() !in invalidArtists && !it.all(Char::isDigit) }
    }

    /** 从精确到宽松的 (歌名, 歌手) 查询候选。 */
    fun queries(title: String, artist: String): List<Pair<String, String?>> {
        val fullTitle = cleanTitle(title)
        val core = coreTitle(title)
        val fullArtist = cleanArtist(artist).takeIf { it.lowercase() !in invalidArtists }
        val primary = primaryArtist(artist)
        val result = mutableListOf<Pair<String, String?>>()
        fun add(t: String, a: String?) {
            if (t.isBlank()) return
            val pair = t to a
            if (pair !in result) result += pair
        }
        add(fullTitle, fullArtist)
        add(core, primary)
        add(fullTitle, null)
        add(core, null)
        return result
    }

    fun normalize(text: String): String =
        text.lowercase().replace(normalizeChars, "")
}
