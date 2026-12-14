package com.boai.baktv.data.local

import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.model.MediaSpec
import kotlinx.serialization.Serializable

/** 本地曲库索引项；媒体文件本身保存在 songs 目录。 */
@Serializable
data class LocalEntry(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val lrc: String? = null,
    val kind: MediaKind,
    val durationSec: Int? = null,
    val addedAt: String,
    val originalName: String,
    val spec: MediaSpec? = null,
)
