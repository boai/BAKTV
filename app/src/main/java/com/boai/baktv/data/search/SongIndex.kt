package com.boai.baktv.data.search

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongCode
import com.boai.baktv.util.Pinyin

/** 预计算后的可搜索字段，避免每次按键都做拼音转换。 */
data class IndexedSong(
    val song: Song,
    val titleNorm: String,
    val artistNorm: String,
    val pinyin: String,
    val initials: String,
    val artistPinyin: String,
    val artistInitials: String,
    val tagText: String,
    val code: String,
)

/**
 * 搜索索引与打分：
 * 首字母前缀 > 全拼前缀 > 标题前缀 > 标题包含 > 歌手包含 > 标签包含。
 * 多关键词用空格分隔，要求全部命中（AND）。
 */
class SongIndex {

    fun index(songs: List<Song>): List<IndexedSong> = songs.map { song ->
        val tags = song.tags.joinToString(" ")
        IndexedSong(
            song = song,
            titleNorm = normalize(song.title),
            artistNorm = normalize(song.artist),
            pinyin = Pinyin.full(song.title),
            initials = Pinyin.initials(song.title),
            artistPinyin = Pinyin.full(song.artist),
            artistInitials = Pinyin.initials(song.artist),
            tagText = buildString {
                append(normalize(tags))
                append(' ')
                append(Pinyin.full(tags))
                append(' ')
                append(Pinyin.initials(tags))
            },
            code = SongCode.of(song.id),
        )
    }

    fun search(indexed: List<IndexedSong>, query: String): List<Song> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return indexed.map { it.song }

        return indexed.mapNotNull { item ->
            val scores = tokens.map { score(item, it) }
            if (scores.any { it == 0 }) null else item to scores.sum()
        }
            .sortedWith(
                compareByDescending<Pair<IndexedSong, Int>> { it.second }
                    .thenByDescending { it.first.song.addedAt ?: "" }
                    .thenBy { it.first.song.title },
            )
            .map { it.first.song }
    }

    private fun score(item: IndexedSong, token: String): Int {
        val digits = token.filter(Char::isDigit)
        if (digits.length >= 4) {
            return when {
                item.code == digits -> 120
                item.code.startsWith(digits) -> 110
                item.code.contains(digits) -> 100
                else -> 0
            }
        }
        val needle = normalize(token)
        if (needle.isEmpty()) return 0
        return when {
            item.initials.startsWith(needle) -> 100
            item.pinyin.startsWith(needle) -> 90
            item.titleNorm.startsWith(needle) -> 80
            item.artistInitials.startsWith(needle) -> 70
            item.artistPinyin.startsWith(needle) -> 65
            item.titleNorm.contains(needle) -> 60
            item.artistNorm.contains(needle) -> 40
            item.tagText.contains(needle) -> 20
            else -> 0
        }
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[\\s\\p{Punct}，。！？、；：（）《》“”‘’·—…]+"), "")
}
