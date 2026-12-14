package com.boai.baktv.data.nas

/** NAS WebDAV 连接配置。baseUrl 可带路径，例如 http://192.168.1.10:5005/music。 */
data class NasConfig(
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val autoScan: Boolean = true,
) {
    val configured: Boolean get() = baseUrl.startsWith("http://") || baseUrl.startsWith("https://")

    fun displayHost(): String = baseUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .trimEnd('/')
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
}
