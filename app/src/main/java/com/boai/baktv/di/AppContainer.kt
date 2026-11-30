package com.boai.baktv.di

import android.content.Context
import com.boai.baktv.data.builtin.BuiltinSongs
import com.boai.baktv.data.catalog.CatalogCache
import com.boai.baktv.data.catalog.CatalogRepository
import com.boai.baktv.data.catalog.HttpCatalogRemote
import com.boai.baktv.data.favorites.FavoritesRepository
import com.boai.baktv.data.local.AndroidMediaMetadataReader
import com.boai.baktv.data.local.LocalLibraryRepository
import com.boai.baktv.data.local.UploadServer
import com.boai.baktv.data.lyrics.DefaultLyricsProvider
import com.boai.baktv.data.lyrics.LyricsRepository
import com.boai.baktv.data.model.Catalog
import com.boai.baktv.data.model.MediaKind
import com.boai.baktv.data.queue.QueueRepository
import com.boai.baktv.data.settings.SettingsRepository
import com.boai.baktv.data.settings.settingsDataStore
import com.boai.baktv.playback.EngineFactory
import com.boai.baktv.playback.MediaPlayerEngine
import com.boai.baktv.playback.PlayerController
import com.boai.baktv.playback.synth.SynthPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 手动依赖容器：Application 启动时创建一次，贯穿单 Activity。
 * 启动后异步加载队列/本地曲库/在线目录；目录失败不影响内置与本地曲库。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val settings = SettingsRepository(appContext.settingsDataStore)
    val favorites = FavoritesRepository(appContext.settingsDataStore)
    val queue = QueueRepository(File(appContext.filesDir, "queue.json"), json)
    val localLibrary = LocalLibraryRepository(
        directory = File(appContext.filesDir, "songs"),
        reader = AndroidMediaMetadataReader(),
        json = json,
        indexFile = File(appContext.filesDir, "local-library.json"),
    )
    val lyrics = LyricsRepository(
        client = client,
        json = json,
        cacheFile = File(appContext.filesDir, "lyrics-cache.json"),
    )
    val catalog = CatalogRepository(
        builtin = BuiltinSongs.songs,
        localSongs = localLibrary.songs,
        remote = HttpCatalogRemote(client, json),
        cache = CatalogCache(File(appContext.filesDir, "catalog.json"), json),
        settings = settings,
        seed = readAssetCatalog(),
        scope = scope,
    )

    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engineFactory = EngineFactory { song ->
        if (song.kind == MediaKind.SYNTH) {
            SynthPlayer(appContext)
        } else {
            MediaPlayerEngine(appContext)
        }
    }

    val player = PlayerController(
        queue = queue,
        catalog = catalog,
        engineFactory = engineFactory,
        lyricsProvider = DefaultLyricsProvider(lyrics),
        settings = settings,
        scope = playerScope,
    )

    init {
        scope.launch {
            queue.load()
            localLibrary.load()
            catalog.load()
            catalog.refreshIfStale()
        }
    }

    /** 每次进入设置页创建新的上传服务（新 token/端口），离开时 stop。 */
    fun newUploadServer(): UploadServer = UploadServer(localLibrary, lyrics)

    private fun readAssetCatalog(): Catalog? = runCatching {
        appContext.assets.open("catalog.json").bufferedReader().use { reader ->
            json.decodeFromString<Catalog>(reader.readText())
        }
    }.getOrNull()
}
