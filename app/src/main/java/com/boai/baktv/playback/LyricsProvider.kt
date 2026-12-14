package com.boai.baktv.playback

import com.boai.baktv.data.lyrics.Lyrics
import com.boai.baktv.data.model.Song

/** 歌词提供者：本地/内置直接用 song.lrc，NAS 先同名 LRC 再在线搜索。 */
interface LyricsProvider {
    suspend fun lyricsFor(song: Song): Lyrics
}
