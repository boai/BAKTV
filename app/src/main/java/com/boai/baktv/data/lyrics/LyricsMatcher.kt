package com.boai.baktv.data.lyrics

import kotlin.math.abs

/**
 * 从 LRCLIB 搜索结果中挑最匹配的一条：同步歌词优先，歌名/歌手别名与时长越接近越优先。
 */
object LyricsMatcher {

    fun pick(
        tracks: List<LrclibTrack>,
        title: String,
        artist: String,
        expectedDurationSec: Int? = null,
    ): String? {
        if (tracks.isEmpty()) return null
        val wantedTitle = LyricsQuery.normalize(LyricsQuery.cleanTitle(title))
        val wantedCore = LyricsQuery.normalize(LyricsQuery.coreTitle(title))
        val wantedArtists = LyricsQuery.artistTokens(artist)
        val expected = expectedDurationSec?.takeIf { it > 0 }

        var best: LrclibTrack? = null
        var bestScore = Int.MIN_VALUE
        for (track in tracks) {
            val trackTitle = LyricsQuery.normalize(track.trackName)
            val titleScore = when {
                trackTitle.isEmpty() -> 0
                trackTitle == wantedTitle -> 100
                wantedCore.isNotEmpty() && trackTitle == wantedCore -> 92
                wantedTitle.isNotEmpty() &&
                    (trackTitle.contains(wantedTitle) || wantedTitle.contains(trackTitle)) -> 55
                wantedCore.isNotEmpty() &&
                    (trackTitle.contains(wantedCore) || wantedCore.contains(trackTitle)) -> 48
                else -> 0
            }
            if (titleScore <= 0) continue

            var score = titleScore
            if (wantedArtists.isNotEmpty()) {
                val trackArtists = LyricsQuery.artistTokens(track.artistName)
                if (wantedArtists.intersect(trackArtists).isNotEmpty()) {
                    score += if (
                        trackArtists.containsAll(wantedArtists) || wantedArtists.containsAll(trackArtists)
                    ) {
                        40
                    } else {
                        25
                    }
                }
            }
            val actualDuration = track.duration?.takeIf { it > 0.0 }
            if (expected != null && actualDuration != null) {
                val diff = abs(actualDuration - expected)
                score += when {
                    diff <= 1.5 -> 80
                    diff <= 3.0 -> 55
                    diff <= 5.0 -> 35
                    diff <= 10.0 -> 15
                    else -> 0
                }
            }
            if (!track.syncedLyrics.isNullOrBlank()) score += 12
            if (score > bestScore) {
                bestScore = score
                best = track
            }
        }
        val picked = best ?: return null
        return picked.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: picked.plainLyrics?.takeIf { it.isNotBlank() }
    }
}
