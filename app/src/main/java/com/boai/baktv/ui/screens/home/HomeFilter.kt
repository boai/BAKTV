package com.boai.baktv.ui.screens.home

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource

/** 点歌台来源筛选；「全部」包含所有来源（含内置曲），保证计数与顶部总数一致。 */
enum class LibraryFilter(val label: String) {
    All("全部"),
    Nas("NAS"),
    Local("本机"),
    Online("在线"),
    Favorite("收藏"),
    Builtin("内置"),
}

fun filterLibrary(
    songs: List<Song>,
    filter: LibraryFilter,
    favoriteIds: Collection<String>,
): List<Song> {
    val favorites = favoriteIds.toSet()
    val matched = when (filter) {
        LibraryFilter.All -> songs
        LibraryFilter.Nas -> songs.filter { it.source == SongSource.NAS }
        LibraryFilter.Local -> songs.filter { it.source == SongSource.LOCAL }
        LibraryFilter.Online -> songs.filter { it.source == SongSource.ONLINE }
        LibraryFilter.Favorite -> songs.filter { it.id in favorites }
        LibraryFilter.Builtin -> songs.filter { it.source == SongSource.BUILTIN }
    }
    return matched.sortedWith(compareBy({ it.artist }, { it.title }))
}

fun libraryFilterCount(
    filter: LibraryFilter,
    songs: List<Song>,
    favoriteIds: Collection<String>,
): Int = filterLibrary(songs, filter, favoriteIds).size
