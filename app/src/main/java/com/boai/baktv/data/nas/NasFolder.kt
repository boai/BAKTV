package com.boai.baktv.data.nas

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** NAS 文件夹浏览的纯逻辑：上级目录计算与目录过滤。 */
object NasFolder {

    private val IGNORED_PREFIXES = listOf(".", "@", "#")
    private val IGNORED_NAMES = setOf("lost+found", "system volume information")

    /** 返回上一级目录 URL；已经在主机根目录时返回 null。 */
    fun parentOf(url: String): String? {
        if (SftpLocation.isSftp(url)) {
            val (host, path) = SftpLocation.parse(url) ?: return null
            val parent = SftpLocation.parentPath(path) ?: return null
            return SftpLocation.buildUrl(host, parent)
        }
        val parsed = normalizeUrl(url).toHttpUrlOrNull() ?: return null
        val encodedPath = parsed.encodedPath.trimEnd('/')
        if (encodedPath.isEmpty() || encodedPath == "/") return null
        val parentPath = encodedPath.substringBeforeLast('/', "")
        val parent = parsed.newBuilder()
            .encodedPath(if (parentPath.isEmpty()) "/" else parentPath)
            .query(null)
            .fragment(null)
            .build()
            .toString()
            .trimEnd('/')
        return parent.ifEmpty { null }
    }

    /** 过滤出可浏览的子目录：去掉当前目录自身、文件、隐藏/回收站目录，按名称排序。 */
    fun filterFolders(entries: List<DavEntry>, currentUrl: String): List<DavEntry> {
        val current = normalizeUrl(currentUrl)
        return entries
            .asSequence()
            .filter { it.isDirectory }
            .filter { normalizeUrl(it.url) != current }
            .filter { entry ->
                val lower = entry.name.lowercase()
                IGNORED_PREFIXES.none { lower.startsWith(it) } && lower !in IGNORED_NAMES
            }
            .sortedBy { it.name.lowercase() }
            .toList()
    }

    fun normalizeUrl(url: String): String {
        if (SftpLocation.isSftp(url)) {
            val parsed = SftpLocation.parse(url) ?: return url.trim().trimEnd('/')
            return SftpLocation.buildUrl(parsed.first, parsed.second).trimEnd('/')
        }
        val trimmed = url.trim().trimEnd('/')
        return trimmed.toHttpUrlOrNull()?.toString()?.trimEnd('/') ?: trimmed
    }
}
