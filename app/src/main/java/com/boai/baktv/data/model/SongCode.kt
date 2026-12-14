package com.boai.baktv.data.model

import java.util.zip.CRC32

/**
 * KTV 点歌编号：由曲目 id 稳定推导的 5 位数字（10000–99999）。
 *
 * 编号不是数据库主键，只用于遥控器数字键/手机九宫格快速点歌。不同曲目偶发撞号时，
 * 搜索结果会同时列出，界面上仍以歌名/歌手为准。
 */
object SongCode {

    fun of(id: String): String {
        val crc = CRC32().apply { update(id.toByteArray(Charsets.UTF_8)) }
        val value = 10_000 + (crc.value % 90_000)
        return value.toString()
    }

    fun matches(song: com.boai.baktv.data.model.Song, query: String): Boolean {
        val digits = query.filter(Char::isDigit)
        if (digits.length < 4) return false
        return of(song.id).contains(digits)
    }
}
