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
