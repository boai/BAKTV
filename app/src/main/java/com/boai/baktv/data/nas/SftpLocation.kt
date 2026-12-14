package com.boai.baktv.data.nas

import java.net.URLDecoder
import java.net.URLEncoder

/** 局域网 NAS（SSH/SFTP）地址与路径的编解码工具。 */
object SftpLocation {

    const val SCHEME = "sftp://"

    fun isSftp(url: String): Boolean = url.startsWith(SCHEME, ignoreCase = true)

    fun normalizePath(path: String): String {
        val raw = path.trim().replace('\\', '/')
        if (raw.isEmpty()) return "/"
        val stack = ArrayDeque<String>()
        for (part in raw.split('/')) {
            when {
                part.isEmpty() || part == "." -> Unit
                part == ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return if (stack.isEmpty()) "/" else "/" + stack.joinToString("/")
    }

    fun encodePath(path: String): String {
        val normalized = normalizePath(path)
        if (normalized == "/") return "/"
        return normalized.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/", prefix = "/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    }

    fun decodePath(encodedPath: String): String {
        val normalized = normalizePath(encodedPath)
        if (normalized == "/") return "/"
        return normalized.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/", prefix = "/") { segment ->
                runCatching { URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8") }
                    .getOrDefault(segment)
            }
    }

    fun buildUrl(host: String, path: String): String {
        val cleanHost = host.trim().removePrefix(SCHEME).removePrefix("SFTP://").substringBefore('/')
        val encoded = encodePath(path)
        return if (encoded == "/") "$SCHEME$cleanHost/" else "$SCHEME$cleanHost$encoded"
    }

    /** 解析 `sftp://host/path` 为 host 与解码后的 POSIX 路径。 */
    fun parse(url: String): Pair<String, String>? {
        if (!isSftp(url)) return null
        val rest = url.substring(SCHEME.length)
        val host = rest.substringBefore('/').trim()
        if (host.isEmpty()) return null
        val pathPart = if (rest.contains('/')) rest.substringAfter('/') else ""
        return host to decodePath("/$pathPart")
    }

    fun join(parentPath: String, childName: String): String =
        normalizePath("${normalizePath(parentPath).trimEnd('/')}/$childName")

    /** 同一目录下替换扩展名后的兄弟文件地址（如 media.mp3 → media.lrc）。 */
    fun siblingWithExtension(url: String, extension: String): String? {
        val (host, path) = parse(url) ?: return null
        val cleanExt = extension.trim().removePrefix(".").takeIf { it.isNotEmpty() } ?: return null
        val slash = path.lastIndexOf('/')
        val dir = if (slash < 0) "/" else path.substring(0, slash + 1)
        val name = path.substring(slash + 1)
        val base = name.substringBeforeLast('.', name)
        if (base.isEmpty()) return null
        return buildUrl(host, "$dir$base.$cleanExt")
    }

    fun parentPath(path: String): String? {
        val normalized = normalizePath(path)
        if (normalized == "/") return null
        val index = normalized.lastIndexOf('/')
        return if (index <= 0) "/" else normalized.substring(0, index)
    }
}
