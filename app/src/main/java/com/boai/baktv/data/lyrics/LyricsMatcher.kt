package com.boai.baktv.data.lyrics

/**
 * 从 LRCLIB 搜索结果中挑最匹配的一条：同步歌词优先，歌名/歌手精确匹配加分。
 */
object LyricsMatcher {

    fun pick(tracks: List<LrclibTrack>, title: String, artist: String): String? {
        if (tracks.isEmpty()) return null
        val wantedTitle = normalize(title)
        val wantedArtist = normalize(artist)

        val best = tracks.map { track ->
            val trackTitle = normalize(track.trackName)
            val trackArtist = normalize(track.artistName)
            var score = 0
            if (wantedTitle.isNotEmpty()) {
                score += when {
                    trackTitle == wantedTitle -> 100
                    trackTitle.contains(wantedTitle) || wantedTitle.contains(trackTitle) -> 50
                    else -> 0
                }
            }
            if (wantedArtist.isNotEmpty()) {
                score += when {
                    trackArtist == wantedArtist -> 40
                    trackArtist.contains(wantedArtist) || wantedArtist.contains(trackArtist) -> 20
                    else -> 0
                }
            }
            if (track.syncedLyrics != null) score += 10
            track to score
        }.maxByOrNull { it.second } ?: return null

        // 歌名/歌手都没有任何匹配时，宁可不显示歌词，也不显示无关歌词
        val hasTitleOrArtistMatch = best.second >= 20
        return if (hasTitleOrArtistMatch) {
            best.first.syncedLyrics ?: best.first.plainLyrics
        } else {
            null
        }
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[\\s\\p{Punct}，。！？、；：（）《》“”‘’·—…]+"), "")
}
