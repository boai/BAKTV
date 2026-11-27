package com.boai.baktv.data.local

import com.boai.baktv.data.model.MediaKind

/** 本地导入支持的媒体格式。 */
object LocalMediaFormats {
    val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
    val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov")

    fun extension(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()

    fun allowed(fileName: String): Boolean = extension(fileName).let {
        it in AUDIO_EXTENSIONS || it in VIDEO_EXTENSIONS
    }

    fun kindFor(fileName: String): MediaKind =
        if (extension(fileName) in VIDEO_EXTENSIONS) MediaKind.VIDEO else MediaKind.AUDIO
}
