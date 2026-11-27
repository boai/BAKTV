package com.boai.baktv.data.queue

import kotlinx.serialization.Serializable

/** 已点列表项：id 唯一（允许同一首歌重复点），songId 指向曲库。 */
@Serializable
data class QueueEntry(
    val id: String,
    val songId: String,
    val addedAt: Long,
)
