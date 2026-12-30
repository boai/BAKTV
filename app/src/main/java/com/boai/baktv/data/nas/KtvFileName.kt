package com.boai.baktv.data.nas

import com.boai.baktv.data.local.FileNameParser
import com.boai.baktv.data.local.ParsedName

/**
 * KTV 曲库文件名清洗。
 *
 * 家庭 NAS 上的 KTV 文件常见形如：
 *   "周杰伦 - 晴天 - 伴奏.mkv"
 *   "【KTV】陈奕迅 - 富士山下(国语).mp4"
 *   "01 邓丽君 - 月亮代表我的心 1080P.mkv"
 * 先去掉画质/版本/音轨标记，再交给 FileNameParser 解析歌手与歌名。
 */
object KtvFileName {

    private val bracketNoise = Regex(
        """[\[【(（]\s*(?:KTV|MV|高清|1080P|720P|4K|超清|原唱|伴唱|伴奏|纯伴奏|立体声|双音轨|国语|粤语|经典|怀旧|现场版?|十倍音质|无损|高音质|高品质|发烧|母带|3D环绕|环绕声|Hi-?Res|DSD|24bit|32bit|FLAC|WAV|APE|MP3|完整版|卡拉OK|官方版|自制KTV|导唱)[^\]】)）]*[\]】)）]""",
        RegexOption.IGNORE_CASE,
    )
    private val tailNoise = Regex(
        """[\s._-]+(?:KTV|MV|高清|1080P|720P|4K|原唱|伴唱|伴奏|纯伴奏|国语|粤语|双音轨|经典|怀旧|现场版?|十倍音质|无损|高音质|Hi-?Res|DSD|完整版|卡拉OK)$""",
        RegexOption.IGNORE_CASE,
    )

    fun clean(fileName: String): String {
        var value = fileName.substringBeforeLast('.', fileName)
        value = value.replace(Regex("""^\s*\d{1,4}[\s._-]+"""), "")
        // 500 首合集里的「0685歌手-歌名」「03【专题】歌手-歌名」补丁序号
        value = value.replace(Regex("""^\s*0\d{3}(?=\D)"""), "")
        value = value.replace(Regex("""^\s*\d{1,2}(?=[【\[])"""), "")
        value = value.replace(bracketNoise, " ")
        value = value.replace(Regex("""^(?:[【\[][^】\]]*[】\]])+\s*"""), "")
        value = value.replace(Regex("""\s+"""), " ").trim()
        // 只剥掉尾部的 1~2 个标记，避免误伤 "伴娘" 之类的歌名。
        repeat(2) { value = value.replace(tailNoise, "").trim() }
        return value.ifBlank { fileName.substringBeforeLast('.', fileName) }
    }

    private val underscoreIndex = Regex("""^\s*\d{1,4}_""")
    private val spacedDash = Regex("""\s+[-–—]\s+""")

    fun parse(fileName: String): ParsedName {
        val cleaned = clean(fileName)
        // 500 首合集里「编号_歌名 - 歌手」与「编号.歌手 - 歌名」顺序相反，按编号后的分隔符区分。
        if (underscoreIndex.containsMatchIn(fileName)) {
            val parts = cleaned.split(spacedDash).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2) {
                return ParsedName(
                    title = parts.dropLast(1).joinToString(" - "),
                    artist = parts.last(),
                )
            }
        }
        val parsed = FileNameParser.parse(cleaned)
        if (parsed.artist != "未知") return parsed
        // 群晖/威联通曲库常见「歌手-歌名」无空格写法；没有空格分隔符时按第一个连字符拆分。
        val dashIndex = cleaned.indexOfFirst { it == '-' || it == '－' || it == '–' || it == '—' }
        if (dashIndex > 0 && dashIndex < cleaned.lastIndex) {
            val artist = cleaned.substring(0, dashIndex).trim()
            val title = cleaned.substring(dashIndex + 1).trim()
            if (artist.isNotEmpty() && title.isNotEmpty()) {
                return ParsedName(title = title, artist = artist)
            }
        }
        return ParsedName(title = cleaned, artist = "未知")
    }
}
