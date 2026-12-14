package com.boai.baktv.data.online

import com.boai.baktv.data.model.Song

/** 在线搜索的结果：包含实际用于搜索的关键词（拼音输入会被转成中文）。 */
data class OnlineSearchResult(
    val keyword: String,
    val songs: List<Song>,
)

/** 在线点歌源：负责搜索候选歌曲，以及点播时解析真实媒体地址。 */
interface OnlineMusicSource {
    suspend fun search(query: String): Result<OnlineSearchResult>
    suspend fun resolve(song: Song): Result<Song>
}
