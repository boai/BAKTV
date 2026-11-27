package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog

/** 在线目录拉取抽象，便于用 fake 做仓库单测。 */
interface CatalogRemote {
    suspend fun fetchBest(urls: List<String>): Catalog
}
