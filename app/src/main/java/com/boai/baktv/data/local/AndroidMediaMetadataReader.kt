package com.boai.baktv.data.local

import android.media.MediaMetadataRetriever
import java.io.File

/** Android 媒体元数据读取：时长/内嵌标题/歌手；失败返回 null。 */
class AndroidMediaMetadataReader : MediaMetadataReader {
    override fun read(file: File): MediaInfo? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            MediaInfo(
                durationSec = durationMs?.div(1000)?.toInt()?.takeIf { it > 0 },
                embeddedTitle = title?.trim()?.takeIf { it.isNotEmpty() },
                embeddedArtist = artist?.trim()?.takeIf { it.isNotEmpty() },
            )
        } finally {
            retriever.release()
        }
    }.getOrNull()
}
