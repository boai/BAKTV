package com.boai.baktv.data.catalog

/** 在线目录地址与检查间隔（公开仓库的 raw 地址；私有仓库会 404）。 */
object CatalogConfig {
    val DEFAULT_URLS = listOf(
        "https://raw.githubusercontent.com/boai/BAKTV/main/catalog/catalog.json",
        "https://raw.githubusercontent.com/boai/BAKTV/develop/catalog/catalog.json",
    )

    const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000
    const val USER_AGENT = "BAKTV/1.0 (Android TV)"
}
