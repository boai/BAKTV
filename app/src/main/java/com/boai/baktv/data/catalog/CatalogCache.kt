package com.boai.baktv.data.catalog

import com.boai.baktv.data.model.Catalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 在线目录的本地缓存：JSON 文件 + 原子替换；损坏时返回 null。 */
class CatalogCache(
    private val file: File,
    private val json: Json,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    fun read(): Catalog? = runCatching {
        if (!file.exists()) null else json.decodeFromString<Catalog>(file.readText())
    }.getOrNull()

    suspend fun write(catalog: Catalog) = withContext(io) {
        runCatching {
            val parent = file.absoluteFile.parentFile ?: return@runCatching
            parent.mkdirs()
            val temp = File(parent, "${file.name}.tmp")
            temp.writeText(json.encodeToString(catalog))
            runCatching {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }.recoverCatching {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        }
        Unit
    }
}
