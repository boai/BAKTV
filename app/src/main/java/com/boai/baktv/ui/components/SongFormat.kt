package com.boai.baktv.ui.components

import com.boai.baktv.data.model.SongSource

/** UI 共用的来源标签与时长格式化，避免各页面重复实现。 */
fun songSourceLabel(source: SongSource): String = when (source) {
    SongSource.BUILTIN -> "内置"
    SongSource.ONLINE -> "在线"
    SongSource.LOCAL -> "本地"
    SongSource.NAS -> "NAS"
}

fun formatSongDuration(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)

fun formatSongDurationMs(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
