package com.boai.baktv.data.nas

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLDecoder

/** WebDAV PROPFIND 返回的一项资源。 */
data class DavEntry(
    val url: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long = 0L,
    val contentType: String? = null,
)

/**
 * 轻量 WebDAV 多状态 XML 解析。
 *
 * 只读取 href / displayname / collection / getcontentlength 四个字段，忽略命名空间前缀差异。
 * 不用 Android XmlPullParser，保证纯 JVM 单测可运行；输入来自自家 NAS，限制在 16MB 内。
 */
object DavXml {

    private val responseRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?response[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?response>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val hrefRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?href[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?href>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val displayNameRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?displayname[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?displayname>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val contentLengthRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?getcontentlength[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?getcontentlength>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val contentTypeRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?getcontenttype[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?getcontenttype>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val collectionRegex = Regex(
        """<(?:[A-Za-z0-9_]+:)?collection[^>]*>""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(xml: String, baseUrl: String): List<DavEntry> {
        val base = baseUrl.toHttpUrlOrNull() ?: return emptyList()
        return responseRegex.findAll(xml).mapNotNull { match ->
            val body = match.groupValues[1]
            val rawHref = hrefRegex.find(body)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
            val resolved = resolve(base.toString(), rawHref) ?: return@mapNotNull null
            val isDirectory = collectionRegex.containsMatchIn(body)
            val fromDisplay = displayNameRegex.find(body)?.groupValues?.get(1)?.trim()
                ?.let(::unescapeXml)
            val name = fromDisplay?.takeIf { it.isNotEmpty() }
                ?: decode(lastSegment(resolved))
            DavEntry(
                url = resolved,
                name = name,
                isDirectory = isDirectory,
                size = contentLengthRegex.find(body)?.groupValues?.get(1)?.trim()?.toLongOrNull() ?: 0L,
                contentType = contentTypeRegex.find(body)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.toList()
    }

    fun resolve(baseUrl: String, href: String): String? {
        val base = baseUrl.toHttpUrlOrNull() ?: return null
        val decoded = unescapeXml(href.trim())
        return runCatching { base.resolve(decoded)?.toString() }.getOrNull()
            ?: runCatching {
                if (decoded.startsWith("http://") || decoded.startsWith("https://")) {
                    decoded.toHttpUrlOrNull()?.toString()
                } else {
                    null
                }
            }.getOrNull()
    }

    /** 由目录 URL 和文件名拼出子资源 URL（编码交给 HttpUrl）。 */
    fun childUrl(directoryUrl: String, name: String): String? {
        val base = directoryUrl.toHttpUrlOrNull() ?: return null
        return base.newBuilder().addPathSegment(name).build().toString()
    }

    private fun lastSegment(url: String): String {
        val path = runCatching { url.toHttpUrlOrNull()?.encodedPath }.getOrNull().orEmpty()
        return path.trimEnd('/').substringAfterLast('/')
    }

    private fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, "UTF-8")
    }.getOrDefault(value)

    private fun unescapeXml(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", '"'.toString())
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&amp;", "&")
}
