package com.boai.baktv.data.lyrics

import com.boai.baktv.data.model.Song
import com.boai.baktv.data.nas.NasRepository
import com.boai.baktv.playback.LyricsProvider

/** 内置/本地优先用 song.lrc；NAS 用同名 LRC；没有时走 LRCLIB 在线搜索。 */
class DefaultLyricsProvider(
    private val repository: LyricsRepository,
    private val nas: NasRepository? = null,
) : LyricsProvider {

    override suspend fun lyricsFor(song: Song): Lyrics {
        song.lrc?.let { text ->
            val parsed = parseLyrics(text, song.durationSec)
            if (!parsed.isEmpty) return parsed
        }
        nas?.lyricsFor(song)?.let { text ->
            val parsed = parseLyrics(text, song.durationSec)
            if (!parsed.isEmpty) return parsed
        }
        val text = repository.fetch(song) ?: return Lyrics()
        if (LrcParser.parse(text).isNotEmpty()) {
            // 在线搜到的同步歌词写回 NAS 同名 .lrc，下次直接本地读取。
            nas?.saveDownloadedLyricsAsync(song, text)
        }
        return parseLyrics(text, song.durationSec)
    }
}
