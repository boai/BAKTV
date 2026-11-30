package com.boai.baktv.data.browse

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource

/** 歌手及其歌曲，按歌曲数降序、同数按名称排序。 */
data class ArtistGroup(val artist: String, val songs: List<Song>)

private fun artistKey(song: Song): String = song.artist.ifBlank { "未知歌手" }

fun artistGroups(songs: List<Song>): List<ArtistGroup> =
    songs.groupBy(::artistKey)
        .map { (artist, group) -> ArtistGroup(artist, group) }
        .sortedWith(compareByDescending<ArtistGroup> { it.songs.size }.thenBy { it.artist })

fun songsByArtist(songs: List<Song>, artist: String): List<Song> =
    songs.filter { artistKey(it) == artist }

/** 语种分类；“在线”单独按来源过滤，避免与内置语种混在一起。 */
enum class LanguageCategory(val label: String, val language: String?) {
    Chinese("中文", "zh"),
    English("英文", "en"),
    Instrumental("纯音乐", "纯音乐"),
    Online("在线", null),
}

fun songsForLanguage(songs: List<Song>, category: LanguageCategory): List<Song> =
    when (category) {
        LanguageCategory.Online -> songs.filter { it.source == SongSource.ONLINE }
        else -> songs.filter {
            it.source != SongSource.ONLINE && it.language == category.language
        }
    }

/** 首页分类卡对应的歌曲集合。 */
enum class CategoryKey { Newest, Local, Online, Builtin }

fun songsForCategory(songs: List<Song>, key: CategoryKey): List<Song> = when (key) {
    CategoryKey.Newest -> songs
        .filter {
            it.source == SongSource.ONLINE ||
                (it.source == SongSource.BUILTIN && !it.addedAt.isNullOrBlank()) ||
                it.source == SongSource.LOCAL
        }
        .sortedByDescending { it.addedAt ?: "" }

    CategoryKey.Local -> songs.filter { it.source == SongSource.LOCAL }
    CategoryKey.Online -> songs.filter { it.source == SongSource.ONLINE }
    CategoryKey.Builtin -> songs.filter { it.source == SongSource.BUILTIN }
}
