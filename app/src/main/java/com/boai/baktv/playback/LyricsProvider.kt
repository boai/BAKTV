package com.boai.baktv.playback

import com.boai.baktv.data.lyrics.LrcLine
import com.boai.baktv.data.model.Song

/** 歌词提供者：本地/内置直接用 song.lrc，在线曲目可走 LRCLIB。 */
interface LyricsProvider {
    suspend fun lyricsFor(song: Song): List<LrcLine>
}
