package com.boai.baktv.data.local

/** 上传文件名/大小/路径校验。 */
object UploadValidator {
    val ALLOWED_EXTENSIONS: Set<String> =
        LocalMediaFormats.AUDIO_EXTENSIONS + LocalMediaFormats.VIDEO_EXTENSIONS + setOf("lrc")

    const val MAX_FILE_BYTES = 500L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024

    /** 拒绝路径分隔符与不在白名单的扩展名。 */
    fun allowed(name: String): Boolean {
        if (name.contains('/') || name.contains('\\')) return false
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension in ALLOWED_EXTENSIONS
    }
}
