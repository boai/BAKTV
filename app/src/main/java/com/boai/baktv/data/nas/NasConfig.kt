package com.boai.baktv.data.nas

/** NAS WebDAV 连接配置。baseUrl 可带路径，例如 http://192.168.1.10:5005/music。 */
data class NasConfig(
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val autoScan: Boolean = true,
) {
    /** 局域网 NAS（SSH/SFTP）直连，baseUrl 形如 sftp://192.168.1.25/share/...。 */
    val isSftp: Boolean get() = SftpLocation.isSftp(baseUrl)

    val configured: Boolean
        get() = isSftp || baseUrl.startsWith("http://") || baseUrl.startsWith("https://")

    val sftpHost: String get() = if (isSftp) SftpLocation.parse(baseUrl)?.first.orEmpty() else ""

    val sftpPath: String get() = if (isSftp) SftpLocation.parse(baseUrl)?.second ?: "/" else ""

    fun displayHost(): String = if (isSftp) {
        "$sftpHost:$sftpPath"
    } else {
        baseUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
    }
}

/** 校验并规范化电视端 NAS 表单输入。 */
object NasConfigFactory {
    fun create(
        baseUrl: String,
        username: String,
        password: String,
        autoScan: Boolean = true,
    ): Result<NasConfig> {
        val url = baseUrl.trim().trimEnd('/')
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("NAS 地址需以 http:// 或 https:// 开头"))
        }
        if (url.substringAfter("://").isBlank()) {
            return Result.failure(IllegalArgumentException("请输入完整地址，例如 http://192.168.1.10:5005/music"))
        }
        return Result.success(
            NasConfig(
                baseUrl = url,
                username = username.trim(),
                password = password,
                autoScan = autoScan,
            ),
        )
    }

    /** 局域网 NAS 直连配置：NAS 地址 + 已选文件夹 + 用户名/密码（密码可留空用已配置密钥）。 */
    fun createLocal(
        host: String,
        folderPath: String,
        username: String,
        password: String,
        autoScan: Boolean = true,
    ): Result<NasConfig> {
        val cleanHost = host.trim()
            .removePrefix("sftp://")
            .removePrefix("SFTP://")
            .removePrefix("smb://")
            .removePrefix("SMB://")
            .substringBefore('/')
            .trim()
        if (cleanHost.isEmpty() || cleanHost.any { it.isWhitespace() }) {
            return Result.failure(IllegalArgumentException("请输入 NAS 局域网地址，例如 192.168.1.25"))
        }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty()) {
            return Result.failure(IllegalArgumentException("请输入 NAS 用户名"))
        }
        if (folderPath.isBlank()) {
            return Result.failure(IllegalArgumentException("请先点「浏览文件夹」选择 NAS 文件夹"))
        }
        val path = SftpLocation.normalizePath(folderPath)
        return Result.success(
            NasConfig(
                baseUrl = SftpLocation.buildUrl(cleanHost, path),
                username = cleanUser,
                password = password,
                autoScan = autoScan,
            ),
        )
    }
}
