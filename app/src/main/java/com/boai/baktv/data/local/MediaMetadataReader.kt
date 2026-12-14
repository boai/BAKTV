package com.boai.baktv.data.local

import com.boai.baktv.data.model.MediaSpec
import java.io.File

/** 媒体元数据（时长/内嵌标题/歌手）。 */
data class MediaInfo(
    val durationSec: Int?,
    val embeddedTitle: String?,
    val embeddedArtist: String?,
    val spec: MediaSpec? = null,
)

/** 读取器抽象：Android 实现用 MediaMetadataRetriever，单测用 fake。 */
interface MediaMetadataReader {
    fun read(file: File): MediaInfo?
}
