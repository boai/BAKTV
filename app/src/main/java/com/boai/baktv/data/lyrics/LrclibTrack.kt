package com.boai.baktv.data.lyrics

import kotlinx.serialization.Serializable

/** LRCLIB 返回的一条歌词记录。 */
@Serializable
data class LrclibTrack(
    val id: Long? = null,
    val trackName: String = "",
    val artistName: String = "",
    val duration: Double? = null,
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null,
)
