package com.boai.baktv.data.local

import com.boai.baktv.data.model.LicenseInfo
import com.boai.baktv.data.model.Song
import com.boai.baktv.data.model.SongSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.UUID

/**
 * 本地曲库：媒体文件存放在应用私有 songs 目录，索引为 JSON。
 * 上传时复制文件、读取元数据、优先使用用户填写/内嵌信息，最后回退文件名解析。
 */
class LocalLibraryRepository(
    private val directory: File,
    private val reader: MediaMetadataReader,
    private val json: Json,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val indexFile: File = File(directory, "local-library.json"),
) {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()
    private val mutex = Mutex()

    suspend fun load() = withContext(io) {
        mutex.withLock {
            directory.mkdirs()
            val entries = readIndex()
            val valid = entries.filter { File(directory, it.fileName).exists() }
            if (valid.size != entries.size) writeIndex(valid)
            _songs.value = valid.map(::toSong)
        }
    }

    suspend fun addUpload(
        mediaTemp: File,
        originalName: String,
        title: String?,
        artist: String?,
        lrcText: String?,
    ): Song = withContext(io) {
        require(LocalMediaFormats.allowed(originalName)) { "不支持的文件类型：$originalName" }
        mutex.withLock {
            directory.mkdirs()
            val uuid = UUID.randomUUID().toString()
            val extension = LocalMediaFormats.extension(originalName)
            val target = File(directory, "$uuid.$extension")
            mediaTemp.copyTo(target, overwrite = true)
            mediaTemp.delete()

            val newSize = target.length()
            if (newSize > UploadValidator.MAX_FILE_BYTES) {
                target.delete()
                throw IllegalArgumentException("单个文件超过 500MB")
            }
            val currentBytes = readIndex()
                .filter { File(directory, it.fileName).exists() }
                .sumOf { File(directory, it.fileName).length() }
            if (currentBytes + newSize > UploadValidator.MAX_TOTAL_BYTES) {
                target.delete()
                throw IllegalArgumentException("本地曲库已达到 4GB 上限")
            }

            val info = runCatching { reader.read(target) }.getOrNull()
            val parsed = FileNameParser.parse(originalName)
            val resolvedTitle = title?.trim()?.takeIf { it.isNotEmpty() }
                ?: info?.embeddedTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: parsed.title
            val resolvedArtist = artist?.trim()?.takeIf { it.isNotEmpty() }
                ?: info?.embeddedArtist?.trim()?.takeIf { it.isNotEmpty() }
                ?: parsed.artist

            val entry = LocalEntry(
                id = "local:$uuid",
                title = resolvedTitle,
                artist = resolvedArtist,
                fileName = target.name,
                lrc = lrcText?.trim()?.takeIf { it.isNotEmpty() },
                kind = LocalMediaFormats.kindFor(originalName),
                durationSec = info?.durationSec,
                addedAt = Instant.now().toString(),
                originalName = originalName,
                spec = info?.spec,
            )
            val entries = readIndex().filter { File(directory, it.fileName).exists() } + entry
            writeIndex(entries)
            _songs.value = entries.map(::toSong)
            toSong(entry)
        }
    }

    suspend fun delete(id: String) = withContext(io) {
        mutex.withLock {
            val entries = readIndex()
            val target = entries.find { it.id == id } ?: return@withLock
            File(directory, target.fileName).delete()
            val remaining = entries.filterNot { it.id == id }
            writeIndex(remaining)
            _songs.value = remaining.map(::toSong)
        }
    }

    suspend fun clear() = withContext(io) {
        mutex.withLock {
            readIndex().forEach { File(directory, it.fileName).delete() }
            directory.listFiles()?.forEach { file ->
                if (file.isFile && LocalMediaFormats.allowed(file.name)) file.delete()
            }
            writeIndex(emptyList())
            _songs.value = emptyList()
        }
    }

    fun totalBytes(): Long = readIndex().sumOf { File(directory, it.fileName).length() }

    private fun toSong(entry: LocalEntry): Song = Song(
        id = entry.id,
        title = entry.title,
        artist = entry.artist,
        durationSec = entry.durationSec,
        kind = entry.kind,
        lrc = entry.lrc,
        source = SongSource.LOCAL,
        addedAt = entry.addedAt,
        localPath = File(directory, entry.fileName).absolutePath,
        tags = listOf("我的上传"),
        license = LicenseInfo("用户导入"),
        spec = entry.spec,
    )

    private fun readIndex(): List<LocalEntry> = runCatching {
        if (indexFile.exists()) {
            json.decodeFromString<List<LocalEntry>>(indexFile.readText())
        } else {
            emptyList()
        }
    }.getOrDefault(emptyList())

    private fun writeIndex(entries: List<LocalEntry>) {
        runCatching {
            indexFile.absoluteFile.parentFile?.mkdirs()
            val temp = File(indexFile.absoluteFile.parentFile, "${indexFile.name}.tmp")
            temp.writeText(json.encodeToString(entries))
            runCatching {
                Files.move(
                    temp.toPath(),
                    indexFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }.recoverCatching {
                Files.move(temp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        }
    }
}
