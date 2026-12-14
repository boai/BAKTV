package com.boai.baktv.data.model

import kotlinx.serialization.Serializable

/** 曲目来源：内置合成曲、在线开放曲库、用户本地导入、NAS 曲库。 */
enum class SongSource { BUILTIN, ONLINE, LOCAL, NAS }

/** 播放类型：内置实时合成、音频文件、视频 MV。 */
enum class MediaKind { SYNTH, AUDIO, VIDEO }

/** 许可与署名信息，在线曲库必须展示。 */
@Serializable
data class LicenseInfo(
    val name: String,
    val url: String? = null,
    val attribution: String? = null,
)

/**
 * 统一曲目模型。
 * 在线目录与本地索引共用该结构；本地曲目的 localPath 只在设备上有效。
 */
@Serializable
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val language: String? = null,
    val tags: List<String> = emptyList(),
    val durationSec: Int? = null,
    val kind: MediaKind = MediaKind.AUDIO,
    val mediaUrl: String? = null,
    val coverUrl: String? = null,
    val lrc: String? = null,
    val lrclibId: Long? = null,
    val synthId: String? = null,
    val license: LicenseInfo? = null,
    val source: SongSource = SongSource.ONLINE,
    val sourceUrl: String? = null,
    val addedAt: String? = null,
    val localPath: String? = null,
    /** NAS 上的 WebDAV 资源路径；仅 source=NAS 时有效。 */
    val remotePath: String? = null,
    /** 同名 .lrc 的 WebDAV 地址；按需下载，不随曲库索引批量拉取。 */
    val lrcUrl: String? = null,
    /** 已知技术规格（本地导入/内置曲目）；NAS/在线在播放时识别并缓存。 */
    val spec: MediaSpec? = null,
)

/** 在线曲库目录文件（catalog.json）的根结构。 */
@Serializable
data class Catalog(
    val schemaVersion: Int = 1,
    val version: Int = 0,
    val updatedAt: String? = null,
    val songs: List<Song> = emptyList(),
)
