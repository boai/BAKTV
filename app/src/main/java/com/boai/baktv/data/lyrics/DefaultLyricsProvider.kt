package com.boai.baktv.data.lyrics

import com.boai.baktv.data.model.Song
import com.boai.baktv.playback.LyricsProvider

/** 内置/本地优先用 song.lrc；在线曲目走 LRCLIB。 */
class DefaultLyricsProvider(
    private val repository: LyricsRepository,
) : LyricsProvider {

    override suspend fun lyricsFor(song: Song): List<LrcLine> {
        song.lrc?.let { return LrcParser.parse(it) }
        val text = repository.fetch(song) ?: return emptyList()
        return LrcParser.parse(text)
    }
}
